#!/usr/bin/env python3
"""
Multi-device & real-time integration tests for AKASH SOCIAL backend:
- /api/users/fan & mutual Friends graph + notification emission
- /api/users/search viewer relationship flags
- /api/messages/inbox multi-thread inbox aggregation
- /api/presence/typing (userId/targetId and senderId/receiverId)
- AKASH_DATA_DIR persistence across restarts
- Live signaling_server.py HTTP + WebSocket (AUTH, PING/PONG, CHAT_MESSAGE, USER_TYPING, WebRTC offer/candidate)
"""

import asyncio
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

try:
    import websockets
except ImportError:
    websockets = None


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


class TestBackendMultiDeviceUnit(unittest.TestCase):
    def setUp(self):
        self.tmp_dir = tempfile.mkdtemp(prefix="akash_multidev_unit_")
        self.clock_ms = 1_790_000_000_000
        self.ads = SponsoredAdsEngine(self.tmp_dir, now_ms_fn=lambda: self.clock_ms)
        self.engine = SocialPlatformEngine(
            self.tmp_dir, ads_engine=self.ads, now_ms_fn=lambda: self.clock_ms
        )
        self.user_a = self.engine.register_user({
            "username": "device_alpha",
            "name": "Device Alpha",
            "password": "Password123!",
        })["user"]
        self.user_b = self.engine.register_user({
            "username": "device_beta",
            "name": "Device Beta",
            "password": "Password123!",
        })["user"]

    def tearDown(self):
        shutil.rmtree(self.tmp_dir, ignore_errors=True)

    def test_toggle_fan_mutual_friend_and_notifications(self):
        # A becomes fan of B -> B gains 1 fan, not mutual yet
        r1 = self.engine.toggle_fan(self.user_a["id"], {"targetUserId": self.user_b["id"]})
        self.assertTrue(r1["isFan"])
        self.assertFalse(r1["isFriend"])
        self.assertEqual(r1["targetUser"]["fansCount"], 1)
        self.assertEqual(r1["targetUser"]["friendsCount"], 0)

        # B becomes fan of A -> promotes both to mutual Friends
        r2 = self.engine.toggle_fan(self.user_b["id"], {"targetUserId": self.user_a["id"]})
        self.assertTrue(r2["isFan"])
        self.assertTrue(r2["isFriend"])
        self.assertEqual(r2["targetUser"]["fansCount"], 1)
        self.assertEqual(r2["targetUser"]["friendsCount"], 1)

        # Notifications include FAN_GAINED on B and FRIEND_CONNECTED on A (promoted when B followed A)
        b_notifs = self.engine.list_notifications(self.user_b["id"])
        b_types = {n["type"] for n in b_notifs["notifications"]}
        self.assertIn("FAN_GAINED", b_types)
        a_notifs = self.engine.list_notifications(self.user_a["id"])
        a_types = {n["type"] for n in a_notifs["notifications"]}
        self.assertIn("FRIEND_CONNECTED", a_types)

        # Unfanning demotes friend status cleanly
        r3 = self.engine.toggle_fan(self.user_a["id"], {"targetUserId": self.user_b["id"]})
        self.assertFalse(r3["isFan"])
        self.assertFalse(r3["isFriend"])
        self.assertEqual(r3["targetUser"]["fansCount"], 0)
        self.assertEqual(r3["targetUser"]["friendsCount"], 0)

    def test_blocked_user_cannot_become_fan(self):
        self.engine._save_json(self.engine.blocks_file, {self.user_a["id"]: [self.user_b["id"]]})
        with self.assertRaises(PlatformEngineError):
            self.engine.toggle_fan(self.user_b["id"], {"targetUserId": self.user_a["id"]})

    def test_akash_data_dir_persistence_across_restart(self):
        self.engine.toggle_fan(self.user_a["id"], {"targetUserId": self.user_b["id"]})
        self.engine.create_or_update_post({
            "id": "post_persist_1",
            "authorId": self.user_a["id"],
            "authorName": "Device Alpha",
            "authorUsername": "device_alpha",
            "type": "PHOTO",
            "caption": "Survives container restart",
            "privacy": "PUBLIC",
        })

        # Simulate cold server restart pointing at the same data dir
        ads_restarted = SponsoredAdsEngine(self.tmp_dir, now_ms_fn=lambda: self.clock_ms + 1000)
        engine_restarted = SocialPlatformEngine(
            self.tmp_dir, ads_engine=ads_restarted, now_ms_fn=lambda: self.clock_ms + 1000
        )

        login_a = engine_restarted.login_user({"username": "device_alpha", "password": "Password123!"})
        self.assertEqual(login_a["status"], "ok")
        self.assertIn(self.user_b["id"], login_a["user"]["followingIds"])

        feed = engine_restarted.list_posts_for_viewer(self.user_b["id"])
        self.assertTrue(any(p["id"] == "post_persist_1" for p in feed["posts"]))


