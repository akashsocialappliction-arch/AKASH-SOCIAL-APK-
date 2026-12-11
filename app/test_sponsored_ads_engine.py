#!/usr/bin/env python3
import asyncio
import json
import os
import shutil
import tempfile
import threading
import unittest
import urllib.error
import urllib.request

from sponsored_ads_engine import SponsoredAdsEngine, AdsEngineError
import signaling_server


class FakeClock:
    def __init__(self, initial_ms=1_795_000_000_000):  # Nov 2026
        self.now = initial_ms

    def __call__(self):
        return self.now

    def advance_seconds(self, sec):
        self.now += int(sec * 1000)

    def advance_days(self, days):
        self.now += int(days * 86400 * 1000)


DEFAULT_USERS = [
    {"id": "user_akash_dev", "username": "akash_dev", "isOwner": True, "role": "OWNER"},
    {"id": "user_aarav", "username": "aarav_creates", "isOwner": False, "role": "USER"},
    {"id": "user_priya", "username": "priya_art", "isOwner": False, "role": "USER"},
]


class SponsoredAdsEngineTest(unittest.TestCase):
    def setUp(self):
        self.tmp_dir = tempfile.mkdtemp(prefix="akash_ads_test_")
        self.clock = FakeClock()
        self.engine = SponsoredAdsEngine(self.tmp_dir, now_ms_fn=self.clock)
        login = self.engine.setup_owner_passkey("user_akash_dev", "owner_pass_99", DEFAULT_USERS)
        self.owner_headers = {
            "Authorization": f"Bearer {login['token']}",
            "X-User-Id": "user_akash_dev",
        }

    def tearDown(self):
        shutil.rmtree(self.tmp_dir, ignore_errors=True)

    def _sample_campaign_payload(self, sponsor="Zeppo Pizza", title="Fresh Slices Deal", reward=25, budget=100, max_comp=4, per_user=2, daily_cap=2, duration=15, pct=80):
        now = self.clock()
        return {
            "sponsorName": sponsor,
            "sponsorLogoUrl": "/api/media/stream/ad_logo_zeppo.png",
            "category": "Food & Dining",
            "title": title,
            "description": "Crispy artisan pizza baked hot.",
            "thumbnailUrl": "/api/media/stream/ad_thumb_zeppo.jpg",
            "videoUrl": "/api/media/stream/ad_video_zeppo.mp4",
            "videoDurationSeconds": duration,
            "startAtMs": now - 1000,
            "endAtMs": now + 7 * 86400 * 1000,
            "rewardAmount": reward,
            "completionPercentRequired": pct,
            "minWatchSecondsRequired": int(duration * pct / 100),
            "maxEligibleCompletions": max_comp,
            "totalBudget": budget,
            "perUserLimit": per_user,
            "dailyFrequencyCap": daily_cap,
            "publishImmediately": True,
        }

    def test_1_owner_rbac_and_normal_user_rejection(self):
        # First-time setup cannot be called twice or by normal users
        with self.assertRaises(AdsEngineError) as ctx:
            self.engine.setup_owner_passkey("user_aarav", "hack123", DEFAULT_USERS)
        self.assertEqual(ctx.exception.status, 403)

        # Normal user login fails even if knowing passkey
        with self.assertRaises(AdsEngineError) as ctx2:
            self.engine.login_owner("user_aarav", "owner_pass_99", DEFAULT_USERS)
        self.assertEqual(ctx2.exception.status, 403)

        # Unauthenticated request rejected
        with self.assertRaises(AdsEngineError) as ctx3:
            self.engine.require_owner_auth({}, DEFAULT_USERS)
        self.assertEqual(ctx3.exception.status, 401)

        # Tampered token rejected
        with self.assertRaises(AdsEngineError) as ctx4:
            self.engine.require_owner_auth({"Authorization": self.owner_headers["Authorization"] + "dead"}, DEFAULT_USERS)
        self.assertEqual(ctx4.exception.status, 403)

        # Valid owner passes
        self.assertEqual(self.engine.require_owner_auth(self.owner_headers, DEFAULT_USERS), "user_akash_dev")

    def test_2_prohibited_categories_and_urls_blocked(self):
        bad_cat = self._sample_campaign_payload()
        bad_cat["category"] = "Online Gambling & Betting"
        with self.assertRaises(AdsEngineError) as ctx:
            self.engine.create_campaign(bad_cat, "user_akash_dev")
        self.assertEqual(ctx.exception.code, "PROHIBITED_CATEGORY")

        bad_url = self._sample_campaign_payload()
        bad_url["videoUrl"] = "javascript:alert(1)"
        with self.assertRaises(AdsEngineError) as ctx2:
            self.engine.create_campaign(bad_url, "user_akash_dev")
        self.assertEqual(ctx2.exception.code, "UNSAFE_MEDIA_URL")

    def test_3_empty_state_no_fake_ads_and_status_filtering(self):
        # Empty state returns None (no fake ads)
        res = self.engine.get_eligible_campaign_for_user("user_aarav")
        self.assertIsNone(res["campaign"])
        self.assertEqual(res["eligibleCount"], 0)

        # Draft campaign is hidden
        draft_payload = self._sample_campaign_payload(sponsor="Draft Brand")
        draft_payload["publishImmediately"] = False
        draft_payload["status"] = "DRAFT"
        draft = self.engine.create_campaign(draft_payload, "user_akash_dev")
        self.assertEqual(draft["status"], "DRAFT")
        self.assertIsNone(self.engine.get_eligible_campaign_for_user("user_aarav")["campaign"])

        # Publish -> pause -> resume -> end
        self.engine.change_campaign_status(draft["id"], "PUBLISH")
        self.assertIsNotNone(self.engine.get_eligible_campaign_for_user("user_aarav")["campaign"])

        self.engine.change_campaign_status(draft["id"], "PAUSE")
        self.assertIsNone(self.engine.get_eligible_campaign_for_user("user_aarav")["campaign"])

        self.engine.change_campaign_status(draft["id"], "RESUME")
        self.assertIsNotNone(self.engine.get_eligible_campaign_for_user("user_aarav")["campaign"])

        self.engine.change_campaign_status(draft["id"], "END")
        self.assertIsNone(self.engine.get_eligible_campaign_for_user("user_aarav")["campaign"])

    def test_4_multi_campaign_rotation_fairness(self):
        c1 = self.engine.create_campaign(self._sample_campaign_payload(sponsor="Zeppo Pizza", title="Pizza Deal"), "user_akash_dev")
        c2 = self.engine.create_campaign(self._sample_campaign_payload(sponsor="Urban Threads", title="Jacket Drop"), "user_akash_dev")
        c3 = self.engine.create_campaign(self._sample_campaign_payload(sponsor="Nova Tech", title="Audio Buds"), "user_akash_dev")

        seen_order = []
        for _ in range(3):
            res = self.engine.get_eligible_campaign_for_user("user_aarav")
            self.assertEqual(res["eligibleCount"], 3)
            seen_order.append(res["campaign"]["id"])

        # All 3 distinct active campaigns rotated without repeating consecutively
        self.assertEqual(len(set(seen_order)), 3)
        self.assertEqual(set(seen_order), {c1["id"], c2["id"], c3["id"]})

    def test_5_watch_verification_replay_prevention_budget_and_limits(self):
        camp = self.engine.create_campaign(
            self._sample_campaign_payload(reward=40, budget=80, max_comp=2, per_user=1, daily_cap=1, duration=15, pct=80),
            "user_akash_dev",
        )
        # Required watch is 12 seconds
        sess = self.engine.start_watch_session("user_aarav", camp["id"])

        # Attempt immediate completion at 0s -> rejected!
        with self.assertRaises(AdsEngineError) as early:
            self.engine.complete_watch_and_reward("user_aarav", camp["id"], sess["sessionId"], sess["watchToken"], watched_seconds=15, duration_seconds=15)
        self.assertEqual(early.exception.code, "INCOMPLETE_WATCH")

        # Simulate real playback progress over 12 seconds
        self.clock.advance_seconds(6)
        self.engine.record_watch_progress("user_aarav", sess["sessionId"], sess["watchToken"], 6, 15, True, event_id="p1")
        self.clock.advance_seconds(7)
        self.engine.record_watch_progress("user_aarav", sess["sessionId"], sess["watchToken"], 13, 15, True, event_id="p2")

        # Complete watch -> reward credited atomically
        reward_res = self.engine.complete_watch_and_reward("user_aarav", camp["id"], sess["sessionId"], sess["watchToken"], 13, 15)
        self.assertTrue(reward_res["rewardGranted"])
        self.assertEqual(reward_res["rewardAmount"], 40)
        self.assertEqual(reward_res["wallet"]["balance"], 40)

        # Replay exact same session -> idempotent, zero extra credit or budget deduction
        replay_res = self.engine.complete_watch_and_reward("user_aarav", camp["id"], sess["sessionId"], sess["watchToken"], 13, 15)
        self.assertFalse(replay_res["rewardGranted"])
        self.assertTrue(replay_res["alreadyRewarded"])
        self.assertEqual(self.engine.get_user_wallet("user_aarav")["wallet"]["balance"], 40)

        # Per-user limit reached for user_aarav -> no longer eligible
        self.assertIsNone(self.engine.get_eligible_campaign_for_user("user_aarav")["campaign"])

        # Another user can still watch until budget exhausts
        sess2 = self.engine.start_watch_session("user_priya", camp["id"])
        self.clock.advance_seconds(13)
        self.engine.record_watch_progress("user_priya", sess2["sessionId"], sess2["watchToken"], 13, 15, True)
        self.engine.complete_watch_and_reward("user_priya", camp["id"], sess2["sessionId"], sess2["watchToken"], 13, 15)

        # Budget is now 0 / max completions 2 -> nobody eligible & status BUDGET_EXHAUSTED
        campaigns = self.engine.list_campaigns_admin()
        self.assertEqual(campaigns[0]["remainingBudget"], 0)
        self.assertEqual(campaigns[0]["effectiveStatus"], "BUDGET_EXHAUSTED")

    def test_6_analytics_unique_repeat_completion_rate_and_date_filters(self):
        camp = self.engine.create_campaign(
            self._sample_campaign_payload(reward=20, budget=200, max_comp=10, per_user=5, daily_cap=5, duration=10, pct=80),
            "user_akash_dev",
        )
        # Day 1: user_aarav starts twice & completes once; user_priya starts once & completes once
        s1 = self.engine.start_watch_session("user_aarav", camp["id"])
        self.clock.advance_seconds(9)
        self.engine.complete_watch_and_reward("user_aarav", camp["id"], s1["sessionId"], s1["watchToken"], 9, 10)

        s2 = self.engine.start_watch_session("user_aarav", camp["id"])  # abandons without completing

        s3 = self.engine.start_watch_session("user_priya", camp["id"])
        self.clock.advance_seconds(9)
        self.engine.complete_watch_and_reward("user_priya", camp["id"], s3["sessionId"], s3["watchToken"], 9, 10)

        # Advance 2 days -> user_priya completes again (day 3)
        self.clock.advance_days(2)
        s4 = self.engine.start_watch_session("user_priya", camp["id"])
        self.clock.advance_seconds(9)
        self.engine.complete_watch_and_reward("user_priya", camp["id"], s4["sessionId"], s4["watchToken"], 9, 10)

        all_report = self.engine.get_campaign_analytics(camp["id"], range_key="all")
        self.assertEqual(all_report["totalStarts"], 4)
        self.assertEqual(all_report["totalCompletions"], 3)
        self.assertEqual(all_report["uniqueViewers"], 2)
        self.assertEqual(all_report["repeatViewers"], 2)  # both had >=2 starts
        self.assertEqual(all_report["completionRatePercent"], 75.0)
        self.assertEqual(all_report["totalRewardsDistributed"], 60)
        self.assertEqual(all_report["remainingBudget"], 140)
        self.assertEqual(all_report["timezone"], "Asia/Kolkata")
        self.assertEqual(len(all_report["dailyBreakdown"]), 2)

        today_report = self.engine.get_campaign_analytics(camp["id"], range_key="today")
        self.assertEqual(today_report["totalStarts"], 1)
        self.assertEqual(today_report["totalCompletions"], 1)
        self.assertEqual(today_report["totalRewardsDistributed"], 20)
        self.assertEqual(today_report["uniqueViewers"], 1)
        self.assertEqual(today_report["repeatViewers"], 0)

    def test_7_owner_password_reset_manual_setup_and_change_flow(self):
        # Seed a campaign & wallet to prove reset never deletes app data
        camp = self.engine.create_campaign(self._sample_campaign_payload(), "user_akash_dev")
        old_token_headers = dict(self.owner_headers)

        # Normal user cannot reset or change owner password
        with self.assertRaises(AdsEngineError) as non_owner_reset:
            self.engine.reset_owner_passkey("user_aarav", "anything", DEFAULT_USERS)
        self.assertEqual(non_owner_reset.exception.status, 403)

        # Public bypass blocked when OWNER_RECOVERY_SECRET is unset
        prev_rec = os.environ.pop("OWNER_RECOVERY_SECRET", None)
        try:
            with self.assertRaises(AdsEngineError) as no_rec:
                self.engine.reset_owner_passkey("user_akash_dev", "", DEFAULT_USERS)
            self.assertEqual(no_rec.exception.status, 403)
            self.assertEqual(no_rec.exception.code, "RECOVERY_SECRET_NOT_CONFIGURED")

            # Set server-only OWNER_RECOVERY_SECRET and verify wrong secret is rejected
            os.environ["OWNER_RECOVERY_SECRET"] = "deploy-recovery-9876"
            with self.assertRaises(AdsEngineError) as bad_rec:
                self.engine.reset_owner_passkey("user_akash_dev", "wrong-secret", DEFAULT_USERS)
            self.assertEqual(bad_rec.exception.status, 401)
            self.assertEqual(bad_rec.exception.code, "INVALID_RECOVERY_SECRET")

            # Valid recovery secret clears old hash without auto-generating any password
            reset_res = self.engine.reset_owner_passkey("user_akash_dev", "deploy-recovery-9876", DEFAULT_USERS)
            self.assertTrue(reset_res["requiresSetup"])
            status = self.engine.get_owner_auth_status()
            self.assertFalse(status["isConfigured"])
            self.assertTrue(status["requiresSetup"])
            self.assertFalse(status["hasPasswordHash"])
            self.assertTrue(status["hasRecoverySecret"])

            # Previous bearer token is revoked after reset
            with self.assertRaises(AdsEngineError) as revoked_tok:
                self.engine.require_owner_auth(old_token_headers, DEFAULT_USERS)
            self.assertEqual(revoked_tok.exception.status, 403)

            # Login before manual setup returns 428 SETUP_REQUIRED
            with self.assertRaises(AdsEngineError) as need_setup:
                self.engine.login_owner("user_akash_dev", "owner_pass_99", DEFAULT_USERS)
            self.assertEqual(need_setup.exception.status, 428)

            # Manual setup enforces confirm match & length >= 6
            with self.assertRaises(AdsEngineError) as mismatch:
                self.engine.setup_owner_passkey("user_akash_dev", "NewPass!2026", DEFAULT_USERS, confirm_passkey="Different!2026")
            self.assertEqual(mismatch.exception.code, "PASSKEY_MISMATCH")

            setup_res = self.engine.setup_owner_passkey("user_akash_dev", "NewPass!2026", DEFAULT_USERS, confirm_passkey="NewPass!2026")
            new_headers = {"Authorization": f"Bearer {setup_res['token']}", "X-User-Id": "user_akash_dev"}

            # Old password rejected, new password accepted
            with self.assertRaises(AdsEngineError):
                self.engine.login_owner("user_akash_dev", "owner_pass_99", DEFAULT_USERS)
            relogin = self.engine.login_owner("user_akash_dev", "NewPass!2026", DEFAULT_USERS)
            self.assertTrue(bool(relogin["token"]))

            # Authenticated password change rejects wrong current password and updates cleanly
            with self.assertRaises(AdsEngineError):
                self.engine.change_owner_passkey("user_akash_dev", new_headers, "WrongCur", "FinalPass!77", "FinalPass!77", DEFAULT_USERS)

            ch_res = self.engine.change_owner_passkey("user_akash_dev", new_headers, "NewPass!2026", "FinalPass!77", "FinalPass!77", DEFAULT_USERS)
            self.assertTrue(bool(ch_res["token"]))
            with self.assertRaises(AdsEngineError):
                self.engine.login_owner("user_akash_dev", "NewPass!2026", DEFAULT_USERS)
            self.assertTrue(bool(self.engine.login_owner("user_akash_dev", "FinalPass!77", DEFAULT_USERS)["token"]))

            # CLI reset removes password hash cleanly while preserving campaign data
            self.engine.clear_owner_password_cli()
            self.assertTrue(self.engine.get_owner_auth_status()["requiresSetup"])
            self.assertEqual(len(self.engine.list_campaigns_admin()), 1)
            self.assertEqual(self.engine.list_campaigns_admin()[0]["id"], camp["id"])
        finally:
            if prev_rec is None:
                os.environ.pop("OWNER_RECOVERY_SECRET", None)
            else:
                os.environ["OWNER_RECOVERY_SECRET"] = prev_rec


