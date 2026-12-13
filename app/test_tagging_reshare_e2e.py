#!/usr/bin/env python3
"""
End-to-end verification tests for AKASH SOCIAL Instant People Tagging & Reshare System.
Covers engine rules, pin coordinates, edit diffs, self-tag removal, privacy & block
restrictions, Story/Feed reshares, persistence across restarts, and live HTTP routes.
"""

import json
import os
import shutil
import socket
import subprocess
import sys
import tempfile
import time
import unittest
import urllib.error
import urllib.parse
import urllib.request

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

from sponsored_ads_engine import SponsoredAdsEngine
from social_platform_engine import SocialPlatformEngine, PlatformEngineError


def http_json(url, method="GET", payload=None, headers=None, timeout=5):
    hdrs = dict(headers or {})
    data = None
    if payload is not None:
        data = json.dumps(payload).encode("utf-8")
        hdrs.setdefault("Content-Type", "application/json")
    req = urllib.request.Request(url, data=data, headers=hdrs, method=method)
    try:
        with urllib.request.urlopen(req, timeout=timeout) as resp:
            raw = resp.read().decode("utf-8")
            return resp.status, json.loads(raw)
    except urllib.error.HTTPError as err:
        raw = err.read().decode("utf-8")
        try:
            body = json.loads(raw)
        except Exception:
            body = {"raw": raw}
        return err.code, body


