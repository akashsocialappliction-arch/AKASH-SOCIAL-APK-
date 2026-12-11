#!/usr/bin/env python3
"""
Unit tests for SocialPlatformEngine (Auth, Sessions, Privacy, Groups, Premium, Feedback, AI Isolation).
"""

import os
import shutil
import tempfile
import unittest

import sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

from sponsored_ads_engine import SponsoredAdsEngine, AdsEngineError, OFFICIAL_OWNER_ID
from social_platform_engine import SocialPlatformEngine, PlatformEngineError


class TestSocialPlatformEngine(unittest.TestCase):
    def setUp(self):
        self.tmp_dir = tempfile.mkdtemp(prefix="akash_platform_test_")
        self.clock_ms = 1_780_000_000_000
        self.ads = SponsoredAdsEngine(self.tmp_dir, now_ms_fn=lambda: self.clock_ms)

        def fake_gemini(payload, timeout=10):
            return {
                "candidates": [{
                    "content": {
                        "parts": [{
                            "text": '{"category":"FEATURE","summary":"User requested dark audio trim.","helpfulReply":"Thanks! Our AI Feedback Assistant logged this for review without promising a release timeline.","followUpQuestion":"Which video duration were you trimming?"}'
                        }]
                    }
                }]
            }, None

        self.engine = SocialPlatformEngine(self.tmp_dir, ads_engine=self.ads, gemini_fn=fake_gemini, now_ms_fn=lambda: self.clock_ms)

    def tearDown(self):
        shutil.rmtree(self.tmp_dir, ignore_errors=True)

    def test_salted_auth_register_login_recover_and_logout(self):
        reg = self.engine.register_user({
            "username": "neha_artist",
            "name": "Neha Artist",
            "password": "MySecretPassword1",
            "recoveryCode": "RECO-9988"
        })
        self.assertEqual(reg["status"], "ok")
        self.assertIn("token", reg)
        self.assertNotIn("passwordHash", reg["user"])
        self.assertNotIn("passwordSalt", reg["user"])
        self.assertNotIn("recoveryCodeHash", reg["user"])

        token = reg["token"]
        sess = self.engine.verify_user_session({"authorization": f"Bearer {token}"})
        self.assertEqual(sess["user"]["username"], "neha_artist")

        # Wrong password rejected
        with self.assertRaises(PlatformEngineError):
            self.engine.login_user({"username": "neha_artist", "password": "wrong"})

        # Correct login succeeds
        login_res = self.engine.login_user({"username": "neha_artist", "password": "MySecretPassword1"})
        self.assertEqual(login_res["status"], "ok")

        # Recovery updates password cleanly
        rec_res = self.engine.recover_account({
            "username": "neha_artist",
            "recoveryCode": "RECO-9988",
            "newPassword": "NewPassword22"
        })
        self.assertEqual(rec_res["status"], "ok")
        self.engine.login_user({"username": "neha_artist", "password": "NewPassword22"})

        # Logout revokes token
        self.engine.logout_token({"authorization": f"Bearer {token}"})
        with self.assertRaises(PlatformEngineError):
            self.engine.verify_user_session({"authorization": f"Bearer {token}"})

    def test_premium_owner_lifetime_launch_trial_and_earned_thresholds(self):
        owner_status = self.engine.get_premium_status(OFFICIAL_OWNER_ID)
        self.assertTrue(owner_status["isPremiumActive"])
        self.assertEqual(owner_status["membershipType"], "LIFETIME")
        self.assertEqual(owner_status["memberSinceLabel"], "Lifetime")

        # New free user starts non-VIP with zero bogus timestamps
        reg = self.engine.register_user({"username": "tanya", "name": "Tanya", "password": "Pass1234"})
        uid = reg["user"]["id"]
        st0 = self.engine.get_premium_status(uid)
        self.assertFalse(st0["isPremiumActive"])
        self.assertEqual(st0["memberSinceMs"], 0)

        # Launch 20-day trial works once
        tr = self.engine.claim_launch_trial(uid)
        self.assertTrue(tr["isPremiumActive"])
        self.assertEqual(tr["remainingDays"], 20)
        with self.assertRaises(PlatformEngineError):
            self.engine.claim_launch_trial(uid)

        # Earned premium denied if < 100 fans or < 500 reach
        with self.assertRaises(PlatformEngineError):
            self.engine.claim_earned_premium("user_priya_sharma")  # 95 fans, 420 reach

        # Earned premium succeeds at >= 100 fans and >= 500 reach
        earned = self.engine.claim_earned_premium("user_aarav")  # 140 fans, 650 reach
        self.assertTrue(earned["isPremiumActive"])
        self.assertEqual(earned["membershipType"], "TASKS")
        self.assertEqual(earned["remainingDays"], 20)

    def test_post_privacy_close_friends_and_mutual_friends(self):
        self.engine.create_or_update_post({
            "id": "p_public",
            "authorId": OFFICIAL_OWNER_ID,
            "privacy": "PUBLIC",
            "caption": "Public announcement"
        })
        self.engine.create_or_update_post({
            "id": "p_private",
            "authorId": OFFICIAL_OWNER_ID,
            "privacy": "PRIVATE",
            "caption": "Friends only"
        })
        self.engine.create_or_update_post({
            "id": "p_cf",
            "authorId": OFFICIAL_OWNER_ID,
            "privacy": "CLOSE_FRIENDS",
            "caption": "Close circle"
        })
        # user_aarav is both friend and close friend of OFFICIAL_OWNER_ID
        aarav_posts = [p["id"] for p in self.engine.list_posts_for_viewer("user_aarav")["posts"]]
        self.assertEqual(set(aarav_posts), {"p_public", "p_private", "p_cf"})

        # user_rohit_verma is a friend, not in closeFriendsIds
        rohit_posts = [p["id"] for p in self.engine.list_posts_for_viewer("user_rohit_verma")["posts"]]
        self.assertEqual(set(rohit_posts), {"p_public", "p_private"})
        with self.assertRaises(PlatformEngineError):
            self.engine.get_post_for_viewer("p_cf", "user_rohit_verma")

        # Stranger user_stranger sees only PUBLIC
        reg = self.engine.register_user({"username": "stranger", "name": "Stranger", "password": "Pass1234"})
        stranger_posts = [p["id"] for p in self.engine.list_posts_for_viewer(reg["user"]["id"])["posts"]]
        self.assertEqual(stranger_posts, ["p_public"])

    def test_group_chat_membership_rbac_media_and_shared_post(self):
        grp_res = self.engine.create_group({
            "name": "Bhopal Creators",
            "avatarUrl": "/api/media/stream/grp.jpg",
            "memberIds": ["user_aarav"]
        }, caller_id=OFFICIAL_OWNER_ID)
        gid = grp_res["group"]["id"]
        self.assertEqual(grp_res["group"]["avatarUrl"], "/api/media/stream/grp.jpg")

        # Non-member rejected
        with self.assertRaises(PlatformEngineError):
            self.engine.send_group_message({"groupId": gid, "text": "Sneak in"}, caller_id="user_rohit_verma")
        with self.assertRaises(PlatformEngineError):
            self.engine.list_group_messages(gid, caller_id="user_rohit_verma")

        # Non-admin member cannot add new members
        with self.assertRaises(PlatformEngineError):
            self.engine.add_group_member(gid, caller_id="user_aarav", target_user_id="user_rohit_verma")

        # Admin adds Rohit, sends shared post & media message
        self.engine.add_group_member(gid, caller_id=OFFICIAL_OWNER_ID, target_user_id="user_rohit_verma")
        msg_res = self.engine.send_group_message({
            "groupId": gid,
            "text": "Check out this reel",
            "mediaUrl": "/api/media/stream/clip.mp4",
            "mediaType": "VIDEO",
            "sharedPostId": "post_demo_1"
        }, caller_id="user_aarav")
        self.assertEqual(msg_res["message"]["sharedPostId"], "post_demo_1")
        self.assertEqual(msg_res["message"]["mediaType"], "VIDEO")
        msgs = self.engine.list_group_messages(gid, caller_id="user_rohit_verma")["messages"]
        self.assertEqual(len(msgs), 1)

    def test_feedback_ai_triage_owner_update_and_strict_ai_isolation(self):
        fb = self.engine.submit_feedback({
            "userId": "user_aarav",
            "category": "FEATURE",
            "title": "Trim audio waveform",
            "message": "Please add waveform scrubbing to the audio trim bar."
        }, caller_id="user_aarav")["feedback"]
        self.assertEqual(fb["status"], "submitted")
        self.assertEqual(fb["aiReply"]["aiAssistantBadge"], "AI Assistant Response")

        # Invalid status rejected
        with self.assertRaises(PlatformEngineError):
            self.engine.update_feedback(fb["id"], {"status": "bogus_status"}, owner_id=OFFICIAL_OWNER_ID)

        # Owner updates status -> pushes notification to reporter
        upd = self.engine.update_feedback(fb["id"], {"status": "planned", "ownerReply": "Added to Q3 polish list."}, owner_id=OFFICIAL_OWNER_ID)
        self.assertEqual(upd["feedback"]["status"], "planned")
        notifs = self.engine.list_notifications("user_aarav")["notifications"]
        self.assertEqual(len(notifs), 1)
        self.assertIn("Planned", notifs[0]["description"])

        # DMs & Group Chats are strictly forbidden in AI activity logging
        with self.assertRaises(PlatformEngineError):
            self.engine.log_ai_activity("user_aarav", source="DM", prompt_text="private secret", response_text="hi")
        with self.assertRaises(PlatformEngineError):
            self.engine.log_ai_activity("user_aarav", source="GROUP_CHAT", prompt_text="group secret", response_text="hi")

        # Owner AI Review logs audit trail
        review = self.engine.list_ai_activity_for_owner(OFFICIAL_OWNER_ID, filter_user_id="user_aarav")
        self.assertIn("Direct Messages (DMs)", review["privacyBoundaryNotice"])
        self.assertEqual(len(review["auditLogs"]), 1)
        self.assertEqual(len(review["entries"]), 1)
        self.assertEqual(review["entries"][0]["source"], "AI_FEEDBACK")

    def test_extract_grounding_metadata_sanitizes_urls_and_deduplicates(self):
        cand = {
            "groundingMetadata": {
                "webSearchQueries": ["  ISRO Chandrayaan  ", "ISRO Chandrayaan", "", "India Space News"],
                "groundingChunks": [
                    {"web": {"uri": "javascript:alert(1)", "title": "Bad XSS"}},
                    {"web": {"uri": "https://www.isro.gov.in/missions", "title": "ISRO Official"}},
                    {"web": {"uri": "https://www.isro.gov.in/missions", "title": "Duplicate ISRO"}},
                    {"web": {"uri": "http://example.com/news", "title": ""}},
                ],
            }
        }
        sources, queries, is_grounded = self.engine.extract_grounding_metadata(cand)
        self.assertTrue(is_grounded)
        self.assertEqual(queries, ["ISRO Chandrayaan", "India Space News"])
        self.assertEqual(len(sources), 2)
        self.assertEqual(sources[0]["url"], "https://www.isro.gov.in/missions")
        self.assertEqual(sources[1]["url"], "http://example.com/news")
        self.assertEqual(sources[1]["title"], "example.com")

        # Empty grounding yields is_grounded = False
        s2, q2, g2 = self.engine.extract_grounding_metadata({})
        self.assertFalse(g2)
        self.assertEqual(s2, [])
        self.assertEqual(q2, [])

    def test_discover_web_summary_and_creator_search_assist_with_grounding(self):
        def grounded_gemini(payload, timeout=10):
            user_text = payload["contents"][0]["parts"][0]["text"]
            is_assist = "Format:" in user_text
            answer_text = (
                '{"suggestedText":"Watch India\'s latest space milestone unfold! 🚀","hashtags":["#ISRO","CreatorIndia","#SpaceTech"]}'
                if is_assist else
                "ISRO continues advancing lunar and orbital exploration missions in 2026."
            )
            return {
                "candidates": [{
                    "content": {"parts": [{"text": answer_text}]},
                    "groundingMetadata": {
                        "webSearchQueries": ["ISRO latest mission 2026"],
                        "groundingChunks": [
                            {"web": {"uri": "https://www.isro.gov.in/latest", "title": "ISRO Updates"}}
                        ],
                    },
                }]
            }, None

        grounded_engine = SocialPlatformEngine(
            self.tmp_dir, ads_engine=self.ads, gemini_fn=grounded_gemini, now_ms_fn=lambda: self.clock_ms
        )

        disc = grounded_engine.discover_web_summary("ISRO missions", caller_id="user_aarav", username="@aarav")
        self.assertEqual(disc["status"], "ok")
        self.assertTrue(disc["isGrounded"])
        self.assertEqual(disc["searchQueries"], ["ISRO latest mission 2026"])
        self.assertEqual(disc["sources"][0]["url"], "https://www.isro.gov.in/latest")

        assist = grounded_engine.creator_search_assist(
            mode="HASHTAGS",
            topic="ISRO rocket launch",
            post_type="REEL",
            caller_id="user_aarav",
            username="@aarav"
        )
        self.assertEqual(assist["status"], "ok")
        self.assertTrue(assist["isGrounded"])
        self.assertIn("#ISRO", assist["hashtags"])
        self.assertIn("#CreatorIndia", assist["hashtags"])
        self.assertEqual(assist["sources"][0]["title"], "ISRO Updates")

        # Unconfigured engine returns honest unavailable status with no mock citations
        offline_engine = SocialPlatformEngine(self.tmp_dir, ads_engine=self.ads, gemini_fn=None)
        offline_disc = offline_engine.discover_web_summary("ISRO missions")
        self.assertEqual(offline_disc["status"], "unavailable")
        self.assertFalse(offline_disc["isGrounded"])
        self.assertEqual(offline_disc["sources"], [])


if __name__ == "__main__":
    unittest.main()