class LiveServerHttpTest(unittest.TestCase):
    """End-to-end live TCP HTTP test against signaling_server.handle_client"""

    def setUp(self):
        self.tmp_dir = tempfile.mkdtemp(prefix="akash_http_test_")
        self.orig_engine = signaling_server.ads_engine
        self.orig_upload_dir = signaling_server.MEDIA_UPLOAD_DIR
        self.orig_users_file = signaling_server.USERS_DB_FILE
        signaling_server.MEDIA_UPLOAD_DIR = os.path.join(self.tmp_dir, "media_uploads")
        os.makedirs(signaling_server.MEDIA_UPLOAD_DIR, exist_ok=True)
        signaling_server.USERS_DB_FILE = os.path.join(self.tmp_dir, "users_db.json")
        with open(signaling_server.USERS_DB_FILE, "w", encoding="utf-8") as f:
            json.dump(DEFAULT_USERS, f)
        self.clock = FakeClock()
        signaling_server.ads_engine = SponsoredAdsEngine(self.tmp_dir, now_ms_fn=self.clock)

        self.loop = asyncio.new_event_loop()
        self.port = None
        ready = threading.Event()

        def run_srv():
            asyncio.set_event_loop(self.loop)
            srv = self.loop.run_until_complete(asyncio.start_server(signaling_server.handle_client, "127.0.0.1", 0))
            self.port = srv.sockets[0].getsockname()[1]
            ready.set()
            try:
                self.loop.run_forever()
            finally:
                srv.close()
                self.loop.run_until_complete(srv.wait_closed())

        self.thread = threading.Thread(target=run_srv, daemon=True)
        self.thread.start()
        ready.wait(timeout=5)

    def tearDown(self):
        self.loop.call_soon_threadsafe(self.loop.stop)
        self.thread.join(timeout=3)
        signaling_server.ads_engine = self.orig_engine
        signaling_server.MEDIA_UPLOAD_DIR = self.orig_upload_dir
        signaling_server.USERS_DB_FILE = self.orig_users_file
        shutil.rmtree(self.tmp_dir, ignore_errors=True)

    def _req(self, method, path, body=None, headers=None, raw_bytes=None):
        url = f"http://127.0.0.1:{self.port}{path}"
        hdrs = dict(headers or {})
        data = None
        if raw_bytes is not None:
            data = raw_bytes
        elif body is not None:
            data = json.dumps(body).encode("utf-8")
            hdrs.setdefault("Content-Type", "application/json")
        req = urllib.request.Request(url, data=data, headers=hdrs, method=method)
        try:
            with urllib.request.urlopen(req, timeout=5) as resp:
                return resp.status, resp.read()
        except urllib.error.HTTPError as e:
            return e.code, e.read()

    def test_end_to_end_http_rbac_upload_stream_and_reward(self):
        # 1. Setup owner over HTTP
        st, raw = self._req("POST", "/api/owner/auth/setup", {"userId": "user_akash_dev", "passkey": "akash_secure_77"})
        self.assertEqual(st, 200)
        token = json.loads(raw)["token"]
        owner_hdrs = {"Authorization": f"Bearer {token}", "X-User-Id": "user_akash_dev"}

        # 2. Normal user blocked from admin route and ad upload
        st, _ = self._req("POST", "/api/admin/ads/campaigns", {"title": "Hack"}, headers={"X-User-Id": "user_aarav"})
        self.assertEqual(st, 401)
        st, _ = self._req("POST", "/api/media/upload", raw_bytes=b"1234", headers={"Content-Type": "video/mp4", "X-Media-Kind": "ad_video", "X-User-Id": "user_aarav"})
        self.assertEqual(st, 401)

        # 3. Owner uploads ad video, thumbnail, and logo
        st, up_vid = self._req("POST", "/api/media/upload", raw_bytes=b"FAKE_MP4_BYTES_0123456789", headers={
            **owner_hdrs, "Content-Type": "video/mp4", "X-File-Name": "zeppo_promo.mp4", "X-Media-Kind": "ad_video"
        })
        self.assertEqual(st, 200)
        vid_url = json.loads(up_vid)["mediaUrl"]

        # Range request streaming works with 206 Partial Content
        st, chunk = self._req("GET", vid_url, headers={"Range": "bytes=0-9"})
        self.assertEqual(st, 206)
        self.assertEqual(chunk, b"FAKE_MP4_B")

        # 4. Owner creates & publishes campaign
        st, camp_raw = self._req("POST", "/api/admin/ads/campaigns", {
            "sponsorName": "Zeppo Pizza",
            "category": "Food & Dining",
            "title": "Woodfired Margherita",
            "description": "Hot pizza delivered fast",
            "videoUrl": vid_url,
            "videoDurationSeconds": 10,
            "completionPercentRequired": 80,
            "minWatchSecondsRequired": 8,
            "rewardAmount": 50,
            "maxEligibleCompletions": 5,
            "totalBudget": 250,
            "perUserLimit": 1,
            "dailyFrequencyCap": 1,
            "startAtMs": self.clock() - 1000,
            "endAtMs": self.clock() + 86400_000,
            "publishImmediately": True,
        }, headers=owner_hdrs)
        self.assertEqual(st, 200)
        camp_id = json.loads(camp_raw)["campaign"]["id"]

        # 5. User fetches eligible ad, starts watch, completes after 8s, earns 50 reward coins
        st, elig_raw = self._req("GET", "/api/ads/eligible?userId=user_aarav")
        self.assertEqual(st, 200)
        self.assertEqual(json.loads(elig_raw)["campaign"]["id"], camp_id)

        st, start_raw = self._req("POST", "/api/ads/watch/start", {"userId": "user_aarav", "campaignId": camp_id})
        self.assertEqual(st, 200)
        start_data = json.loads(start_raw)

        self.clock.advance_seconds(9)
        st, comp_raw = self._req("POST", "/api/ads/watch/complete", {
            "userId": "user_aarav",
            "campaignId": camp_id,
            "sessionId": start_data["sessionId"],
            "watchToken": start_data["watchToken"],
            "watchedSeconds": 9,
            "durationSeconds": 10,
        })
        self.assertEqual(st, 200)
        self.assertEqual(json.loads(comp_raw)["wallet"]["balance"], 50)

        # 6. Analytics endpoint returns exact counts
        st, an_raw = self._req("GET", f"/api/admin/ads/campaigns/{camp_id}/analytics?range=today", headers=owner_hdrs)
        self.assertEqual(st, 200)
        an = json.loads(an_raw)
        self.assertEqual(an["totalStarts"], 1)
        self.assertEqual(an["totalCompletions"], 1)
        self.assertEqual(an["totalRewardsDistributed"], 50)

    def test_owner_recovery_manual_setup_and_change_over_http(self):
        prev_rec = os.environ.pop("OWNER_RECOVERY_SECRET", None)
        try:
            # 1. Unknown/legacy password exists initially
            st, raw = self._req("POST", "/api/owner/auth/setup", {
                "userId": "user_akash_dev",
                "passkey": "unknown_legacy_pw",
                "confirmPasskey": "unknown_legacy_pw",
            })
            self.assertEqual(st, 200)

            # 2. Reset without OWNER_RECOVERY_SECRET or Bearer session is rejected (403)
            st, _ = self._req("POST", "/api/owner/auth/reset", {"userId": "user_akash_dev", "recoverySecret": ""})
            self.assertEqual(st, 403)

            # 3. With OWNER_RECOVERY_SECRET set on server, normal user is still blocked (403)
            os.environ["OWNER_RECOVERY_SECRET"] = "akash-host-recovery-42"
            st, status_raw = self._req("GET", "/api/owner/auth/status")
            self.assertEqual(st, 200)
            self.assertTrue(json.loads(status_raw)["hasRecoverySecret"])

            st, _ = self._req("POST", "/api/owner/auth/reset", {
                "userId": "user_aarav",
                "recoverySecret": "akash-host-recovery-42",
            })
            self.assertEqual(st, 403)

            # 4. Authorized Owner clears inaccessible password
            st, rst_raw = self._req("POST", "/api/owner/auth/reset", {
                "userId": "user_akash_dev",
                "recoverySecret": "akash-host-recovery-42",
            })
            self.assertEqual(st, 200)
            self.assertTrue(json.loads(rst_raw)["requiresSetup"])

            # 5. Owner manually configures personal password
            st, set_raw = self._req("POST", "/api/owner/auth/setup", {
                "userId": "user_akash_dev",
                "passkey": "MyManualOwnerPass!26",
                "confirmPasskey": "MyManualOwnerPass!26",
            })
            self.assertEqual(st, 200)
            tok1 = json.loads(set_raw)["token"]

            # 6. Wrong password fails, exact manual password logs in
            st, _ = self._req("POST", "/api/owner/auth/login", {"userId": "user_akash_dev", "passkey": "unknown_legacy_pw"})
            self.assertEqual(st, 401)
            st, _ = self._req("POST", "/api/owner/auth/login", {"userId": "user_akash_dev", "passkey": "MyManualOwnerPass!26"})
            self.assertEqual(st, 200)

            # 7. Authenticated password change rotates token and updates accepted password
            st, ch_raw = self._req("POST", "/api/owner/auth/change-password", {
                "userId": "user_akash_dev",
                "currentPasskey": "MyManualOwnerPass!26",
                "newPasskey": "RotatedOwnerPass!99",
                "confirmPasskey": "RotatedOwnerPass!99",
            }, headers={"Authorization": f"Bearer {tok1}", "X-User-Id": "user_akash_dev"})
            self.assertEqual(st, 200)
            self.assertNotEqual(json.loads(ch_raw)["token"], tok1)

            st, _ = self._req("POST", "/api/owner/auth/login", {"userId": "user_akash_dev", "passkey": "MyManualOwnerPass!26"})
            self.assertEqual(st, 401)
            st, _ = self._req("POST", "/api/owner/auth/login", {"userId": "user_akash_dev", "passkey": "RotatedOwnerPass!99"})
            self.assertEqual(st, 200)
        finally:
            if prev_rec is None:
                os.environ.pop("OWNER_RECOVERY_SECRET", None)
            else:
                os.environ["OWNER_RECOVERY_SECRET"] = prev_rec


if __name__ == "__main__":
    unittest.main(verbosity=2)