class TestPeopleTaggingAndReshareEngine(unittest.TestCase):
    def setUp(self):
        self.tmp_dir = tempfile.mkdtemp(prefix="akash_tag_engine_")
        self.clock_ms = 1_790_000_000_000
        self.ads = SponsoredAdsEngine(self.tmp_dir, now_ms_fn=lambda: self.clock_ms)
        self.engine = SocialPlatformEngine(
            self.tmp_dir, ads_engine=self.ads, now_ms_fn=lambda: self.clock_ms
        )

        self.creator_a = self.engine.register_user({
            "username": "tag_aria",
            "name": "Aria Studio",
            "password": "Password123!",
        })["user"]
        self.creator_b = self.engine.register_user({
            "username": "tag_devon",
            "name": "Devon Visuals",
            "password": "Password123!",
        })["user"]
        self.viewer_c = self.engine.register_user({
            "username": "tag_kiran",
            "name": "Kiran Lens",
            "password": "Password123!",
        })["user"]

    def tearDown(self):
        shutil.rmtree(self.tmp_dir, ignore_errors=True)

    def test_instant_tag_pins_edit_diff_notifications_and_self_removal(self):
        # Creator A publishes a 2-photo carousel with Devon tagged at pin (0.35, 0.42) on page 1
        post_res = self.engine.create_or_update_post({
            "id": "post_tag_carousel_1",
            "authorId": self.creator_a["id"],
            "authorName": self.creator_a["name"],
            "authorUsername": self.creator_a["username"],
            "type": "PHOTO",
            "caption": "Nagod sunset frames",
            "mediaUri": "https://cdn.example.com/1.jpg",
            "mediaUris": ["https://cdn.example.com/1.jpg", "https://cdn.example.com/2.jpg"],
            "privacy": "PUBLIC",
            "mediaTags": [
                {
                    "userId": self.creator_b["id"],
                    "mediaIndex": 1,
                    "xFraction": 0.35,
                    "yFraction": 0.42,
                },
                # Self-tag and duplicate must be ignored cleanly
                {
                    "userId": self.creator_a["id"],
                    "mediaIndex": 0,
                    "xFraction": 0.5,
                    "yFraction": 0.5,
                },
                {
                    "userId": self.creator_b["id"],
                    "mediaIndex": 0,
                    "xFraction": 0.1,
                    "yFraction": 0.1,
                },
            ],
        })
        tags = post_res["post"]["mediaTags"]
        self.assertEqual(len(tags), 1)
        self.assertEqual(tags[0]["userId"], self.creator_b["id"])
        self.assertEqual(tags[0]["mediaIndex"], 1)
        self.assertAlmostEqual(tags[0]["xFraction"], 0.35, places=2)
        self.assertAlmostEqual(tags[0]["yFraction"], 0.42, places=2)

        # Devon receives instant TAG_POST notification
        b_notifs = self.engine.list_notifications(self.creator_b["id"])["notifications"]
        b_tag_notifs = [n for n in b_notifs if n["type"] == "TAG_POST" and n.get("targetId") == "post_tag_carousel_1"]
        self.assertEqual(len(b_tag_notifs), 1)

        # Non-owner cannot edit tags on Aria's post
        with self.assertRaises(PlatformEngineError) as err:
            self.engine.update_post_tags(self.creator_b["id"], {
                "postId": "post_tag_carousel_1",
                "mediaTags": [],
            })
        self.assertEqual(err.exception.status, 403)

        # Owner edits tags to add Kiran while keeping Devon -> only Kiran gets notified on diff
        upd = self.engine.update_post_tags(self.creator_a["id"], {
            "postId": "post_tag_carousel_1",
            "mediaTags": [
                {"userId": self.creator_b["id"], "mediaIndex": 1, "xFraction": 0.35, "yFraction": 0.42},
                {"userId": self.viewer_c["id"], "mediaIndex": 0, "xFraction": 0.72, "yFraction": 0.64},
            ],
        })
        self.assertEqual(len(upd["post"]["mediaTags"]), 2)
        self.assertEqual([n["recipientUserId"] for n in upd["notifications"]], [self.viewer_c["id"]])

        # Tagged posts endpoint lists post for Devon
        tagged_for_b = self.engine.list_tagged_posts_for_viewer(self.creator_b["id"], self.viewer_c["id"])["posts"]
        self.assertEqual([p["id"] for p in tagged_for_b], ["post_tag_carousel_1"])

        # Devon removes own tag -> original creator's post & Kiran's tag stay intact
        rem = self.engine.remove_self_tag(self.creator_b["id"], {"postId": "post_tag_carousel_1"})
        remaining_ids = [t["userId"] for t in rem["post"]["mediaTags"]]
        self.assertEqual(remaining_ids, [self.viewer_c["id"]])

        # Tagged profile feed no longer shows post for Devon, still visible on Aria's feed
        self.assertEqual(self.engine.list_tagged_posts_for_viewer(self.creator_b["id"], self.viewer_c["id"])["posts"], [])
        self.assertEqual([p["id"] for p in self.engine.list_tagged_posts_for_viewer(self.viewer_c["id"], self.viewer_c["id"])["posts"]], ["post_tag_carousel_1"])

    def test_blocked_and_guest_tagging_guards_plus_privacy_reshare_enforcement(self):
        # Register a guest account and verify guests cannot tag or reshare
        users = self.engine.get_users_raw()
        users.append({"id": "guest_01", "username": "guest_x", "name": "Guest", "isGuest": True})
        self.engine._save_json(self.engine.users_file, users)

        with self.assertRaises(PlatformEngineError) as g_err:
            self.engine.reshare_content("guest_01", {"sourcePostId": "any", "targetType": "FEED"})
        self.assertEqual(g_err.exception.status, 403)

        # Block viewer_c -> tag attempt silently strips/blocks tagging viewer_c
        self.engine._save_json(self.engine.blocks_file, {self.creator_a["id"]: [self.viewer_c["id"]]})
        blocked_post = self.engine.create_or_update_post({
            "id": "post_block_guard",
            "authorId": self.creator_a["id"],
            "type": "REEL",
            "caption": "Reel guard test",
            "privacy": "PUBLIC",
            "mediaTags": [
                {"userId": self.viewer_c["id"]},
                {"userId": "guest_01"},
                {"userId": self.creator_b["id"]},
            ],
        })["post"]
        self.assertEqual([t["userId"] for t in blocked_post["mediaTags"]], [self.creator_b["id"]])
        b_notifs = self.engine.list_notifications(self.creator_b["id"])["notifications"]
        self.assertTrue(any(n["type"] == "TAG_REEL" and n.get("targetId") == "post_block_guard" for n in b_notifs))

        # Private post cannot be reshared by non-owner (Devon)
        self.engine.create_or_update_post({
            "id": "post_private_1",
            "authorId": self.creator_a["id"],
            "type": "PHOTO",
            "caption": "Friends-only shoot",
            "privacy": "PRIVATE",
            "mediaTags": [{"userId": self.creator_b["id"]}],
        })
        with self.assertRaises(PlatformEngineError) as priv_err:
            self.engine.reshare_content(self.creator_b["id"], {
                "sourcePostId": "post_private_1",
                "targetType": "STORY",
            })
        self.assertEqual(priv_err.exception.status, 403)

    def test_reshare_to_story_and_feed_attribution_notifications_and_restart(self):
        self.engine.create_or_update_post({
            "id": "post_pub_src",
            "authorId": self.creator_a["id"],
            "authorName": self.creator_a["name"],
            "authorUsername": self.creator_a["username"],
            "type": "PHOTO",
            "caption": "Public studio drop",
            "mediaUri": "https://cdn.example.com/studio.jpg",
            "mediaUris": ["https://cdn.example.com/studio.jpg"],
            "privacy": "PUBLIC",
            "mediaTags": [{"userId": self.creator_b["id"], "mediaIndex": 0, "xFraction": 0.5, "yFraction": 0.5}],
        })

        # Reshare to 24h Story
        story_res = self.engine.reshare_content(self.creator_b["id"], {
            "sourcePostId": "post_pub_src",
            "targetType": "STORY",
            "storyAudience": "PUBLIC",
            "caption": "Loved shooting this together!",
        })
        story_item = story_res["post"]
        self.assertEqual(story_item["type"], "STORY")
        self.assertEqual(story_item["resharedFromPostId"], "post_pub_src")
        self.assertEqual(story_item["reshareAttribution"]["authorId"], self.creator_a["id"])
        self.assertEqual(story_item["reshareAttribution"]["authorUsername"], self.creator_a["username"])
        self.assertEqual(story_res["sourcePost"]["sharesCount"], 1)

        # Reshare to Main Feed
        feed_res = self.engine.reshare_content(self.creator_b["id"], {
            "sourcePostId": "post_pub_src",
            "targetType": "FEED",
            "privacy": "PUBLIC",
            "caption": "Reposting to my feed!",
        })
        feed_item = feed_res["post"]
        self.assertEqual(feed_item["resharedFromPostId"], "post_pub_src")
        self.assertEqual(feed_res["sourcePost"]["sharesCount"], 2)
        self.assertEqual(feed_res["sourcePost"]["repostsCount"], 1)

        # Original creator receives TAG_RESHARE notifications
        a_notifs = self.engine.list_notifications(self.creator_a["id"])["notifications"]
        reshare_notifs = [n for n in a_notifs if n["type"] == "TAG_RESHARE"]
        self.assertEqual(len(reshare_notifs), 2)

        # Restart verification
        restarted = SocialPlatformEngine(self.tmp_dir, ads_engine=self.ads, now_ms_fn=lambda: self.clock_ms)
        persisted_src = restarted.get_post_for_viewer("post_pub_src", self.viewer_c["id"])["post"]
        self.assertEqual(persisted_src["sharesCount"], 2)
        self.assertEqual(len(persisted_src["mediaTags"]), 1)
        persisted_feed = restarted.get_post_for_viewer(feed_item["id"], self.viewer_c["id"])["post"]
        self.assertEqual(persisted_feed["resharedFromPostId"], "post_pub_src")
        self.assertEqual(persisted_feed["reshareAttribution"]["postId"], "post_pub_src")