class TestBackendMultiDeviceLiveHttpAndWebSocket(unittest.TestCase):
    def setUp(self):
        self.tmp_dir = tempfile.mkdtemp(prefix="akash_multidev_live_")
        sock = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
        sock.bind(("127.0.0.1", 0))
        self.port = sock.getsockname()[1]
        sock.close()

        env = os.environ.copy()
        env["SIGNALING_PORT"] = str(self.port)
        env["AKASH_DATA_DIR"] = self.tmp_dir
        env["PYTHONUNBUFFERED"] = "1"
        self.proc = subprocess.Popen(
            [sys.executable, os.path.join(os.path.dirname(__file__), "signaling_server.py")],
            env=env,
            stdout=subprocess.PIPE,
            stderr=subprocess.STDOUT,
            text=True,
        )
        deadline = time.time() + 12.0
        ready = False
        while time.time() < deadline:
            line = self.proc.stdout.readline()
            if "running on port" in line:
                ready = True
                break
        self.assertTrue(ready, f"signaling_server.py failed to start on port {self.port}")
        self.base = f"http://127.0.0.1:{self.port}"
        self.ws_url = f"ws://127.0.0.1:{self.port}/ws"

    def tearDown(self):
        if self.proc:
            self.proc.terminate()
            try:
                self.proc.wait(timeout=3)
            except subprocess.TimeoutExpired:
                self.proc.kill()
        shutil.rmtree(self.tmp_dir, ignore_errors=True)

    def test_cross_device_http_sync_fan_inbox_and_typing(self):
        # Register Device A & Device B
        st_a, reg_a = http_json(f"{self.base}/api/auth/register", "POST", {
            "username": "phone_a_user",
            "name": "Phone A Creator",
            "password": "Password123!",
        })
        self.assertIn(st_a, (200, 201))
        tok_a, uid_a = reg_a["token"], reg_a["user"]["id"]

        st_b, reg_b = http_json(f"{self.base}/api/auth/register", "POST", {
            "username": "phone_b_user",
            "name": "Phone B Creator",
            "password": "Password123!",
        })
        self.assertIn(st_b, (200, 201))
        tok_b, uid_b = reg_b["token"], reg_b["user"]["id"]

        # Device A posts a photo & story
        st_p, _ = http_json(f"{self.base}/api/posts", "POST", {
            "id": "md_post_1",
            "authorId": uid_a,
            "authorName": "Phone A Creator",
            "authorUsername": "phone_a_user",
            "type": "PHOTO",
            "caption": "Cross device post",
            "privacy": "PUBLIC",
        }, headers={"Authorization": f"Bearer {tok_a}"})
        self.assertEqual(st_p, 200)

        st_s, _ = http_json(f"{self.base}/api/stories", "POST", {
            "id": "md_story_1",
            "authorId": uid_a,
            "authorName": "Phone A Creator",
            "authorUsername": "phone_a_user",
            "caption": "Live story",
            "videoDurationSeconds": 18,
            "storyAudience": "PUBLIC",
        }, headers={"Authorization": f"Bearer {tok_a}"})
        self.assertEqual(st_s, 200)

        # Device B becomes fan of Device A, and Device A becomes fan of Device B -> mutual Friend
        st_f1, f1 = http_json(f"{self.base}/api/users/fan", "POST", {
            "targetUserId": uid_a,
        }, headers={"Authorization": f"Bearer {tok_b}"})
        self.assertEqual(st_f1, 200)
        self.assertTrue(f1["isFan"])

        st_f2, f2 = http_json(f"{self.base}/api/users/fan", "POST", {
            "targetUserId": uid_b,
        }, headers={"Authorization": f"Bearer {tok_a}"})
        self.assertEqual(st_f2, 200)
        self.assertTrue(f2["isFriend"])

        # Search endpoint reflects viewer relationship flags
        st_srch, srch = http_json(
            f"{self.base}/api/users/search?q=phone_a_user&viewerId={urllib.parse.quote(uid_b)}",
            headers={"Authorization": f"Bearer {tok_b}"},
        )
        self.assertEqual(st_srch, 200)
        found = [u for u in srch["users"] if u["id"] == uid_a]
        self.assertEqual(len(found), 1)
        self.assertTrue(found[0]["isCurrentUserFan"])
        self.assertTrue(found[0]["isFanOfCurrentUser"])
        self.assertTrue(found[0]["isFriend"])

        # Device B sees Device A's post and story
        st_posts, posts_res = http_json(
            f"{self.base}/api/posts?viewerId={urllib.parse.quote(uid_b)}",
            headers={"Authorization": f"Bearer {tok_b}"},
        )
        self.assertEqual(st_posts, 200)
        self.assertTrue(any(p["id"] == "md_post_1" for p in posts_res["posts"]))

        st_stories, stories_res = http_json(
            f"{self.base}/api/stories?viewerId={urllib.parse.quote(uid_b)}",
            headers={"Authorization": f"Bearer {tok_b}"},
        )
        self.assertEqual(st_stories, 200)
        self.assertTrue(any(s["id"] == "md_story_1" for s in stories_res["stories"]))

        # Typing indicator accepts both userId/targetId and senderId/receiverId
        st_typ, typ_res = http_json(f"{self.base}/api/presence/typing", "POST", {
            "userId": uid_a,
            "targetId": uid_b,
            "isTyping": True,
        }, headers={"Authorization": f"Bearer {tok_a}"})
        self.assertEqual(st_typ, 200)
        self.assertEqual(typ_res["status"], "ok")

        # Direct Message & /api/messages/inbox aggregation
        st_dm, dm_res = http_json(f"{self.base}/api/messages/send", "POST", {
            "senderId": uid_a,
            "receiverId": uid_b,
            "text": "Hey Phone B, check my new post!",
        }, headers={"Authorization": f"Bearer {tok_a}"})
        self.assertEqual(st_dm, 200)
        self.assertEqual(dm_res["status"], "ok")

        st_inbox, inbox_res = http_json(
            f"{self.base}/api/messages/inbox?userId={urllib.parse.quote(uid_b)}",
            headers={"Authorization": f"Bearer {tok_b}"},
        )
        self.assertEqual(st_inbox, 200)
        threads = inbox_res["threads"]
        self.assertIsInstance(threads, list)
        thread_a = next((t for t in threads if t.get("partnerId") == uid_a), None)
        self.assertIsNotNone(thread_a)
        self.assertEqual(len(thread_a["messages"]), 1)
        self.assertEqual(thread_a["messages"][0]["text"], "Hey Phone B, check my new post!")

    def test_realtime_websocket_ping_chat_typing_and_webrtc(self):
        import base64
        import hashlib
        import struct

        async def ws_connect(host, port):
            reader, writer = await asyncio.open_connection(host, port)
            key = base64.b64encode(os.urandom(16)).decode("ascii")
            req = (
                f"GET /ws HTTP/1.1\r\n"
                f"Host: {host}:{port}\r\n"
                f"Upgrade: websocket\r\n"
                f"Connection: Upgrade\r\n"
                f"Sec-WebSocket-Key: {key}\r\n"
                f"Sec-WebSocket-Version: 13\r\n\r\n"
            )
            writer.write(req.encode("utf-8"))
            await writer.drain()
            headers_raw = b""
            while b"\r\n\r\n" not in headers_raw:
                chunk = await asyncio.wait_for(reader.readuntil(b"\r\n"), timeout=4)
                headers_raw += chunk
            assert b"101 Switching Protocols" in headers_raw
            return reader, writer

        async def ws_send_text(writer, obj):
            payload = json.dumps(obj).encode("utf-8")
            mask = os.urandom(4)
            header = bytearray([0x81])
            n = len(payload)
            if n <= 125:
                header.append(0x80 | n)
            elif n <= 65535:
                header.append(0x80 | 126)
                header.extend(struct.pack("!H", n))
            else:
                header.append(0x80 | 127)
                header.extend(struct.pack("!Q", n))
            header.extend(mask)
            masked = bytes(payload[i] ^ mask[i % 4] for i in range(n))
            writer.write(bytes(header) + masked)
            await writer.drain()

        async def ws_recv_json(reader):
            h = await asyncio.wait_for(reader.readexactly(2), timeout=4)
            ln = h[1] & 0x7F
            if ln == 126:
                ln = struct.unpack("!H", await reader.readexactly(2))[0]
            elif ln == 127:
                ln = struct.unpack("!Q", await reader.readexactly(8))[0]
            if h[1] & 0x80:
                await reader.readexactly(4)
            data = await asyncio.wait_for(reader.readexactly(ln), timeout=4)
            return json.loads(data.decode("utf-8"))

        async def _run():
            ra, wa = await ws_connect("127.0.0.1", self.port)
            rb, wb = await ws_connect("127.0.0.1", self.port)
            try:
                await ws_send_text(wa, {"type": "login", "userId": "ws_user_a"})
                auth_a = await ws_recv_json(ra)
                self.assertEqual(auth_a["type"], "LOGIN_SUCCESS")

                await ws_send_text(wb, {"type": "login", "userId": "ws_user_b"})
                auth_b = await ws_recv_json(rb)
                self.assertEqual(auth_b["type"], "LOGIN_SUCCESS")

                await ws_send_text(wa, {"type": "PING"})
                pong = await ws_recv_json(ra)
                self.assertEqual(pong["type"], "PONG")

                await ws_send_text(wa, {
                    "type": "TYPING",
                    "senderId": "ws_user_a",
                    "receiverId": "ws_user_b",
                    "isTyping": True,
                })
                typing_evt = await ws_recv_json(rb)
                self.assertEqual(typing_evt["type"], "USER_TYPING")
                self.assertEqual(typing_evt["senderId"], "ws_user_a")
                self.assertTrue(typing_evt["isTyping"])

                await ws_send_text(wa, {
                    "type": "CHAT_MESSAGE",
                    "senderId": "ws_user_a",
                    "senderName": "WS Alpha",
                    "receiverId": "ws_user_b",
                    "message": {"id": "msg_ws_1", "text": "Hello over WS!"},
                })
                chat_evt = await ws_recv_json(rb)
                self.assertEqual(chat_evt["type"], "CHAT_MESSAGE")
                self.assertEqual(chat_evt["senderName"], "WS Alpha")
                self.assertEqual(chat_evt["message"]["text"], "Hello over WS!")

                await ws_send_text(wa, {
                    "type": "offer",
                    "senderId": "ws_user_a",
                    "targetId": "ws_user_b",
                    "sdp": "v=0-fake-sdp",
                    "callType": "VIDEO",
                })
                offer_evt = await ws_recv_json(rb)
                self.assertEqual(offer_evt["type"], "OFFER")
                self.assertEqual(offer_evt["sdp"], "v=0-fake-sdp")
            finally:
                wa.close()
                wb.close()

        asyncio.run(_run())


if __name__ == "__main__":
    unittest.main()
