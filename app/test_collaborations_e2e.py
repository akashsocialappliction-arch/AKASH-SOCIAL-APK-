#!/usr/bin/env python3
"""
End-to-end verification tests for the AKASH SOCIAL Creator Collaboration System.
Covers engine business rules, canonical single-post integrity, privacy/blocks,
notifications fan-out, persistence across restarts, and live HTTP API routes.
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


class TestCreatorCollaborationEngine(unittest.TestCase):
    def setUp(self):
        self.tmp_dir = tempfile.mkdtemp(prefix="akash_collab_engine_")
        self.clock_ms = 1_785_000_000_000
        self.ads = SponsoredAdsEngine(self.tmp_dir, now_ms_fn=lambda: self.clock_ms)
        self.engine = SocialPlatformEngine(
            self.tmp_dir, ads_engine=self.ads, now_ms_fn=lambda: self.clock_ms
        )

        self.creator_a = self.engine.register_user({
            "username": "creator_aria",
            "name": "Aria Studio",
            "password": "Password123!",
        })["user"]
        self.creator_b = self.engine.register_user({
            "username": "creator_devon",
            "name": "Devon Visuals",
            "password": "Password123!",
        })["user"]
        self.viewer_c = self.engine.register_user({
            "username": "viewer_kiran",
            "name": "Kiran Fan",
            "password": "Password123!",
        })["user"]

    def tearDown(self):
        shutil.rmtree(self.tmp_dir, ignore_errors=True)

    def test_search_creators_excludes_self_guests_and_blocked(self):
        # Register a guest account in users_db to verify exclusion
        users = self.engine.get_users_raw()
        users.append({
            "id": "guest_999",
            "username": "guest_user",
            "name": "Guest Explorer",
            "isGuest": True,
        })
        self.engine._save_json(self.engine.users_file, users)

        # Block viewer_c from creator_a
        self.engine._save_json(self.engine.blocks_file, {self.creator_a["id"]: [self.viewer_c["id"]]})

        res = self.engine.search_creators(self.creator_a["id"], query="")
        found_ids = {c["userId"] for c in res["creators"]}
        self.assertIn(self.creator_b["id"], found_ids)
        self.assertNotIn(self.creator_a["id"], found_ids)
        self.assertNotIn("guest_999", found_ids)
        self.assertNotIn(self.viewer_c["id"], found_ids)

        q_res = self.engine.search_creators(self.creator_a["id"], query="Devon")
        self.assertEqual([c["userId"] for c in q_res["creators"]], [self.creator_b["id"]])

    def test_full_carousel_collaboration_accept_shared_engagement_and_restart(self):
        # Creator A publishes a 3-photo carousel post
        post_res = self.engine.create_or_update_post({
            "id": "post_carousel_1",
            "authorId": self.creator_a["id"],
            "authorName": self.creator_a["name"],
            "authorUsername": self.creator_a["username"],
            "type": "PHOTO",
            "caption": "Behind the lens in Nagod!",
            "mediaUri": "https://cdn.example.com/p1.jpg",
            "mediaUris": [
                "https://cdn.example.com/p1.jpg",
                "https://cdn.example.com/p2.jpg",
                "https://cdn.example.com/p3.jpg",
            ],
            "privacy": "PUBLIC",
        })
        self.assertEqual(len(post_res["post"]["mediaUris"]), 3)

        # Invite Creator B -> pending notification sent immediately
        inv = self.engine.invite_collaborator(self.creator_a["id"], {
            "contentId": "post_carousel_1",
            "contentType": "PHOTO",
            "invitedCreatorId": self.creator_b["id"],
        })
        collab_id = inv["collaboration"]["id"]
        self.assertEqual(inv["collaboration"]["status"], "PENDING")
        b_notifs = self.engine.list_notifications(self.creator_b["id"])["notifications"]
        self.assertTrue(any(n["type"] == "COLLAB_INVITE" and n.get("targetId") == "post_carousel_1" for n in b_notifs))

        # Duplicate invitation rejected
        with self.assertRaises(PlatformEngineError) as dup_ctx:
            self.engine.invite_collaborator(self.creator_a["id"], {
                "contentId": "post_carousel_1",
                "contentType": "PHOTO",
                "invitedCreatorId": self.creator_b["id"],
            })
        self.assertEqual(dup_ctx.exception.status, 409)

        # Unauthorized user cannot respond
        with self.assertRaises(PlatformEngineError) as unauth_ctx:
            self.engine.respond_to_collaboration(self.viewer_c["id"], {
                "collaborationId": collab_id,
                "action": "ACCEPT",
            })
        self.assertEqual(unauth_ctx.exception.status, 403)

        # Creator B accepts -> canonical post updated (no duplicate posts created)
        acc = self.engine.respond_to_collaboration(self.creator_b["id"], {
            "collaborationId": collab_id,
            "action": "ACCEPT",
        })
        self.assertEqual(acc["collaboration"]["status"], "ACCEPTED")
        co_ids = [c["userId"] for c in acc["post"]["collaborators"]]
        self.assertEqual(co_ids, [self.creator_b["id"]])

        # Creator A notified of acceptance
        a_notifs = self.engine.list_notifications(self.creator_a["id"])["notifications"]
        self.assertTrue(any(n["type"] == "COLLAB_ACCEPTED" for n in a_notifs))

        # Only ONE canonical post exists across the system
        all_posts = self.engine.list_posts_for_viewer(self.viewer_c["id"])["posts"]
        matching = [p for p in all_posts if p["id"] == "post_carousel_1"]
        self.assertEqual(len(matching), 1)
        self.assertEqual(matching[0]["authorId"], self.creator_a["id"])
        self.assertEqual([c["userId"] for c in matching[0]["collaborators"]], [self.creator_b["id"]])

        # 3rd user likes & comments -> shared counts synced and notifications fanned out to BOTH creators once
        like_res = self.engine.engage_post(self.viewer_c["id"], {
            "postId": "post_carousel_1",
            "action": "LIKE",
        })
        self.assertEqual(like_res["post"]["likesCount"], 1)
        self.assertEqual(len(like_res["notifications"]), 2)
        like_recipients = {n["recipientUserId"] for n in like_res["notifications"]}
        self.assertEqual(like_recipients, {self.creator_a["id"], self.creator_b["id"]})

        # Self-like by Creator B must NOT notify Creator B, only Creator A
        self_like = self.engine.engage_post(self.creator_b["id"], {
            "postId": "post_carousel_1",
            "action": "LIKE",
        })
        self.assertEqual(self_like["post"]["likesCount"], 2)
        self.assertEqual([n["recipientUserId"] for n in self_like["notifications"]], [self.creator_a["id"]])

        comment_res = self.engine.engage_post(self.viewer_c["id"], {
            "postId": "post_carousel_1",
            "action": "COMMENT",
            "text": "Awesome 50/50 shot!",
        })
        self.assertEqual(comment_res["post"]["commentsCount"], 1)
        cid = comment_res["post"]["comments"][0]["id"]

        # Co-creator (Creator B) can pin comment on shared post; viewer cannot
        with self.assertRaises(PlatformEngineError):
            self.engine.engage_post(self.viewer_c["id"], {
                "postId": "post_carousel_1",
                "action": "PIN_COMMENT",
                "commentId": cid,
            })
        pin_res = self.engine.engage_post(self.creator_b["id"], {
            "postId": "post_carousel_1",
            "action": "PIN_COMMENT",
            "commentId": cid,
        })
        self.assertTrue(pin_res["post"]["comments"][0]["isPinned"])

        # Co-creator CANNOT edit or delete the canonical post (owner-only)
        with self.assertRaises(PlatformEngineError) as edit_ctx:
            self.engine.edit_post(self.creator_b["id"], {"postId": "post_carousel_1", "caption": "Hijacked"})
        self.assertEqual(edit_ctx.exception.status, 403)
        with self.assertRaises(PlatformEngineError) as del_ctx:
            self.engine.delete_post(self.creator_b["id"], "post_carousel_1")
        self.assertEqual(del_ctx.exception.status, 403)

        # Restart simulation: re-create engine reading same directory
        restarted = SocialPlatformEngine(self.tmp_dir, ads_engine=self.ads, now_ms_fn=lambda: self.clock_ms)
        persisted_post = restarted.get_post_for_viewer("post_carousel_1", self.viewer_c["id"])["post"]
        self.assertEqual(persisted_post["likesCount"], 2)
        self.assertEqual(persisted_post["commentsCount"], 1)
        self.assertEqual(len(persisted_post["mediaUris"]), 3)
        self.assertEqual([c["userId"] for c in persisted_post["collaborators"]], [self.creator_b["id"]])
        b_collabs = restarted.list_collaborations(self.creator_b["id"], "ACCEPTED")["collaborations"]
        self.assertEqual(len(b_collabs), 1)

    def test_decline_cancel_leave_guest_and_privacy_rules(self):
        # Guest rejection
        with self.assertRaises(PlatformEngineError) as guest_ctx:
            self.engine.invite_collaborator("guest_anon", {
                "contentId": "p_x",
                "contentType": "PHOTO",
                "invitedCreatorId": self.creator_b["id"],
            })
        self.assertEqual(guest_ctx.exception.status, 403)

        # Reel post -> Cancel pending invite
        self.engine.create_or_update_post({
            "id": "reel_cancel_1",
            "authorId": self.creator_a["id"],
            "type": "REEL",
            "caption": "Reel collab draft",
            "privacy": "PUBLIC",
        })
        inv1 = self.engine.invite_collaborator(self.creator_a["id"], {
            "contentId": "reel_cancel_1",
            "contentType": "REEL",
            "invitedCreatorId": self.creator_b["id"],
        })
        cid1 = inv1["collaboration"]["id"]
        # Co-creator cannot cancel owner's pending invite
        with self.assertRaises(PlatformEngineError):
            self.engine.cancel_collaboration_invite(self.creator_b["id"], {"collaborationId": cid1})
        canc = self.engine.cancel_collaboration_invite(self.creator_a["id"], {"collaborationId": cid1})
        self.assertEqual(canc["collaboration"]["status"], "CANCELLED")

        # Re-invite after cancellation works, then Creator B declines
        inv2 = self.engine.invite_collaborator(self.creator_a["id"], {
            "contentId": "reel_cancel_1",
            "contentType": "REEL",
            "invitedCreatorId": self.creator_b["id"],
        })
        dec = self.engine.respond_to_collaboration(self.creator_b["id"], {
            "collaborationId": inv2["collaboration"]["id"],
            "action": "DECLINE",
        })
        self.assertEqual(dec["collaboration"]["status"], "DECLINED")
        self.assertEqual(dec["post"]["collaborators"], [])

        # Story collaboration -> Accept then Leave -> original creator story stays intact
        self.engine.create_or_update_post({
            "id": "story_1",
            "authorId": self.creator_a["id"],
            "type": "STORY",
            "caption": "24h Collab Story",
            "privacy": "PUBLIC",
        })
        inv3 = self.engine.invite_collaborator(self.creator_a["id"], {
            "contentId": "story_1",
            "contentType": "STORY",
            "invitedCreatorId": self.creator_b["id"],
        })
        self.engine.respond_to_collaboration(self.creator_b["id"], {
            "collaborationId": inv3["collaboration"]["id"],
            "action": "ACCEPT",
        })
        left = self.engine.leave_collaboration(self.creator_b["id"], {
            "collaborationId": inv3["collaboration"]["id"],
        })
        self.assertEqual(left["collaboration"]["status"], "LEFT")
        self.assertEqual(left["post"]["collaborators"], [])
        self.assertEqual(left["post"]["authorId"], self.creator_a["id"])
        a_notifs = self.engine.list_notifications(self.creator_a["id"])["notifications"]
        self.assertTrue(any(n["type"] == "COLLAB_LEFT" for n in a_notifs))

        # Bidirectional block enforcement on feed visibility for co-authored posts
        self.engine.create_or_update_post({
            "id": "post_blocked_check",
            "authorId": self.creator_a["id"],
            "type": "PHOTO",
            "caption": "Co-authored post",
            "privacy": "PUBLIC",
        })
        inv4 = self.engine.invite_collaborator(self.creator_a["id"], {
            "contentId": "post_blocked_check",
            "contentType": "PHOTO",
            "invitedCreatorId": self.creator_b["id"],
        })
        self.engine.respond_to_collaboration(self.creator_b["id"], {
            "collaborationId": inv4["collaboration"]["id"],
            "action": "ACCEPT",
        })
        # Creator B blocks Viewer C -> Viewer C must NOT see Creator A + B shared post
        self.engine._save_json(self.engine.blocks_file, {self.creator_b["id"]: [self.viewer_c["id"]]})
        c_feed_ids = {p["id"] for p in self.engine.list_posts_for_viewer(self.viewer_c["id"])["posts"]}
        self.assertNotIn("post_blocked_check", c_feed_ids)


class TestCollaborationLiveHttpServer(unittest.TestCase):
    def setUp(self):
        sock = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
        sock.bind(("127.0.0.1", 0))
        self.port = sock.getsockname()[1]
        sock.close()

        self.tmp_dir = tempfile.mkdtemp(prefix="akash_collab_http_")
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

    def test_http_collaboration_full_lifecycle(self):
        st1, reg_a = http_json(f"{self.base}/api/auth/register", "POST", {
            "username": "http_creator_a", "name": "HTTP Creator A", "password": "Password123!"
        })
        self.assertIn(st1, (200, 201))
        tok_a = reg_a["token"]
        uid_a = reg_a["user"]["id"]

        st2, reg_b = http_json(f"{self.base}/api/auth/register", "POST", {
            "username": "http_creator_b", "name": "HTTP Creator B", "password": "Password123!"
        })
        self.assertIn(st2, (200, 201))
        tok_b = reg_b["token"]
        uid_b = reg_b["user"]["id"]

        st3, reg_c = http_json(f"{self.base}/api/auth/register", "POST", {
            "username": "http_viewer_c", "name": "HTTP Viewer C", "password": "Password123!"
        })
        self.assertIn(st3, (200, 201))
        tok_c = reg_c["token"]

        # 1. Search creators via HTTP
        st_s, search_res = http_json(
            f"{self.base}/api/collaborations/creators/search?q=http_creator_b&userId={urllib.parse.quote(uid_a)}",
            headers={"Authorization": f"Bearer {tok_a}"},
        )
        self.assertEqual(st_s, 200)
        self.assertEqual([c["userId"] for c in search_res["creators"]], [uid_b])

        # 2. Publish carousel post via HTTP
        st_p, post_res = http_json(f"{self.base}/api/posts", "POST", {
            "id": "http_post_1",
            "authorId": uid_a,
            "authorName": "HTTP Creator A",
            "authorUsername": "http_creator_a",
            "type": "PHOTO",
            "caption": "Live HTTP collab post",
            "mediaUri": "https://cdn.example.com/a.jpg",
            "mediaUris": ["https://cdn.example.com/a.jpg", "https://cdn.example.com/b.jpg"],
            "privacy": "PUBLIC",
        }, headers={"Authorization": f"Bearer {tok_a}"})
        self.assertEqual(st_p, 200)

        # 3. Invite collaborator -> duplicate rejected 409
        st_i, inv_res = http_json(f"{self.base}/api/collaborations/invite", "POST", {
            "contentId": "http_post_1",
            "contentType": "PHOTO",
            "invitedCreatorId": uid_b,
        }, headers={"Authorization": f"Bearer {tok_a}"})
        self.assertEqual(st_i, 200)
        collab_id = inv_res["collaboration"]["id"]

        st_dup, _ = http_json(f"{self.base}/api/collaborations/invite", "POST", {
            "contentId": "http_post_1",
            "contentType": "PHOTO",
            "invitedCreatorId": uid_b,
        }, headers={"Authorization": f"Bearer {tok_a}"})
        self.assertEqual(st_dup, 409)

        # 4. Creator B accepts via HTTP
        st_acc, acc_res = http_json(f"{self.base}/api/collaborations/respond", "POST", {
            "collaborationId": collab_id,
            "action": "ACCEPT",
        }, headers={"Authorization": f"Bearer {tok_b}"})
        self.assertEqual(st_acc, 200)
        self.assertEqual(acc_res["collaboration"]["status"], "ACCEPTED")
        self.assertEqual([c["userId"] for c in acc_res["post"]["collaborators"]], [uid_b])

        # 5. Viewer C likes and comments via HTTP
        st_l, like_res = http_json(f"{self.base}/api/posts/engage", "POST", {
            "postId": "http_post_1",
            "action": "LIKE",
        }, headers={"Authorization": f"Bearer {tok_c}"})
        self.assertEqual(st_l, 200)
        self.assertEqual(like_res["post"]["likesCount"], 1)

        st_cm, cm_res = http_json(f"{self.base}/api/posts/engage", "POST", {
            "postId": "http_post_1",
            "action": "COMMENT",
            "text": "HTTP shared comment!",
        }, headers={"Authorization": f"Bearer {tok_c}"})
        self.assertEqual(st_cm, 200)
        self.assertEqual(cm_res["post"]["commentsCount"], 1)

        # 6. Co-creator B cannot edit original creator's post; Creator A can
        st_ed_forb, _ = http_json(f"{self.base}/api/posts/edit", "POST", {
            "postId": "http_post_1",
            "caption": "Not mine",
        }, headers={"Authorization": f"Bearer {tok_b}"})
        self.assertEqual(st_ed_forb, 403)

        st_ed_ok, ed_res = http_json(f"{self.base}/api/posts/edit", "POST", {
            "postId": "http_post_1",
            "caption": "Updated by owner A",
        }, headers={"Authorization": f"Bearer {tok_a}"})
        self.assertEqual(st_ed_ok, 200)
        self.assertEqual(ed_res["post"]["caption"], "Updated by owner A")

        # 7. Collaborations hub list endpoint
        st_lst, lst_res = http_json(
            f"{self.base}/api/collaborations/list?userId={urllib.parse.quote(uid_b)}&filter=ACCEPTED",
            headers={"Authorization": f"Bearer {tok_b}"},
        )
        self.assertEqual(st_lst, 200)
        self.assertEqual(len(lst_res["collaborations"]), 1)

        # 8. Creator B leaves collaboration -> owner post preserved
        st_lv, lv_res = http_json(f"{self.base}/api/collaborations/leave", "POST", {
            "collaborationId": collab_id,
        }, headers={"Authorization": f"Bearer {tok_b}"})
        self.assertEqual(st_lv, 200)
        self.assertEqual(lv_res["collaboration"]["status"], "LEFT")
        self.assertEqual(lv_res["post"]["collaborators"], [])
        self.assertEqual(lv_res["post"]["likesCount"], 1)


if __name__ == "__main__":
    unittest.main()