class TestTaggingAndReshareHttpServer(unittest.TestCase):
    def setUp(self):
        sock = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
        sock.bind(("127.0.0.1", 0))
        self.port = sock.getsockname()[1]
        sock.close()

        self.tmp_dir = tempfile.mkdtemp(prefix="akash_tag_http_")
        app_dir = os.path.dirname(os.path.abspath(__file__))
        for fname in ("signaling_server.py", "social_platform_engine.py", "sponsored_ads_engine.py"):
            shutil.copy2(os.path.join(app_dir, fname), os.path.join(self.tmp_dir, fname))

        env = os.environ.copy()
        env["SIGNALING_PORT"] = str(self.port)
        self.proc = subprocess.Popen(
            [sys.executable, "-u", os.path.join(self.tmp_dir, "signaling_server.py")],
            cwd=self.tmp_dir,
            env=env,
            stdout=subprocess.PIPE,
            stderr=subprocess.STDOUT,
            text=True,
        )
        deadline = time.time() + 6.0
        ready = False
        while time.time() < deadline:
            line = self.proc.stdout.readline()
            if "running on port" in line:
                ready = True
                break
        self.assertTrue(ready, f"signaling_server.py failed to start on port {self.port}")
        self.base = f"http://127.0.0.1:{self.port}"

    def tearDown(self):
        if self.proc:
            self.proc.terminate()
            try:
                self.proc.wait(timeout=3)
            except subprocess.TimeoutExpired:
                self.proc.kill()
        shutil.rmtree(self.tmp_dir, ignore_errors=True)

    def test_http_tagging_tagged_profile_feed_self_remove_and_reshare(self):
        _, reg_a = http_json(f"{self.base}/api/auth/register", "POST", {
            "username": "http_tag_a", "name": "HTTP Tag A", "password": "Password123!"
        })
        tok_a, uid_a = reg_a["token"], reg_a["user"]["id"]

        _, reg_b = http_json(f"{self.base}/api/auth/register", "POST", {
            "username": "http_tag_b", "name": "HTTP Tag B", "password": "Password123!"
        })
        tok_b, uid_b = reg_b["token"], reg_b["user"]["id"]

        # 1. Create post then update tags via HTTP
        st_p, _ = http_json(f"{self.base}/api/posts", "POST", {
            "id": "http_tag_post_1",
            "authorId": uid_a,
            "authorName": "HTTP Tag A",
            "authorUsername": "http_tag_a",
            "type": "PHOTO",
            "caption": "HTTP Tagging Showcase",
            "mediaUri": "https://cdn.example.com/tag1.jpg",
            "privacy": "PUBLIC",
        }, headers={"Authorization": f"Bearer {tok_a}"})
        self.assertEqual(st_p, 200)

        st_t, tag_res = http_json(f"{self.base}/api/posts/tags/update", "POST", {
            "postId": "http_tag_post_1",
            "mediaTags": [{"userId": uid_b, "mediaIndex": 0, "xFraction": 0.44, "yFraction": 0.58}],
        }, headers={"Authorization": f"Bearer {tok_a}"})
        self.assertEqual(st_t, 200)
        self.assertEqual(len(tag_res["post"]["mediaTags"]), 1)

        # 2. Fetch tagged posts for B
        st_l, tagged_res = http_json(
            f"{self.base}/api/users/tagged-posts?userId={urllib.parse.quote(uid_b)}&viewerId={urllib.parse.quote(uid_b)}",
            headers={"Authorization": f"Bearer {tok_b}"},
        )
        self.assertEqual(st_l, 200)
        self.assertEqual([p["id"] for p in tagged_res["posts"]], ["http_tag_post_1"])

        # 3. Reshare to Story & Feed via HTTP
        st_rs, story_res = http_json(f"{self.base}/api/posts/reshare", "POST", {
            "sourcePostId": "http_tag_post_1",
            "targetType": "STORY",
            "storyAudience": "PUBLIC",
            "caption": "Tagged in this!",
        }, headers={"Authorization": f"Bearer {tok_b}"})
        self.assertEqual(st_rs, 200)
        self.assertEqual(story_res["post"]["resharedFromPostId"], "http_tag_post_1")

        st_rf, feed_res = http_json(f"{self.base}/api/posts/reshare", "POST", {
            "sourcePostId": "http_tag_post_1",
            "targetType": "FEED",
            "privacy": "PUBLIC",
            "caption": "Resharing to feed!",
        }, headers={"Authorization": f"Bearer {tok_b}"})
        self.assertEqual(st_rf, 200)
        self.assertEqual(feed_res["sourcePost"]["sharesCount"], 2)

        # 4. B removes own tag via HTTP -> post stays alive, tagged list becomes empty
        st_rm, rm_res = http_json(f"{self.base}/api/posts/tags/remove", "POST", {
            "postId": "http_tag_post_1",
        }, headers={"Authorization": f"Bearer {tok_b}"})
        self.assertEqual(st_rm, 200)
        self.assertEqual(rm_res["post"]["mediaTags"], [])

        _, tagged_after = http_json(
            f"{self.base}/api/users/tagged-posts?userId={urllib.parse.quote(uid_b)}&viewerId={urllib.parse.quote(uid_b)}",
            headers={"Authorization": f"Bearer {tok_b}"},
        )
        self.assertEqual(tagged_after["posts"], [])


if __name__ == "__main__":
    unittest.main()
