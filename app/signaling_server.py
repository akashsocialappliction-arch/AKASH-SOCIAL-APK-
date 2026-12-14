#!/usr/bin/env python3
"""
AKASH SOCIAL — Unified Real-Time Signaling, Direct Messaging, Presence, Credits & Version Gateway
"""

import asyncio
import base64
import hashlib
import json
import os
import struct
import sys
import time
import urllib.parse
import urllib.request
import urllib.error
from datetime import datetime, timezone, timedelta

PORT = int(os.environ.get("SIGNALING_PORT") or os.environ.get("PORT") or 8085)

DB_DIR = os.environ.get("AKASH_DATA_DIR") or os.environ.get("DATA_DIR") or os.path.dirname(os.path.abspath(__file__))
os.makedirs(DB_DIR, exist_ok=True)
CREDITS_DB_FILE = os.path.join(DB_DIR, "credits_db.json")
MESSAGES_DB_FILE = os.path.join(DB_DIR, "messages_db.json")
PRESENCE_DB_FILE = os.path.join(DB_DIR, "presence_db.json")
USERS_DB_FILE = os.path.join(DB_DIR, "users_db.json")
REPORTS_DB_FILE = os.path.join(DB_DIR, "reports_db.json")
BLOCKS_DB_FILE = os.path.join(DB_DIR, "blocks_db.json")
PRIVACY_DB_FILE = os.path.join(DB_DIR, "privacy_db.json")
MODERATION_LOGS_FILE = os.path.join(DB_DIR, "moderation_logs.json")
NOTES_DB_FILE = os.path.join(DB_DIR, "notes_db.json")
STORIES_DB_FILE = os.path.join(DB_DIR, "stories_db.json")
POSTS_DB_FILE = os.path.join(DB_DIR, "posts_db.json")
MEDIA_UPLOAD_DIR = os.path.join(DB_DIR, "media_uploads")
os.makedirs(MEDIA_UPLOAD_DIR, exist_ok=True)
MAX_VIDEO_UPLOAD_BYTES = 100 * 1024 * 1024  # 100 MB limit
MAX_AD_IMAGE_UPLOAD_BYTES = 10 * 1024 * 1024  # 10 MB limit for ad logos/thumbnails

from sponsored_ads_engine import SponsoredAdsEngine, AdsEngineError
from social_platform_engine import SocialPlatformEngine, PlatformEngineError
ads_engine = SponsoredAdsEngine(DB_DIR)

# In-memory maps
connected_sockets = {}  # user_id -> WebSocketConnection
typing_status = {}      # (sender_id, receiver_id) -> timestamp
user_recent_reports = {}   # user_id -> list of float timestamps
user_recent_messages = {}  # user_id -> list of (float timestamp, str text)

def load_json(path, default):
    if os.path.exists(path):
        try:
            with open(path, "r", encoding="utf-8") as f:
                return json.load(f)
        except Exception:
            return default
    return default

def save_json(path, data):
    try:
        with open(path, "w", encoding="utf-8") as f:
            json.dump(data, f, indent=2)
    except Exception:
        pass

# Lazily bound after call_gemini_api is defined below
platform_engine = None

def get_registered_users():
    if platform_engine is not None:
        return platform_engine.get_users_raw()
    return load_json(USERS_DB_FILE, [])

def save_user_if_new(user_data):
    users = get_registered_users()
    existing = next((u for u in users if u["id"] == user_data.get("id")), None)
    if not existing:
        users.append(user_data)
        save_json(USERS_DB_FILE, users)

# ----------------- RFC 6455 WEBSOCKET PROTOCOL IMPLEMENTATION -----------------

class WebSocketConnection:
    def __init__(self, reader, writer, user_id=None):
        self.reader = reader
        self.writer = writer
        self.user_id = user_id
        self.is_closed = False

    async def send_text(self, message_str: str):
        if self.is_closed:
            return
        try:
            payload = message_str.encode("utf-8")
            header = bytearray()
            header.append(0x81)  # FIN + Text frame
            length = len(payload)
            if length <= 125:
                header.append(length)
            elif length <= 65535:
                header.append(126)
                header.extend(struct.pack("!H", length))
            else:
                header.append(127)
                header.extend(struct.pack("!Q", length))
            self.writer.write(header + payload)
            await self.writer.drain()
        except Exception:
            self.is_closed = True

    async def read_frame(self):
        try:
            head = await self.reader.readexactly(2)
            b1, b2 = head[0], head[1]
            opcode = b1 & 0x0F
            is_masked = (b2 & 0x80) != 0
            payload_len = b2 & 0x7F

            if opcode == 0x8:  # Close frame
                return 0x8, None
            if opcode == 0x9:  # Ping
                return 0x9, None

            if payload_len == 126:
                ext = await self.reader.readexactly(2)
                payload_len = struct.unpack("!H", ext)[0]
            elif payload_len == 127:
                ext = await self.reader.readexactly(8)
                payload_len = struct.unpack("!Q", ext)[0]

            mask_key = None
            if is_masked:
                mask_key = await self.reader.readexactly(4)

            payload = await self.reader.readexactly(payload_len)
            if is_masked and mask_key:
                unmasked = bytearray(payload_len)
                for i in range(payload_len):
                    unmasked[i] = payload[i] ^ mask_key[i % 4]
                payload = bytes(unmasked)

            return opcode, payload.decode("utf-8", errors="ignore")
        except Exception:
            return None, None

    async def send_pong(self):
        try:
            self.writer.write(bytearray([0x8A, 0x00]))
            await self.writer.drain()
        except Exception:
            pass

    def close(self):
        self.is_closed = True
        try:
            self.writer.close()
        except Exception:
            pass

# ----------------- GEMINI AI GATEWAY & PROXY HELPERS -----------------

def get_gemini_api_key():
    key = os.environ.get("GEMINI_API_KEY", "").strip()
    if not key:
        for p in ["/.env", ".env", os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), ".env")]:
            if os.path.exists(p):
                try:
                    with open(p, "r", encoding="utf-8") as f:
                        for l in f:
                            if l.strip().startswith("GEMINI_API_KEY="):
                                key = l.strip().split("=", 1)[1].strip()
                                if key and key != "MY_GEMINI_API_KEY":
                                    return key
                except Exception:
                    pass
    return key

def call_gemini_api(payload, model="gemini-3.5-flash", timeout=15):
    key = get_gemini_api_key()
    if not key:
        return None, "API key not configured"
    models_to_try = [model, "gemini-4-hydrogen", "gemini-3.5-flash", "gemini-3.8-flash", "gemini-flash-latest", "gemini-3.1-flash-lite"]
    seen = set()
    for m in models_to_try:
        if m in seen:
            continue
        seen.add(m)
        url = f"https://generativelanguage.googleapis.com/v1beta/models/{m}:generateContent?key={key}"
        try:
            req = urllib.request.Request(
                url,
                data=json.dumps(payload).encode("utf-8"),
                headers={"Content-Type": "application/json"}
            )
            with urllib.request.urlopen(req, timeout=timeout) as resp:
                data = json.loads(resp.read().decode())
                return data, None
        except urllib.error.HTTPError as e:
            if e.code in [404, 429, 503]:
                continue
            return None, f"HTTP {e.code}"
        except Exception:
            continue
    return None, "Service temporarily unavailable"

platform_engine = SocialPlatformEngine(DB_DIR, ads_engine=ads_engine, gemini_fn=call_gemini_api)

def calculate_next_credit_refresh(user_data):
    """
    Finds the earliest future month (1st day at 00:00:00 IST) that has NOT been claimed or fulfilled.
    If upcoming month has been claimed early, automatically advances by one additional monthly cycle.
    """
    now_ist = datetime.now(timezone(timedelta(hours=5, minutes=30)))
    cur_year = now_ist.year
    cur_month = now_ist.month

    claimed = set(user_data.get("claimedMonths", []))
    fulfilled = set(user_data.get("fulfilledMonths", []))

    k = 1
    while True:
        target_month_num = cur_month + k
        target_year = cur_year + (target_month_num - 1) // 12
        actual_month = ((target_month_num - 1) % 12) + 1
        month_key = f"{target_year:04d}-{actual_month:02d}"

        if month_key not in claimed and month_key not in fulfilled:
            refresh_dt = datetime(target_year, actual_month, 1, 0, 0, 0, tzinfo=timezone(timedelta(hours=5, minutes=30)))
            refresh_formatted = refresh_dt.strftime("01 %B %Y, %I:%M %p IST")
            diff_sec = max(0, int((refresh_dt - now_ist).total_seconds()))
            days = diff_sec // 86400
            hours = (diff_sec % 86400) // 3600
            mins = (diff_sec % 3600) // 60
            countdown = f"{days}d {hours}h {mins}m"
            return {
                "nextRefreshDateFormatted": f"Next Credit Refresh: {refresh_formatted}",
                "nextRefreshTimestampMs": int(refresh_dt.timestamp() * 1000),
                "nextRefreshMonthKey": month_key,
                "countdown": countdown
            }
        k += 1
        if k > 24:
            break
    return {
        "nextRefreshDateFormatted": "Next Credit Refresh: 01 Next Month, 12:00 AM IST",
        "nextRefreshTimestampMs": int((now_ist + timedelta(days=30)).timestamp() * 1000),
        "nextRefreshMonthKey": "",
        "countdown": "30d 0h 0m"
    }

# ----------------- HTTP & WEBSOCKET DISPATCHER -----------------

async def handle_client(reader, writer):
    try:
        header_line = await reader.readline()
        if not header_line:
            writer.close()
            return
        req_str = header_line.decode("utf-8", errors="ignore").strip()

        headers = {}
        while True:
            line = await reader.readline()
            if not line or line == b"\r\n" or line == b"\n":
                break
            line_str = line.decode("utf-8", errors="ignore").strip()
            if ":" in line_str:
                k, v = line_str.split(":", 1)
                headers[k.strip().lower()] = v.strip()

        # Handle CORS Options
        if req_str.startswith("OPTIONS"):
            writer.write(b"HTTP/1.1 204 No Content\r\nAccess-Control-Allow-Origin: *\r\nAccess-Control-Allow-Methods: GET, POST, PUT, DELETE, OPTIONS\r\nAccess-Control-Allow-Headers: Content-Type, Authorization, X-User-Id, X-File-Name, X-Media-Kind\r\n\r\n")
            await writer.drain()
            writer.close()
            return

        # ----------------- WEBSOCKET HANDSHAKE (/ws) -----------------
        if "upgrade" in headers.get("connection", "").lower() and headers.get("upgrade", "").lower() == "websocket":
            sec_key = headers.get("sec-websocket-key", "")
            if not sec_key:
                writer.close()
                return

            accept_val = base64.b64encode(hashlib.sha1((sec_key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").encode("utf-8")).digest()).decode("utf-8")
            resp_handshake = (
                "HTTP/1.1 101 Switching Protocols\r\n"
                "Upgrade: websocket\r\n"
                "Connection: Upgrade\r\n"
                f"Sec-WebSocket-Accept: {accept_val}\r\n\r\n"
            )
            writer.write(resp_handshake.encode("utf-8"))
            await writer.drain()

            ws_conn = WebSocketConnection(reader, writer)
            user_id = None

            try:
                while True:
                    opcode, payload_str = await ws_conn.read_frame()
                    if opcode is None or opcode == 0x8:
                        break
                    if opcode == 0x9:
                        await ws_conn.send_pong()
                        continue
                    if not payload_str:
                        continue

                    try:
                        msg = json.loads(payload_str)
                    except Exception:
                        continue

                    m_type = str(msg.get("type", "")).strip().upper()

                    # 0. Heartbeat Ping
                    if m_type == "PING":
                        await ws_conn.send_text(json.dumps({"type": "PONG", "timestamp": int(time.time() * 1000)}))
                        continue

                    # 1. Login / Authenticate over WebSocket
                    if m_type in ("LOGIN", "LOGIN_ACK"):
                        user_id = msg.get("userId") or msg.get("senderId")
                        if user_id:
                            ws_conn.user_id = user_id
                            connected_sockets[user_id] = ws_conn
                            # Update presence
                            update_user_presence(user_id, True)
                            await ws_conn.send_text(json.dumps({"type": "LOGIN_SUCCESS", "userId": user_id, "timestamp": int(time.time() * 1000)}))

                    # 2. WebRTC Call Signaling (OFFER, ANSWER, ICE, REJECT, HANGUP — supports uppercase & lowercase aliases)
                    else:
                        canonical_signal = {
                            "CANDIDATE": "ICE_CANDIDATE",
                            "REJECT": "CALL_REJECT",
                            "HANGUP": "CALL_HANGUP",
                            "RINGING": "CALL_RINGING",
                        }.get(m_type, m_type)

                        if canonical_signal in ("OFFER", "ANSWER", "ICE_CANDIDATE", "CALL_REJECT", "CALL_HANGUP", "CALL_RINGING"):
                            target_id = msg.get("targetUserId") or msg.get("receiverId") or msg.get("targetId")
                            forwarded = dict(msg)
                            forwarded["type"] = canonical_signal
                            if user_id and not forwarded.get("callerId"):
                                forwarded["callerId"] = user_id
                            if target_id and target_id in connected_sockets:
                                target_conn = connected_sockets[target_id]
                                await target_conn.send_text(json.dumps(forwarded))
                            elif target_id and canonical_signal == "OFFER":
                                await ws_conn.send_text(json.dumps({"type": "CALL_ERROR", "message": "User is currently offline or unreachable."}))

                        # 3. Real-Time Chat Message via WebSocket
                        elif m_type == "CHAT_MESSAGE":
                            target_id = (msg.get("receiverId") or msg.get("targetUserId") or msg.get("targetId") or "").strip()
                            sender_id = (msg.get("senderId") or msg.get("userId") or user_id or "").strip()
                            if target_id and sender_id:
                                blocks_db = load_json(BLOCKS_DB_FILE, {})
                                if sender_id in blocks_db.get(target_id, []) or target_id in blocks_db.get(sender_id, []):
                                    await ws_conn.send_text(json.dumps({"type": "MESSAGE_ERROR", "code": "BLOCKED", "message": "Message blocked due to privacy settings."}))
                                    continue
                                msg_id = msg.get("id") or f"msg_{int(time.time() * 1000)}"
                                sender_obj = next((u for u in get_registered_users() if u.get("id") == sender_id), None)
                                msg_record = dict(msg)
                                msg_record["type"] = "CHAT_MESSAGE"
                                msg_record["id"] = msg_id
                                msg_record["senderId"] = sender_id
                                msg_record["receiverId"] = target_id
                                msg_record["senderName"] = msg.get("senderName") or (sender_obj or {}).get("name") or sender_id
                                msg_record["timestampMs"] = int(msg.get("timestampMs") or time.time() * 1000)
                                msg_record["status"] = "DELIVERED" if target_id in connected_sockets else "SENT"
                                save_message(msg_record)

                                if target_id in connected_sockets:
                                    await connected_sockets[target_id].send_text(json.dumps(msg_record))

                                await ws_conn.send_text(json.dumps({
                                    "type": "MESSAGE_DELIVERED",
                                    "messageId": msg_id,
                                    "receiverId": target_id,
                                    "status": msg_record["status"]
                                }))

                        # 4. Typing event
                        elif m_type == "TYPING":
                            target_id = (msg.get("receiverId") or msg.get("targetId") or msg.get("targetUserId") or "").strip()
                            sender_id = (msg.get("senderId") or msg.get("userId") or user_id or "").strip()
                            is_typing = bool(msg.get("isTyping", False))
                            if sender_id and target_id:
                                if is_typing:
                                    typing_status[(sender_id, target_id)] = time.time()
                                else:
                                    typing_status.pop((sender_id, target_id), None)
                                if target_id in connected_sockets:
                                    await connected_sockets[target_id].send_text(json.dumps({
                                        "type": "USER_TYPING",
                                        "senderId": sender_id,
                                        "userId": sender_id,
                                        "targetId": target_id,
                                        "isTyping": is_typing
                                    }))

                        # 5. Seen / Read Receipt via WebSocket
                        elif m_type == "SEEN":
                            sender_id = (msg.get("senderId") or msg.get("userId") or "").strip()
                            reader_id = (msg.get("readerId") or user_id or "").strip()
                            message_ids = msg.get("messageIds", [])
                            if sender_id and reader_id:
                                mark_messages_as_seen(sender_id, reader_id, message_ids)
                                if sender_id in connected_sockets:
                                    await connected_sockets[sender_id].send_text(json.dumps({
                                        "type": "MESSAGES_SEEN",
                                        "readerId": reader_id,
                                        "messageIds": message_ids,
                                        "timestamp": int(time.time() * 1000)
                                    }))

            finally:
                if user_id and connected_sockets.get(user_id) == ws_conn:
                    del connected_sockets[user_id]
                    update_user_presence(user_id, False)
                ws_conn.close()
            return

        # ----------------- REST ENDPOINTS -----------------

        # 0. Real Auth & Session Management (PBKDF2-HMAC-SHA256 + Signed Bearer Tokens)
        req_parts_early = req_str.split(" ")
        early_method = req_parts_early[0].upper() if len(req_parts_early) >= 2 else ""
        early_path = req_parts_early[1].split("?")[0] if len(req_parts_early) >= 2 else ""

        if early_path.startswith("/api/auth/"):
            try:
                if early_method == "POST" and early_path == "/api/auth/register":
                    body = await read_json_body(reader, headers)
                    res = platform_engine.register_user(body)
                    send_json_response(writer, res, status=201)
                    return
                if early_method == "POST" and early_path == "/api/auth/login":
                    body = await read_json_body(reader, headers)
                    res = platform_engine.login_user(body)
                    send_json_response(writer, res)
                    return
                if early_method == "GET" and early_path == "/api/auth/session":
                    res = platform_engine.verify_user_session(headers)
                    send_json_response(writer, res)
                    return
                if early_method == "POST" and early_path == "/api/auth/recover":
                    body = await read_json_body(reader, headers)
                    res = platform_engine.recover_account(body)
                    send_json_response(writer, res)
                    return
                if early_method == "POST" and early_path == "/api/auth/logout":
                    res = platform_engine.logout_token(headers)
                    send_json_response(writer, res)
                    return
            except PlatformEngineError as pe:
                send_json_response(writer, {"status": "error", "code": pe.code, "message": pe.message}, status=pe.status)
                return

        # 1. App Version Check & Owner Release Manifest
        if early_method == "GET" and early_path == "/api/app/version":
            ver_obj = platform_engine.get_app_version()
            send_json_response(writer, ver_obj)
            return

        if early_method == "POST" and early_path == "/api/app/version":
            try:
                owner_id = ads_engine.require_owner_auth(headers, get_registered_users())
                body = await read_json_body(reader, headers)
                updated = platform_engine.publish_app_version(body, owner_id)
                send_json_response(writer, updated)
                return
            except AdsEngineError as ae:
                send_json_response(writer, {"status": "error", "code": ae.code, "message": ae.message}, status=ae.status)
                return

        # 2. Credits Init Endpoint (10,000 Free, 50,00,000 Premium)
        if "POST /api/credits/init" in req_str:
            body = await read_json_body(reader, headers)
            user_id = body.get("userId", "").strip()
            is_premium = bool(body.get("isPremium", False))
            default_amount = 5000000 if is_premium else 10000
            amount = int(body.get("amount", default_amount))

            db = load_json(CREDITS_DB_FILE, {})
            user_data = db.get(user_id)
            if user_data and user_data.get("initialBonusClaimed"):
                resp = {"status": "already_initialized", "balance": user_data.get("balance", amount), "userId": user_id}
            else:
                now_ist = datetime.now(timezone(timedelta(hours=5, minutes=30)))
                cur_month = now_ist.strftime("%Y-%m")
                user_data = {
                    "userId": user_id,
                    "balance": amount,
                    "isPremium": is_premium,
                    "initialBonusClaimed": True,
                    "initialBonusTimestamp": int(time.time() * 1000),
                    "claimedMonths": [],
                    "fulfilledMonths": [cur_month],
                    "lastAllocationMonth": cur_month,
                    "creditsUsed": 0
                }
                db[user_id] = user_data
                save_json(CREDITS_DB_FILE, db)
                resp = {"status": "ok", "balance": amount, "userId": user_id}
            send_json_response(writer, resp)
            return



        # 3. Credits Status
        if "GET /api/credits/status" in req_str:
            user_id = parse_query_param(req_str, "userId")
            db = load_json(CREDITS_DB_FILE, {})
            user_data = db.get(user_id, {})
            refresh_info = calculate_next_credit_refresh(user_data)
            send_json_response(writer, {
                "status": "ok",
                "userId": user_id,
                "balance": user_data.get("balance", 10000),
                "creditsUsed": user_data.get("creditsUsed", 0),
                "initialBonusClaimed": user_data.get("initialBonusClaimed", True),
                "claimedMonths": user_data.get("claimedMonths", []),
                "fulfilledMonths": user_data.get("fulfilledMonths", []),
                "nextRefreshDateFormatted": refresh_info["nextRefreshDateFormatted"],
                "nextRefreshTimestampMs": refresh_info["nextRefreshTimestampMs"],
                "countdown": refresh_info["countdown"]
            })
            return

        # 4. Credits Deduct (Generation cost: Image 25, Video 50, Music 100, Chat 0)
        if "POST /api/credits/deduct" in req_str:
            body = await read_json_body(reader, headers)
            user_id = body.get("userId", "").strip()
            gen_type = body.get("type", "image").lower()
            cost_map = {"image": 25, "video": 50, "music": 100, "chat": 0}
            amount = cost_map.get(gen_type, 25)

            db = load_json(CREDITS_DB_FILE, {})
            user_data = db.get(user_id, {"userId": user_id, "balance": 10000, "creditsUsed": 0})
            current_bal = user_data.get("balance", 10000)
            if current_bal < amount:
                send_json_response(writer, {"status": "insufficient_credits", "balance": current_bal, "required": amount}, status=400)
                return

            new_bal = current_bal - amount
            user_data["balance"] = new_bal
            user_data["creditsUsed"] = user_data.get("creditsUsed", 0) + amount
            db[user_id] = user_data
            save_json(CREDITS_DB_FILE, db)

            send_json_response(writer, {
                "status": "ok",
                "balance": new_bal,
                "deducted": amount,
                "creditsUsed": user_data["creditsUsed"]
            })
            return

        # 5. Credits Claim Early
        if "POST /api/credits/claim-early" in req_str:
            body = await read_json_body(reader, headers)
            user_id = body.get("userId", "").strip()
            is_premium = bool(body.get("isPremium", False))
            claimed_month = body.get("claimedMonth", "").strip()
            default_amount = 5000000 if is_premium else 10000
            amount = int(body.get("amount", default_amount))

            db = load_json(CREDITS_DB_FILE, {})
            user_data = db.get(user_id, {
                "userId": user_id,
                "balance": 10000,
                "claimedMonths": [],
                "fulfilledMonths": []
            })
            claimed_months = list(user_data.get("claimedMonths", []))
            fulfilled_months = list(user_data.get("fulfilledMonths", []))

            if claimed_month in claimed_months or claimed_month in fulfilled_months:
                refresh_info = calculate_next_credit_refresh(user_data)
                resp = {
                    "status": "already_claimed",
                    "message": "Your next scheduled monthly credit allocation is already claimed. Your following monthly allocation will resume normally.",
                    "balance": user_data.get("balance", 10000),
                    "nextRefreshDateFormatted": refresh_info["nextRefreshDateFormatted"],
                    "nextRefreshTimestampMs": refresh_info["nextRefreshTimestampMs"],
                    "countdown": refresh_info["countdown"]
                }
            else:
                new_balance = user_data.get("balance", 10000) + amount
                claimed_months.append(claimed_month)
                fulfilled_months.append(claimed_month)
                user_data["balance"] = new_balance
                user_data["claimedMonths"] = list(set(claimed_months))
                user_data["fulfilledMonths"] = list(set(fulfilled_months))
                db[user_id] = user_data
                save_json(CREDITS_DB_FILE, db)
                refresh_info = calculate_next_credit_refresh(user_data)
                resp = {
                    "status": "ok",
                    "message": "Your next month's credits have been claimed successfully!",
                    "subMessage": f"Your next scheduled monthly credit allocation is already claimed. Your following monthly allocation will arrive on {refresh_info['nextRefreshDateFormatted'].replace('Next Credit Refresh: ', '')} ({refresh_info['countdown']} remaining).",
                    "claimedMonth": claimed_month,
                    "newBalance": new_balance,
                    "nextRefreshDateFormatted": refresh_info["nextRefreshDateFormatted"],
                    "nextRefreshTimestampMs": refresh_info["nextRefreshTimestampMs"],
                    "countdown": refresh_info["countdown"]
                }
            send_json_response(writer, resp)
            return

        # 6. User Search API (Creator Search & @Mentions with privacy & block protection)
        if "GET /api/users/search" in req_str:
            query = parse_query_param(req_str, "q").lstrip("@").lower()
            viewer_id = parse_query_param(req_str, "viewerId") or headers.get("x-user-id", "")
            all_users = get_registered_users()
            viewer_obj = next((u for u in all_users if u.get("id") == viewer_id), None) if viewer_id else None
            viewer_following = set((viewer_obj or {}).get("followingIds", []))
            viewer_fans = set((viewer_obj or {}).get("fanIds", []))
            viewer_friends = set((viewer_obj or {}).get("friendIds", []))
            blocks_db = load_json(BLOCKS_DB_FILE, {})
            privacy_db = load_json(PRIVACY_DB_FILE, {})
            blocked_by_viewer = blocks_db.get(viewer_id, []) if viewer_id else []

            matches = []
            for u in all_users:
                uid = u.get("id")
                if uid in blocked_by_viewer or (viewer_id and viewer_id in blocks_db.get(uid, [])):
                    continue
                if u.get("isRestricted") is True and viewer_id != uid:
                    continue
                u_priv = privacy_db.get(uid, {})
                is_private = bool(u_priv.get("isPrivateAccount", u.get("isPrivateAccount", False)))
                uname = u.get("username", "").lstrip("@").lower()
                dname = u.get("name", "").lower()
                if not query or query in uname or query in dname:
                    safe_u = platform_engine.sanitize_user(dict(u))
                    safe_u["isPrivateAccount"] = is_private
                    if viewer_id:
                        u_fans = set(u.get("fanIds", []))
                        u_following = set(u.get("followingIds", []))
                        u_friends = set(u.get("friendIds", []))
                        is_fan_of_u = (uid in viewer_following) or (viewer_id in u_fans)
                        u_is_fan_of_viewer = (viewer_id in u_following) or (uid in viewer_fans)
                        is_friend = (uid in viewer_friends) or (viewer_id in u_friends) or (is_fan_of_u and u_is_fan_of_viewer)
                        safe_u["isCurrentUserFan"] = is_fan_of_u
                        safe_u["isFanOfCurrentUser"] = u_is_fan_of_viewer
                        safe_u["isFriend"] = is_friend
                    if viewer_id != uid:
                        safe_u.pop("phoneNumber", None)
                        raw_links = safe_u.get("socialLinks", {})
                        filtered_links = {k: v for k, v in raw_links.items() if isinstance(v, dict) and v.get("isPublic") is True}
                        safe_u["socialLinks"] = filtered_links
                    matches.append(safe_u)
            send_json_response(writer, {"status": "ok", "users": matches})
            return

        # 6A. Toggle Fan / Mutual Friend Relationship + Notification
        if early_method == "POST" and early_path == "/api/users/fan":
            try:
                body = await read_json_body(reader, headers)
                uid = platform_engine.extract_verified_user_id(headers, body.get("userId", ""))
                res = platform_engine.toggle_fan(uid, body)
                notif = res.get("notification")
                if notif and notif.get("recipientUserId") in connected_sockets:
                    ws_payload = dict(notif)
                    ws_payload["eventType"] = notif.get("type", "FAN_GAINED")
                    asyncio.create_task(connected_sockets[notif["recipientUserId"]].send_text(json.dumps(ws_payload)))
                send_json_response(writer, res)
            except PlatformEngineError as pe:
                send_json_response(writer, {"status": "error", "code": pe.code, "message": pe.message}, status=pe.status)
            return

        # 6B. User Profile Management & Close Friends API
        if early_method == "POST" and early_path == "/api/users/close-friends":
            try:
                body = await read_json_body(reader, headers)
                uid = platform_engine.extract_verified_user_id(headers, body.get("userId", ""))
                res = platform_engine.update_close_friends(uid, body.get("closeFriendsIds", []))
                send_json_response(writer, res)
            except PlatformEngineError as pe:
                send_json_response(writer, {"status": "error", "code": pe.code, "message": pe.message}, status=pe.status)
            return

        if "POST /api/users/profile" in req_str:
            body = await read_json_body(reader, headers)
            user_id = body.get("userId", "").strip()
            name = body.get("name", "").strip()
            username = body.get("username", "").strip().lstrip("@")
            bio = body.get("bio", "").strip()
            avatar_url = body.get("avatarUrl")
            social_links = body.get("socialLinks", {})

            if not user_id or not name:
                send_json_response(writer, {"status": "error", "message": "Missing user ID or name"}, status=400)
                return

            users = get_registered_users()
            u_obj = next((u for u in users if u["id"] == user_id), None)
            if not u_obj:
                u_obj = {"id": user_id, "isOwner": False, "role": "USER"}
                users.append(u_obj)

            u_obj["name"] = name
            u_obj["username"] = username
            u_obj["bio"] = bio
            if avatar_url is not None:
                u_obj["avatarUrl"] = avatar_url
            if social_links:
                u_obj["socialLinks"] = social_links
            if "favouriteSong" in body:
                u_obj["favouriteSong"] = body.get("favouriteSong")
            if "fansCount" in body:
                u_obj["fansCount"] = int(body.get("fansCount") or 0)
            if "friendsCount" in body:
                u_obj["friendsCount"] = int(body.get("friendsCount") or 0)
            if "totalReach" in body:
                u_obj["totalReach"] = int(body.get("totalReach") or 0)
            if isinstance(body.get("friendIds"), list):
                u_obj["friendIds"] = [str(x).strip() for x in body.get("friendIds") if str(x).strip()]
            if isinstance(body.get("closeFriendsIds"), list):
                u_obj["closeFriendsIds"] = [str(x).strip() for x in body.get("closeFriendsIds") if str(x).strip()]

            save_json(USERS_DB_FILE, users)
            send_json_response(writer, {"status": "ok", "user": platform_engine.sanitize_user(u_obj)})
            return

        if "GET /api/users/profile" in req_str:
            target_user_id = parse_query_param(req_str, "userId")
            viewer_id = parse_query_param(req_str, "viewerId")

            users = get_registered_users()
            u_obj = next((u for u in users if u["id"] == target_user_id), None)
            if not u_obj:
                send_json_response(writer, {"status": "error", "message": "User not found"}, status=404)
                return

            blocks_db = load_json(BLOCKS_DB_FILE, {})
            if viewer_id:
                if viewer_id in blocks_db.get(target_user_id, []) or target_user_id in blocks_db.get(viewer_id, []):
                    send_json_response(writer, {"status": "error", "code": "BLOCKED", "message": "User profile unavailable"}, status=403)
                    return

            safe_user = platform_engine.sanitize_user(dict(u_obj))
            if viewer_id != target_user_id:
                safe_user.pop("phoneNumber", None)
                raw_links = safe_user.get("socialLinks", {})
                filtered_links = {k: v for k, v in raw_links.items() if isinstance(v, dict) and v.get("isPublic") is True}
                safe_user["socialLinks"] = filtered_links

            send_json_response(writer, {"status": "ok", "user": safe_user})
            return

        # 7. Send Direct Message (REST fallback & persistence — supports sharedPostId)
        if "POST /api/messages/send" in req_str:
            body = await read_json_body(reader, headers)
            sender_id = body.get("senderId", "").strip()
            receiver_id = body.get("receiverId", "").strip()
            text = body.get("text", "").strip()
            media_url = body.get("mediaUrl")
            media_type = body.get("mediaType")
            shared_post_id = body.get("sharedPostId")

            if not text and not media_url and not shared_post_id:
                send_json_response(writer, {"status": "error", "message": "Message content cannot be empty"}, status=400)
                return

            if shared_post_id:
                all_posts = load_json(POSTS_DB_FILE, [])
                target_post = next((p for p in all_posts if p.get("id") == shared_post_id), None)
                if target_post and not platform_engine.can_viewer_see_post(sender_id, target_post):
                    send_json_response(writer, {"status": "error", "code": "FORBIDDEN", "message": "Cannot share a restricted post."}, status=403)
                    return

            # Safety Check 1: Blocking enforcement (bidirectional)
            blocks_db = load_json(BLOCKS_DB_FILE, {})
            receiver_blocks = blocks_db.get(receiver_id, [])
            sender_blocks = blocks_db.get(sender_id, [])
            if sender_id in receiver_blocks or receiver_id in sender_blocks:
                send_json_response(writer, {
                    "status": "error",
                    "code": "BLOCKED",
                    "message": "Message could not be delivered due to privacy or block restrictions."
                }, status=403)
                return

            # Safety Check 2: Privacy restrictions (Who can message me)
            privacy_db = load_json(PRIVACY_DB_FILE, {})
            rec_privacy = privacy_db.get(receiver_id, {})
            who_can_msg = rec_privacy.get("whoCanMessageMe", "EVERYONE")
            if who_can_msg == "NOBODY":
                send_json_response(writer, {
                    "status": "error",
                    "code": "PRIVACY_RESTRICTED",
                    "message": "This creator is not accepting direct messages at this time."
                }, status=403)
                return

            # Safety Check 3: Anti-Spam Rate Limiting (>5 messages in 5s) & repeat text
            now_sec = time.time()
            sender_msgs = user_recent_messages.setdefault(sender_id, [])
            sender_msgs[:] = [entry for entry in sender_msgs if now_sec - entry[0] < 5.0]
            if len(sender_msgs) >= 5:
                send_json_response(writer, {
                    "status": "error",
                    "code": "RATE_LIMIT",
                    "message": "You are sending messages too quickly. Please pause a moment."
                }, status=429)
                return
            if text and len(sender_msgs) >= 2 and all(entry[1] == text for entry in sender_msgs[-2:]):
                send_json_response(writer, {
                    "status": "error",
                    "code": "REPEATED_SPAM",
                    "message": "Repeated identical messages detected. Please do not flood chats."
                }, status=429)
                return
            sender_msgs.append((now_sec, text))

            # Safety Check 4: Deceptive Phishing / Malicious Links
            import re
            if text and re.search(r"(?i)\b(https?://|www\.)[a-z0-9.\-]+(free[-_]?crypto|claim[-_]?reward|giftcard[-_]?free|account[-_]?verify|hack[-_]?followers|tinyurl\.com/[a-z0-9]+|bit\.ly/[a-z0-9]+)[a-z0-9/_.~#%&?=-]*", text):
                send_json_response(writer, {
                    "status": "error",
                    "code": "SUSPICIOUS_LINK",
                    "message": "Message contains a link flagged as potentially deceptive or unsafe."
                }, status=400)
                return

            msg_id = body.get("id") or f"msg_{int(time.time() * 1000)}"
            now_ist = datetime.now(timezone(timedelta(hours=5, minutes=30)))
            timestamp_str = now_ist.strftime("%I:%M %p")

            msg_record = {
                "id": msg_id,
                "senderId": sender_id,
                "receiverId": receiver_id,
                "text": text,
                "mediaUrl": media_url,
                "mediaType": media_type,
                "sharedPostId": shared_post_id,
                "timestampText": timestamp_str,
                "timestampMs": int(time.time() * 1000),
                "status": "DELIVERED" if receiver_id in connected_sockets else "SENT"
            }
            save_message(msg_record)

            # If recipient connected via WebSocket, deliver immediately with explicit event type
            if receiver_id in connected_sockets:
                sender_obj = next((u for u in get_registered_users() if u.get("id") == sender_id), None)
                ws_msg = dict(msg_record)
                ws_msg["type"] = "CHAT_MESSAGE"
                ws_msg["senderName"] = body.get("senderName") or (sender_obj or {}).get("name") or sender_id
                asyncio.create_task(connected_sockets[receiver_id].send_text(json.dumps(ws_msg)))

            send_json_response(writer, {"status": "ok", "message": msg_record})
            return

        # 8. Get Conversation Thread Messages
        if "GET /api/messages/thread" in req_str:
            user1 = parse_query_param(req_str, "user1")
            user2 = parse_query_param(req_str, "user2")
            all_msgs = load_json(MESSAGES_DB_FILE, [])
            thread = [
                m for m in all_msgs
                if (m.get("senderId") == user1 and m.get("receiverId") == user2) or
                   (m.get("senderId") == user2 and m.get("receiverId") == user1)
            ]
            thread.sort(key=lambda x: x.get("timestampMs", 0))
            send_json_response(writer, {"status": "ok", "messages": thread})
            return

        # 8B. Get User DM Inbox Threads Across All Partners (for Multi-Device Sync)
        if early_method == "GET" and early_path == "/api/messages/inbox":
            user_id = parse_query_param(req_str, "userId") or headers.get("x-user-id", "")
            if not user_id:
                send_json_response(writer, {"status": "error", "message": "Missing userId"}, status=400)
                return
            all_msgs = load_json(MESSAGES_DB_FILE, [])
            blocks_db = load_json(BLOCKS_DB_FILE, {})
            users_by_id = {u.get("id"): u for u in get_registered_users() if u.get("id")}
            blocked_by_user = set(blocks_db.get(user_id, []))
            grouped = {}
            for m in all_msgs:
                sid = m.get("senderId")
                rid = m.get("receiverId")
                if sid != user_id and rid != user_id:
                    continue
                partner_id = rid if sid == user_id else sid
                if not partner_id or partner_id in blocked_by_user or user_id in blocks_db.get(partner_id, []):
                    continue
                grouped.setdefault(partner_id, []).append(m)

            threads = []
            for partner_id, msgs in grouped.items():
                msgs.sort(key=lambda x: x.get("timestampMs", 0))
                last_m = msgs[-1]
                unread_cnt = sum(1 for m in msgs if m.get("receiverId") == user_id and m.get("status") != "READ")
                partner_raw = users_by_id.get(partner_id)
                partner_safe = platform_engine.sanitize_user(dict(partner_raw)) if partner_raw else None
                if partner_safe:
                    partner_safe.pop("phoneNumber", None)
                threads.append({
                    "partnerId": partner_id,
                    "partner": partner_safe,
                    "lastMessage": last_m.get("text") or ("Shared a post" if last_m.get("sharedPostId") else ("Media" if last_m.get("mediaUrl") else "")),
                    "lastTimestampMs": last_m.get("timestampMs", 0),
                    "lastTimestampText": last_m.get("timestampText", ""),
                    "unreadCount": unread_cnt,
                    "messages": msgs,
                })
            threads.sort(key=lambda t: t.get("lastTimestampMs", 0), reverse=True)
            send_json_response(writer, {"status": "ok", "threads": threads})
            return

        # 9. Mark Messages as Seen / Read (accepts senderId/readerId or user2/user1)
        if "POST /api/messages/read" in req_str:
            body = await read_json_body(reader, headers)
            sender_id = (body.get("senderId") or body.get("user2") or "").strip()
            reader_id = (body.get("readerId") or body.get("user1") or "").strip()
            message_ids = body.get("messageIds", [])
            mark_messages_as_seen(sender_id, reader_id, message_ids)

            if sender_id and sender_id in connected_sockets:
                asyncio.create_task(connected_sockets[sender_id].send_text(json.dumps({
                    "type": "MESSAGES_SEEN",
                    "readerId": reader_id,
                    "messageIds": message_ids,
                    "timestamp": int(time.time() * 1000)
                })))

            send_json_response(writer, {"status": "ok", "message": "Marked as seen"})
            return

        # 10. Presence & Online Heartbeat (Requirement 3F)
        if "POST /api/presence/heartbeat" in req_str:
            body = await read_json_body(reader, headers)
            user_id = body.get("userId", "").strip()
            if user_id:
                update_user_presence(user_id, True)
            send_json_response(writer, {"status": "ok", "isOnline": True})
            return

        # 11. Presence Status Query (Respecting privacy settings)
        if "GET /api/presence/status" in req_str:
            user_id = parse_query_param(req_str, "userId")
            privacy_db = load_json(PRIVACY_DB_FILE, {})
            user_privacy = privacy_db.get(user_id, {})
            if not user_privacy.get("showOnlineStatus", True):
                send_json_response(writer, {
                    "status": "ok",
                    "userId": user_id,
                    "isOnline": False,
                    "lastSeenMs": 0
                })
                return

            presence_db = load_json(PRESENCE_DB_FILE, {})
            entry = presence_db.get(user_id, {})
            last_seen = entry.get("lastSeenMs", 0)
            is_socket_connected = user_id in connected_sockets
            # Online if connected to websocket OR heartbeat received within last 35 seconds
            is_online = is_socket_connected or (time.time() * 1000 - last_seen < 35000)
            send_json_response(writer, {
                "status": "ok",
                "userId": user_id,
                "isOnline": is_online,
                "lastSeenMs": last_seen
            })
            return

        # 12. Typing Status (Requirement 3E — supports both senderId/receiverId and userId/targetId)
        if "POST /api/presence/typing" in req_str:
            body = await read_json_body(reader, headers)
            sender_id = (body.get("senderId") or body.get("userId") or "").strip()
            receiver_id = (body.get("receiverId") or body.get("targetId") or "").strip()
            is_typing = bool(body.get("isTyping", False))
            if sender_id and receiver_id:
                if is_typing:
                    typing_status[(sender_id, receiver_id)] = time.time()
                else:
                    typing_status.pop((sender_id, receiver_id), None)

                # If recipient connected via WebSocket, send real-time notification
                if receiver_id in connected_sockets:
                    asyncio.create_task(connected_sockets[receiver_id].send_text(json.dumps({
                        "type": "USER_TYPING",
                        "senderId": sender_id,
                        "userId": sender_id,
                        "targetId": receiver_id,
                        "isTyping": is_typing
                    })))

            send_json_response(writer, {"status": "ok"})
            return

        if "GET /api/presence/typing" in req_str:
            sender_id = parse_query_param(req_str, "senderId") or parse_query_param(req_str, "userId")
            receiver_id = parse_query_param(req_str, "receiverId") or parse_query_param(req_str, "targetId")
            t_time = typing_status.get((sender_id, receiver_id), 0)
            # Active typing expires after 4 seconds
            is_typing = (time.time() - t_time) < 4.0
            send_json_response(writer, {"status": "ok", "isTyping": is_typing})
            return

        # 13. Genuine Premium Status, 20-Day Launch Trial & 100 Fans / 500 Reach Earned Claim
        if early_method == "GET" and early_path == "/api/users/premium-status":
            user_id = parse_query_param(req_str, "userId")
            send_json_response(writer, platform_engine.get_premium_status(user_id))
            return

        if early_method == "POST" and early_path == "/api/users/premium/claim-trial":
            try:
                body = await read_json_body(reader, headers)
                uid = platform_engine.extract_verified_user_id(headers, body.get("userId", ""))
                res = platform_engine.claim_launch_trial(uid)
                send_json_response(writer, res)
            except PlatformEngineError as pe:
                send_json_response(writer, {"status": "error", "code": pe.code, "message": pe.message}, status=pe.status)
            return

        if early_method == "POST" and early_path == "/api/users/premium/claim-earned":
            try:
                body = await read_json_body(reader, headers)
                uid = platform_engine.extract_verified_user_id(headers, body.get("userId", ""))
                res = platform_engine.claim_earned_premium(uid)
                send_json_response(writer, res)
            except PlatformEngineError as pe:
                send_json_response(writer, {"status": "error", "code": pe.code, "message": pe.message}, status=pe.status)
            return

        # 14. Server-Side Secure AI Agent Chat Proxy (Zero Client-Side Secret Exposure)
        if "POST /api/ai/chat" in req_str:
            body = await read_json_body(reader, headers)
            messages = body.get("messages", [])
            use_grounding = bool(body.get("useGrounding", True))
            system_instruction = body.get("systemInstruction", "")

            contents = []
            for m in messages:
                role = "user" if m.get("role") in ["user", "human"] else "model"
                contents.append({
                    "role": role,
                    "parts": [{"text": m.get("text", "")}]
                })

            payload = {
                "contents": contents,
                "generationConfig": {"temperature": 0.7, "maxOutputTokens": 2048}
            }
            if system_instruction:
                payload["systemInstruction"] = {"parts": [{"text": system_instruction}]}

            res_data = None
            is_grounded = False
            sources = []
            queries = []

            # Try with Google Search Grounding if requested
            if use_grounding:
                g_payload = dict(payload)
                g_payload["tools"] = [{"googleSearch": {}}]
                res_data, _ = call_gemini_api(g_payload, model="gemini-3.5-flash", timeout=12)

            # If search grounding failed or was not requested, use direct knowledge
            if not res_data:
                res_data, err = call_gemini_api(payload, model="gemini-3.5-flash", timeout=15)

            if res_data and "candidates" in res_data and len(res_data["candidates"]) > 0:
                cand = res_data["candidates"][0]
                text = cand.get("content", {}).get("parts", [{}])[0].get("text", "")
                sources, queries, is_grounded = platform_engine.extract_grounding_metadata(cand)

                try:
                    last_user_msg = next((m.get("text", "") for m in reversed(messages) if m.get("role") in ("user", "human")), "")
                    platform_engine.log_ai_activity(
                        user_id=body.get("userId") or headers.get("x-user-id", "anonymous"),
                        username=body.get("username", ""),
                        source="AI_CHAT",
                        prompt_text=last_user_msg,
                        response_text=text,
                        is_grounded=is_grounded,
                    )
                except Exception:
                    pass

                send_json_response(writer, {
                    "status": "ok",
                    "text": text,
                    "isGrounded": is_grounded,
                    "searchQueries": queries,
                    "sources": sources
                })
            else:
                send_json_response(writer, {
                    "status": "error",
                    "message": "AI assistant service busy, please try again."
                }, status=503)
            return

        # 14B. Server-Side Google Search Grounded Discover Summary
        if "POST /api/ai/discover" in req_str:
            body = await read_json_body(reader, headers)
            try:
                uid = body.get("userId") or headers.get("x-user-id", "")
                res = platform_engine.discover_web_summary(
                    query=body.get("query", ""),
                    caller_id=uid,
                    username=body.get("username", ""),
                )
                send_json_response(writer, res)
            except PlatformEngineError as pe:
                send_json_response(writer, {"status": "error", "code": pe.code, "message": pe.message}, status=pe.status)
            return

        # 14C. Server-Side Google Search Creator Assist (Hashtags, Fact-Check Caption, Reel Script, Studio Boost)
        if "POST /api/ai/creator-assist" in req_str:
            body = await read_json_body(reader, headers)
            try:
                uid = body.get("userId") or headers.get("x-user-id", "")
                res = platform_engine.creator_search_assist(
                    mode=body.get("mode", "HASHTAGS"),
                    topic=body.get("topic", ""),
                    draft_caption=body.get("draftCaption", ""),
                    post_type=body.get("postType", "POST"),
                    caller_id=uid,
                    username=body.get("username", ""),
                )
                send_json_response(writer, res)
            except PlatformEngineError as pe:
                send_json_response(writer, {"status": "error", "code": pe.code, "message": pe.message}, status=pe.status)
            return

        # 15. Server-Side AI Lyric Generation
        if "POST /api/ai/music/lyrics" in req_str:
            body = await read_json_body(reader, headers)
            prompt = body.get("prompt", "Inspiration and creativity")
            genre = body.get("genre", "Indian Bollywood")
            use_grounding = bool(body.get("useGrounding", False))
            system_prompt = f"You are a music producer and songwriter for AKASH SOCIAL. Write creative, rhyming, original lyrics for a {genre} song about '{prompt}'. Include [Verse 1], [Chorus], and [Outro]. Support English, Hindi, and Hinglish. Keep it clean and under 150 words."
            payload = {
                "contents": [{"role": "user", "parts": [{"text": f"Write lyrics for: {prompt}"}]}],
                "systemInstruction": {"parts": [{"text": system_prompt}]}
            }
            if use_grounding:
                payload["tools"] = [{"googleSearch": {}}]
            res_data, _ = call_gemini_api(payload, model="gemini-3.5-flash", timeout=12)
            if not res_data and use_grounding:
                payload.pop("tools", None)
                res_data, _ = call_gemini_api(payload, model="gemini-3.5-flash", timeout=12)
            if res_data and "candidates" in res_data:
                cand = res_data["candidates"][0]
                lyrics = cand.get("content", {}).get("parts", [{}])[0].get("text", "")
                sources, queries, is_grounded = platform_engine.extract_grounding_metadata(cand)
                try:
                    platform_engine.log_ai_activity(
                        user_id=body.get("userId") or headers.get("x-user-id", "anonymous"),
                        username=body.get("username", ""),
                        source="AI_LYRICS",
                        prompt_text=f"[{genre}] {prompt}",
                        response_text=lyrics,
                        is_grounded=is_grounded,
                    )
                except Exception:
                    pass
                send_json_response(writer, {
                    "status": "ok",
                    "lyrics": lyrics.strip(),
                    "isGrounded": is_grounded,
                    "searchQueries": queries,
                    "sources": sources,
                })
            else:
                send_json_response(writer, {"status": "error", "message": "Lyrics generation failed"}, status=500)
            return

        # 16. Server-Side Image Generation
        if "POST /api/ai/image/generate" in req_str:
            body = await read_json_body(reader, headers)
            prompt = body.get("prompt", "")
            key = get_gemini_api_key()
            img_b64 = None
            if key:
                for img_model in ["gemini-3.1-flash-image", "gemini-2.5-flash-image"]:
                    url = f"https://generativelanguage.googleapis.com/v1beta/models/{img_model}:generateContent?key={key}"
                    try:
                        req = urllib.request.Request(
                            url,
                            data=json.dumps({"contents": [{"parts": [{"text": prompt}]}]}).encode("utf-8"),
                            headers={"Content-Type": "application/json"}
                        )
                        with urllib.request.urlopen(req, timeout=12) as r:
                            data = json.loads(r.read().decode())
                            parts = data.get("candidates", [{}])[0].get("content", {}).get("parts", [])
                            for p in parts:
                                if "inlineData" in p:
                                    img_b64 = p["inlineData"].get("data")
                                    break
                            if img_b64:
                                break
                    except Exception:
                        pass
            try:
                platform_engine.log_ai_activity(
                    user_id=body.get("userId") or headers.get("x-user-id", "anonymous"),
                    username=body.get("username", ""),
                    source="AI_IMAGE",
                    prompt_text=prompt,
                    response_text="Generated image asset" if img_b64 else "Procedural image fallback",
                )
            except Exception:
                pass
            if img_b64:
                send_json_response(writer, {"status": "ok", "imageBase64": img_b64})
            else:
                send_json_response(writer, {
                    "status": "fallback",
                    "message": "Using high-resolution procedural visual synthesis"
                })
            return

        # 17. Server-Side Video Generation
        if "POST /api/ai/video/generate" in req_str:
            body = await read_json_body(reader, headers)
            prompt = body.get("prompt", "")
            duration = int(body.get("duration", 5))
            try:
                platform_engine.log_ai_activity(
                    user_id=body.get("userId") or headers.get("x-user-id", "anonymous"),
                    username=body.get("username", ""),
                    source="AI_VIDEO",
                    prompt_text=prompt,
                    response_text=f"AI Motion Studio request ({duration}s)",
                )
            except Exception:
                pass
            send_json_response(writer, {
                "status": "fallback",
                "message": "Rendered via AKASH AI Motion Studio"
            })
            return

        # 18. Report Submission API (Section 1: Reports)
        if "POST /api/safety/report" in req_str:
            body = await read_json_body(reader, headers)
            target_type = body.get("targetType", "POST").upper()
            target_id = body.get("targetId", "").strip()
            target_title = body.get("targetTitle", "Content").strip()
            reason = body.get("reason", "Spam or Misleading").strip()
            details = body.get("details", "").strip()
            reporter_id = body.get("reporterId", "anonymous").strip()
            reporter_username = body.get("reporterUsername", "@community_member").strip()
            target_author_id = body.get("targetAuthorId", "").strip()

            if not target_id:
                send_json_response(writer, {"status": "error", "message": "Invalid report target"}, status=400)
                return

            # Rate limit check: max 5 reports per minute per reporter
            now_sec = time.time()
            rep_list = user_recent_reports.setdefault(reporter_id, [])
            rep_list[:] = [t for t in rep_list if now_sec - t < 60.0]
            if len(rep_list) >= 5:
                send_json_response(writer, {
                    "status": "error",
                    "code": "RATE_LIMIT",
                    "message": "Too many reports submitted. Please wait before submitting another report."
                }, status=429)
                return

            reports = load_json(REPORTS_DB_FILE, [])

            # Duplicate check: check if same reporter reported same targetId within last 24h
            recent_dup = next((
                r for r in reports
                if r.get("targetId") == target_id and r.get("reporterId") == reporter_id and (now_sec * 1000 - r.get("timestampMs", 0) < 86400000)
            ), None)
            if recent_dup:
                send_json_response(writer, {
                    "status": "duplicate",
                    "message": "You have already submitted a report for this recently. Our moderation team is actively reviewing it.",
                    "reportId": recent_dup.get("id")
                })
                return

            rep_list.append(now_sec)
            now_ist = datetime.now(timezone(timedelta(hours=5, minutes=30)))
            rep_id = f"rep_{int(now_sec * 1000)}"
            new_report = {
                "id": rep_id,
                "targetType": target_type,
                "targetId": target_id,
                "targetTitle": target_title,
                "reason": reason,
                "details": details,
                "reporterId": reporter_id,
                "reporterUsername": reporter_username,
                "targetAuthorId": target_author_id,
                "timestampText": now_ist.strftime("%d %b %Y, %I:%M %p IST"),
                "timestampMs": int(now_sec * 1000),
                "statusText": "Pending Review",
                "actionTaken": None
            }
            reports.insert(0, new_report)
            save_json(REPORTS_DB_FILE, reports)

            send_json_response(writer, {
                "status": "ok",
                "message": "Report submitted successfully. Thank you for helping keep AKASH SOCIAL safe and welcoming.",
                "report": new_report
            })
            return

        # 19. Admin Moderation Reports Queue (Strict Owner RBAC — zero hardcoded passcodes)
        if early_method == "GET" and early_path == "/api/safety/reports":
            try:
                ads_engine.require_owner_auth(headers, get_registered_users())
            except AdsEngineError as ae:
                send_json_response(writer, {"status": "error", "code": ae.code, "message": ae.message}, status=ae.status)
                return
            reports = load_json(REPORTS_DB_FILE, [])
            send_json_response(writer, {"status": "ok", "reports": reports})
            return

        # 20. Admin Moderation Action (Strict Owner RBAC — zero hardcoded passcodes)
        if early_method == "POST" and early_path == "/api/safety/moderate":
            try:
                ads_engine.require_owner_auth(headers, get_registered_users())
            except AdsEngineError as ae:
                send_json_response(writer, {"status": "error", "code": ae.code, "message": ae.message}, status=ae.status)
                return
            body = await read_json_body(reader, headers)
            report_id = body.get("reportId", "").strip()
            action = body.get("action", "DISMISS").strip() # DISMISS, CONTENT_REMOVED, USER_WARNED, USER_SUSPENDED
            notes = body.get("notes", "").strip()

            reports = load_json(REPORTS_DB_FILE, [])
            target_rep = next((r for r in reports if r.get("id") == report_id), None)
            if target_rep:
                target_rep["statusText"] = f"Resolved: {action}"
                target_rep["actionTaken"] = action
                target_rep["moderatorNotes"] = notes
                target_rep["resolvedAtMs"] = int(time.time() * 1000)
                save_json(REPORTS_DB_FILE, reports)

                logs = load_json(MODERATION_LOGS_FILE, [])
                logs.insert(0, {
                    "id": f"mod_{int(time.time() * 1000)}",
                    "reportId": report_id,
                    "action": action,
                    "targetType": target_rep.get("targetType"),
                    "targetId": target_rep.get("targetId"),
                    "notes": notes,
                    "timestampMs": int(time.time() * 1000)
                })
                save_json(MODERATION_LOGS_FILE, logs)
                send_json_response(writer, {"status": "ok", "report": target_rep})
            else:
                send_json_response(writer, {"status": "error", "message": "Report not found"}, status=404)
            return

        # 21. Block / Unblock Account API (Section 2: Block & Restrict)
        if "POST /api/safety/block" in req_str:
            body = await read_json_body(reader, headers)
            user_id = body.get("userId", "").strip()
            target_id = body.get("targetId", "").strip()
            action = body.get("action", "BLOCK").upper() # BLOCK or UNBLOCK

            if not user_id or not target_id or user_id == target_id:
                send_json_response(writer, {"status": "error", "message": "Invalid user IDs"}, status=400)
                return

            blocks_db = load_json(BLOCKS_DB_FILE, {})
            user_blocks = blocks_db.setdefault(user_id, [])
            if action == "BLOCK":
                if target_id not in user_blocks:
                    user_blocks.append(target_id)
            else:
                if target_id in user_blocks:
                    user_blocks.remove(target_id)
            save_json(BLOCKS_DB_FILE, blocks_db)
            send_json_response(writer, {
                "status": "ok",
                "userId": user_id,
                "targetId": target_id,
                "isBlocked": target_id in user_blocks,
                "blockedUserIds": user_blocks
            })
            return

        if "GET /api/safety/blocks" in req_str:
            user_id = parse_query_param(req_str, "userId")
            blocks_db = load_json(BLOCKS_DB_FILE, {})
            user_blocks = blocks_db.get(user_id, [])
            send_json_response(writer, {"status": "ok", "userId": user_id, "blockedUserIds": user_blocks})
            return

        # 22. User Privacy Settings API (Section 3: Privacy Controls)
        if "POST /api/safety/privacy" in req_str:
            body = await read_json_body(reader, headers)
            user_id = body.get("userId", "").strip()
            settings = body.get("privacySettings", {})
            if not user_id:
                send_json_response(writer, {"status": "error", "message": "Missing userId"}, status=400)
                return
            privacy_db = load_json(PRIVACY_DB_FILE, {})
            current_settings = privacy_db.get(user_id, {
                "isPrivateAccount": False,
                "whoCanMessageMe": "EVERYONE",
                "whoCanComment": "EVERYONE",
                "showOnlineStatus": True,
                "sendReadReceipts": True,
                "filterSensitiveContent": True
            })
            current_settings.update(settings)
            privacy_db[user_id] = current_settings
            save_json(PRIVACY_DB_FILE, privacy_db)
            send_json_response(writer, {"status": "ok", "userId": user_id, "privacySettings": current_settings})
            return

        if "GET /api/safety/privacy" in req_str:
            user_id = parse_query_param(req_str, "userId")
            privacy_db = load_json(PRIVACY_DB_FILE, {})
            settings = privacy_db.get(user_id, {
                "isPrivateAccount": False,
                "whoCanMessageMe": "EVERYONE",
                "whoCanComment": "EVERYONE",
                "showOnlineStatus": True,
                "sendReadReceipts": True,
                "filterSensitiveContent": True
            })
            send_json_response(writer, {"status": "ok", "userId": user_id, "privacySettings": settings})
            return

        # 16. Notes API (Requirement 1: Short Notes Sharing System)
        if "POST /api/notes/delete" in req_str or ("DELETE /api/notes" in req_str):
            body = await read_json_body(reader, headers)
            note_id = body.get("noteId") or parse_query_param(req_str, "id")
            user_id = body.get("userId") or parse_query_param(req_str, "userId")
            notes = load_json(NOTES_DB_FILE, [])
            notes = [n for n in notes if not (n.get("id") == note_id and n.get("authorId") == user_id)]
            save_json(NOTES_DB_FILE, notes)
            send_json_response(writer, {"status": "ok", "deletedNoteId": note_id})
            return

        if "POST /api/notes" in req_str:
            body = await read_json_body(reader, headers)
            author_id = body.get("authorId") or body.get("userId", "").strip()
            text = body.get("text", "").strip()
            audience = body.get("audience", "FANS_FRIENDS")
            music_track = body.get("musicTrack")

            if not author_id or not text:
                send_json_response(writer, {"status": "error", "message": "Missing authorId or note text"}, status=400)
                return

            notes = load_json(NOTES_DB_FILE, [])
            note_id = body.get("id") or f"note_{int(time.time() * 1000)}"
            note_obj = {
                "id": note_id,
                "authorId": author_id,
                "authorName": body.get("authorName", "Creator"),
                "authorUsername": body.get("authorUsername", author_id).lstrip("@"),
                "authorAvatarRes": body.get("authorAvatarRes"),
                "authorAvatarUri": body.get("authorAvatarUri"),
                "authorHasVipStar": bool(body.get("authorHasVipStar", False)),
                "text": text[:150],
                "musicTrack": music_track,
                "audience": audience,
                "timestampMs": int(time.time() * 1000),
                "timestampText": "Just now"
            }
            # Replace user's previous active note or append
            notes = [n for n in notes if n.get("authorId") != author_id]
            notes.insert(0, note_obj)
            save_json(NOTES_DB_FILE, notes)
            send_json_response(writer, {"status": "ok", "note": note_obj})
            return

        if "GET /api/notes" in req_str:
            viewer_id = parse_query_param(req_str, "viewerId")
            notes = load_json(NOTES_DB_FILE, [])
            blocks_db = load_json(BLOCKS_DB_FILE, {})

            filtered_notes = []
            for n in notes:
                author_id = n.get("authorId")
                if viewer_id and (viewer_id in blocks_db.get(author_id, []) or author_id in blocks_db.get(viewer_id, [])):
                    continue
                aud = n.get("audience", "FANS_FRIENDS")
                if aud == "PRIVATE":
                    if viewer_id == author_id:
                        filtered_notes.append(n)
                elif aud == "FANS_FRIENDS":
                    filtered_notes.append(n)
                else: # PUBLIC
                    filtered_notes.append(n)

            send_json_response(writer, {"status": "ok", "notes": filtered_notes})
            return

        # 17. Stories API (Requirement 3, 4, 7: Story System, Story Music, Audience & Views)
        if "POST /api/stories/delete" in req_str:
            body = await read_json_body(reader, headers)
            story_id = body.get("storyId")
            user_id = body.get("userId")
            stories = load_json(STORIES_DB_FILE, [])
            stories = [s for s in stories if not (s.get("id") == story_id and s.get("authorId") == user_id)]
            save_json(STORIES_DB_FILE, stories)
            send_json_response(writer, {"status": "ok", "deletedStoryId": story_id})
            return

        if "POST /api/stories/view" in req_str:
            body = await read_json_body(reader, headers)
            story_id = body.get("storyId")
            viewer_id = body.get("viewerId")
            viewer_name = body.get("viewerName", "Friend")
            viewer_username = body.get("viewerUsername", viewer_id or "").lstrip("@")
            viewer_avatar_res = body.get("viewerAvatarRes")

            stories = load_json(STORIES_DB_FILE, [])
            target_story = next((s for s in stories if s.get("id") == story_id), None)
            if target_story and viewer_id:
                viewers = target_story.setdefault("storyViewers", [])
                if not any(v.get("viewerId") == viewer_id for v in viewers):
                    viewers.append({
                        "viewerId": viewer_id,
                        "viewerName": viewer_name,
                        "viewerUsername": viewer_username,
                        "viewerAvatarRes": viewer_avatar_res,
                        "viewedAtMs": int(time.time() * 1000)
                    })
                    target_story["viewsCount"] = target_story.get("viewsCount", 0) + 1
                    save_json(STORIES_DB_FILE, stories)
            views_count = target_story.get("viewsCount", 0) if target_story else 0
            send_json_response(writer, {"status": "ok", "viewsCount": views_count})
            return

        if "POST /api/stories" in req_str:
            body = await read_json_body(reader, headers)
            story_id = body.get("id") or f"story_{int(time.time() * 1000)}"
            now_ms = int(time.time() * 1000)
            expires_at_ms = body.get("storyExpiresAtMs") or (now_ms + 24 * 3600 * 1000)
            raw_story_tags = body.get("mediaTags")
            normalized_story_tags = platform_engine._normalize_media_tags(
                author_id=body.get("authorId", ""),
                raw_tags=raw_story_tags if isinstance(raw_story_tags, list) else [],
            )
            reshare_attr = platform_engine._normalize_reshare_attribution(body.get("reshareAttribution"))
            story_obj = {
                "id": story_id,
                "authorId": body.get("authorId", ""),
                "authorName": body.get("authorName", ""),
                "authorUsername": body.get("authorUsername", "").lstrip("@"),
                "authorAvatarRes": body.get("authorAvatarRes"),
                "authorAvatarUri": body.get("authorAvatarUri"),
                "authorHasVipStar": bool(body.get("authorHasVipStar", False)),
                "type": "STORY",
                "caption": body.get("caption", ""),
                "mediaUri": body.get("mediaUri"),
                "mediaUris": body.get("mediaUris", []),
                "mediaRes": body.get("mediaRes"),
                "audioTrack": body.get("audioTrack"),
                "videoDurationSeconds": int(body.get("videoDurationSeconds", 0)),
                "reachCount": int(body.get("reachCount", 1)),
                "viewsCount": int(body.get("viewsCount", 0)),
                "likesCount": int(body.get("likesCount", 0)),
                "commentsCount": 0,
                "sharesCount": 0,
                "savesCount": 0,
                "collaborators": body.get("collaborators", []),
                "pendingCollaborationInvites": body.get("pendingCollaborationInvites", []),
                "mediaTags": normalized_story_tags,
                "resharedFromPostId": body.get("resharedFromPostId"),
                "reshareAttribution": reshare_attr,
                "timestampMs": now_ms,
                "timestampText": "Just now",
                "storyAudience": body.get("storyAudience", "FANS_FRIENDS"),
                "storyTextOverlays": body.get("storyTextOverlays", []),
                "storyMusicVolume": float(body.get("storyMusicVolume", 1.0)),
                "storyOriginalAudioVolume": float(body.get("storyOriginalAudioVolume", 1.0)),
                "isStoryOriginalMuted": bool(body.get("isStoryOriginalMuted", False)),
                "storyViewers": [],
                "storyExpiresAtMs": expires_at_ms
            }
            stories = load_json(STORIES_DB_FILE, [])
            stories = [s for s in stories if s.get("id") != story_id]
            stories.insert(0, story_obj)
            save_json(STORIES_DB_FILE, stories)
            notifs = platform_engine._push_tag_notifications(story_obj, story_obj.get("authorId", ""), normalized_story_tags)
            for notif in notifs:
                rec_id = notif.get("recipientUserId")
                if rec_id in connected_sockets:
                    ws_payload = dict(notif)
                    ws_payload["eventType"] = notif.get("type", "TAG_STORY")
                    asyncio.create_task(connected_sockets[rec_id].send_text(json.dumps(ws_payload)))
            send_json_response(writer, {"status": "ok", "story": story_obj, "notifications": notifs})
            return

        if "GET /api/stories" in req_str:
            viewer_id = parse_query_param(req_str, "viewerId") or headers.get("x-user-id", "")
            stories = load_json(STORIES_DB_FILE, [])
            blocks_db = load_json(BLOCKS_DB_FILE, {})
            privacy_db = load_json(PRIVACY_DB_FILE, {})
            users = get_registered_users()
            now_ms = int(time.time() * 1000)

            valid_stories = []
            for s in stories:
                exp = s.get("storyExpiresAtMs", 0)
                if exp > 0 and now_ms > exp:
                    continue
                author_id = s.get("authorId")
                collab_ids = [c.get("userId", "") for c in (s.get("collaborators") or []) if isinstance(c, dict)]
                creator_ids = [cid for cid in ([author_id] + collab_ids) if cid]
                if viewer_id and any(viewer_id in blocks_db.get(cid, []) or cid in blocks_db.get(viewer_id, []) for cid in creator_ids):
                    continue
                if viewer_id and any(viewer_id in privacy_db.get(cid, {}).get("restrictedUserIds", []) for cid in creator_ids):
                    continue
                aud = s.get("storyAudience", "FANS_FRIENDS")
                if aud == "PRIVATE":
                    if viewer_id in creator_ids:
                        valid_stories.append(s)
                else:
                    priv_mapped = "CLOSE_FRIENDS" if aud == "CLOSE_FRIENDS" else "PUBLIC"
                    pseudo_post = dict(s)
                    pseudo_post["privacy"] = priv_mapped
                    if platform_engine.can_viewer_see_post(viewer_id, pseudo_post, users_list=users, blocks_db=blocks_db, privacy_db=privacy_db):
                        valid_stories.append(s)

            send_json_response(writer, {"status": "ok", "stories": valid_stories})
            return

        # 18. Device Video & Media Upload API (Original quality binary upload with format & size validation)
        if "POST /api/media/upload" in req_str:
            content_len = int(headers.get("content-length", 0))
            if content_len <= 0:
                send_json_response(writer, {"status": "error", "message": "Empty media payload"}, status=400)
                return

            media_kind = headers.get("x-media-kind", "").strip().lower()
            is_ad_asset = media_kind in ("ad_video", "ad_thumbnail", "ad_logo")
            if is_ad_asset:
                try:
                    ads_engine.require_owner_auth(headers, get_registered_users())
                except AdsEngineError as ae:
                    send_json_response(writer, {"status": "error", "code": ae.code, "message": ae.message}, status=ae.status)
                    return
                if media_kind in ("ad_thumbnail", "ad_logo") and content_len > MAX_AD_IMAGE_UPLOAD_BYTES:
                    send_json_response(writer, {"status": "error", "message": "Image exceeds maximum 10 MB limit"}, status=400)
                    return

            if content_len > MAX_VIDEO_UPLOAD_BYTES:
                send_json_response(writer, {"status": "error", "message": "File exceeds maximum 100 MB upload limit"}, status=400)
                return

            raw_bytes = await reader.readexactly(content_len)
            orig_name = headers.get("x-file-name", "video_upload.mp4")
            user_id = headers.get("x-user-id", "unknown")
            content_type = headers.get("content-type", "video/mp4").lower()

            video_exts = {".mp4", ".mov", ".webm", ".3gp", ".mkv"}
            image_exts = {".jpg", ".jpeg", ".png", ".webp"}
            allowed_exts = video_exts | image_exts
            _, ext = os.path.splitext(orig_name.lower())
            if not ext or ext not in allowed_exts:
                if "quicktime" in content_type:
                    ext = ".mov"
                elif "webm" in content_type:
                    ext = ".webm"
                elif "3gpp" in content_type:
                    ext = ".3gp"
                elif "matroska" in content_type:
                    ext = ".mkv"
                elif "webp" in content_type:
                    ext = ".webp"
                elif "png" in content_type:
                    ext = ".png"
                elif "jpeg" in content_type or "jpg" in content_type:
                    ext = ".jpg"
                elif "video/" in content_type:
                    ext = ".mp4"
                else:
                    send_json_response(writer, {"status": "error", "message": f"Unsupported media format: {content_type}"}, status=400)
                    return

            if media_kind == "ad_video" and ext not in video_exts:
                send_json_response(writer, {"status": "error", "message": "Sponsored ad video must be MP4, MOV, WebM, 3GP, or MKV."}, status=400)
                return
            if media_kind in ("ad_thumbnail", "ad_logo") and ext not in image_exts:
                send_json_response(writer, {"status": "error", "message": "Sponsor logo or thumbnail must be JPG, PNG, or WebP."}, status=400)
                return

            safe_user = "".join(c for c in user_id if c.isalnum() or c in ("_", "-"))[:24] or "user"
            prefix = f"{media_kind}_" if is_ad_asset else "media_"
            unique_name = f"{prefix}{safe_user}_{int(time.time() * 1000)}_{hashlib.md5(raw_bytes[:2048]).hexdigest()[:8]}{ext}"
            dest_path = os.path.join(MEDIA_UPLOAD_DIR, unique_name)
            with open(dest_path, "wb") as f:
                f.write(raw_bytes)

            media_url = f"/api/media/stream/{unique_name}"
            send_json_response(writer, {
                "status": "ok",
                "fileName": unique_name,
                "mediaUrl": media_url,
                "sizeBytes": len(raw_bytes),
                "mimeType": content_type,
                "mediaKind": media_kind or "standard"
            })
            return

        # 19. Media Streaming Endpoint (HTTP Range support for ExoPlayer across devices)
        if req_str.startswith("GET /api/media/stream/"):
            url_part = req_str.split(" ")[1].split("?")[0]
            rel_name = os.path.basename(url_part.replace("/api/media/stream/", ""))
            target_path = os.path.realpath(os.path.join(MEDIA_UPLOAD_DIR, rel_name))
            real_upload_root = os.path.realpath(MEDIA_UPLOAD_DIR)
            if (
                not rel_name
                or not target_path.startswith(real_upload_root + os.sep)
                or not os.path.exists(target_path)
                or not os.path.isfile(target_path)
            ):
                send_json_response(writer, {"status": "error", "message": "Media file not found"}, status=404)
                return

            file_size = os.path.getsize(target_path)
            ext = os.path.splitext(rel_name.lower())[1]
            mime_map = {
                ".mp4": "video/mp4",
                ".mov": "video/quicktime",
                ".webm": "video/webm",
                ".3gp": "video/3gpp",
                ".mkv": "video/x-matroska",
                ".jpg": "image/jpeg",
                ".jpeg": "image/jpeg",
                ".png": "image/png",
                ".webp": "image/webp"
            }
            mime_type = mime_map.get(ext, "application/octet-stream")
            range_hdr = headers.get("range", "")
            start_byte = 0
            end_byte = file_size - 1
            is_partial = False

            if range_hdr.startswith("bytes="):
                try:
                    spec = range_hdr.replace("bytes=", "").split(",")[0].strip()
                    parts = spec.split("-")
                    if parts[0]:
                        start_byte = int(parts[0])
                    if len(parts) > 1 and parts[1]:
                        end_byte = min(int(parts[1]), file_size - 1)
                    if start_byte <= end_byte and start_byte < file_size:
                        is_partial = True
                except Exception:
                    start_byte = 0
                    end_byte = file_size - 1

            chunk_len = (end_byte - start_byte) + 1
            status_line = "HTTP/1.1 206 Partial Content" if is_partial else "HTTP/1.1 200 OK"
            resp_headers = (
                f"{status_line}\r\n"
                f"Content-Type: {mime_type}\r\n"
                f"Accept-Ranges: bytes\r\n"
                f"Content-Length: {chunk_len}\r\n"
                f"Access-Control-Allow-Origin: *\r\n"
            )
            if is_partial:
                resp_headers += f"Content-Range: bytes {start_byte}-{end_byte}/{file_size}\r\n"
            resp_headers += "Connection: close\r\n\r\n"

            writer.write(resp_headers.encode("utf-8"))
            with open(target_path, "rb") as f:
                f.seek(start_byte)
                remaining = chunk_len
                while remaining > 0:
                    data = f.read(min(65536, remaining))
                    if not data:
                        break
                    writer.write(data)
                    remaining -= len(data)
            await writer.drain()
            writer.close()
            return

        # 20. Posts, Reels, Tags & Canonical Shared Engagement API
        if early_method == "POST" and early_path == "/api/posts":
            body = await read_json_body(reader, headers)
            res = platform_engine.create_or_update_post(body)
            for notif in res.get("notifications", []):
                rec_id = notif.get("recipientUserId")
                if rec_id in connected_sockets:
                    ws_payload = dict(notif)
                    ws_payload["eventType"] = notif.get("type", "TAG_POST")
                    asyncio.create_task(connected_sockets[rec_id].send_text(json.dumps(ws_payload)))
            send_json_response(writer, res)
            return

        if early_method == "POST" and early_path == "/api/posts/edit":
            try:
                body = await read_json_body(reader, headers)
                caller_id = platform_engine.extract_verified_user_id(headers, body.get("userId") or body.get("authorId", ""))
                res = platform_engine.edit_post(caller_id, body)
                for notif in res.get("notifications", []):
                    rec_id = notif.get("recipientUserId")
                    if rec_id in connected_sockets:
                        ws_payload = dict(notif)
                        ws_payload["eventType"] = notif.get("type", "TAG_POST")
                        asyncio.create_task(connected_sockets[rec_id].send_text(json.dumps(ws_payload)))
                send_json_response(writer, res)
            except PlatformEngineError as pe:
                send_json_response(writer, {"status": "error", "code": pe.code, "message": pe.message}, status=pe.status)
            return

        if early_method == "POST" and early_path == "/api/posts/tags/update":
            try:
                body = await read_json_body(reader, headers)
                caller_id = platform_engine.extract_verified_user_id(headers, body.get("userId") or body.get("authorId", ""))
                res = platform_engine.update_post_tags(caller_id, body)
                for notif in res.get("notifications", []):
                    rec_id = notif.get("recipientUserId")
                    if rec_id in connected_sockets:
                        ws_payload = dict(notif)
                        ws_payload["eventType"] = notif.get("type", "TAG_POST")
                        asyncio.create_task(connected_sockets[rec_id].send_text(json.dumps(ws_payload)))
                send_json_response(writer, res)
            except PlatformEngineError as pe:
                send_json_response(writer, {"status": "error", "code": pe.code, "message": pe.message}, status=pe.status)
            return

        if early_method == "POST" and early_path == "/api/posts/tags/remove":
            try:
                body = await read_json_body(reader, headers)
                caller_id = platform_engine.extract_verified_user_id(headers, body.get("userId", ""))
                res = platform_engine.remove_self_tag(caller_id, body)
                send_json_response(writer, res)
            except PlatformEngineError as pe:
                send_json_response(writer, {"status": "error", "code": pe.code, "message": pe.message}, status=pe.status)
            return

        if early_method == "GET" and early_path == "/api/users/tagged-posts":
            target_uid = parse_query_param(req_str, "targetUserId") or parse_query_param(req_str, "userId")
            viewer_id = parse_query_param(req_str, "viewerId") or headers.get("x-user-id", "")
            send_json_response(writer, platform_engine.list_tagged_posts_for_viewer(target_uid, viewer_id))
            return

        if early_method == "POST" and early_path == "/api/posts/reshare":
            try:
                body = await read_json_body(reader, headers)
                caller_id = platform_engine.extract_verified_user_id(headers, body.get("userId", ""))
                res = platform_engine.reshare_content(caller_id, body)
                notif = res.get("notification")
                if notif and notif.get("recipientUserId") in connected_sockets:
                    ws_payload = dict(notif)
                    ws_payload["eventType"] = notif.get("type", "TAG_RESHARE")
                    asyncio.create_task(connected_sockets[notif["recipientUserId"]].send_text(json.dumps(ws_payload)))
                send_json_response(writer, res)
            except PlatformEngineError as pe:
                send_json_response(writer, {"status": "error", "code": pe.code, "message": pe.message}, status=pe.status)
            return

        if early_method == "POST" and early_path == "/api/posts/delete":
            try:
                body = await read_json_body(reader, headers)
                caller_id = platform_engine.extract_verified_user_id(headers, body.get("userId", ""))
                res = platform_engine.delete_post(caller_id, str(body.get("postId") or body.get("id") or "").strip())
                send_json_response(writer, res)
            except PlatformEngineError as pe:
                send_json_response(writer, {"status": "error", "code": pe.code, "message": pe.message}, status=pe.status)
            return

        if early_method == "POST" and early_path == "/api/posts/engage":
            try:
                body = await read_json_body(reader, headers)
                caller_id = platform_engine.extract_verified_user_id(headers, body.get("userId", ""))
                res = platform_engine.engage_post(caller_id, body)
                for notif in res.get("notifications", []):
                    rec_id = notif.get("recipientUserId")
                    if rec_id in connected_sockets:
                        ws_payload = dict(notif)
                        ws_payload["eventType"] = "POST_ENGAGEMENT"
                        asyncio.create_task(connected_sockets[rec_id].send_text(json.dumps(ws_payload)))
                send_json_response(writer, res)
            except PlatformEngineError as pe:
                send_json_response(writer, {"status": "error", "code": pe.code, "message": pe.message}, status=pe.status)
            return

        if early_method == "GET" and early_path == "/api/posts":
            viewer_id = parse_query_param(req_str, "viewerId") or headers.get("x-user-id", "")
            send_json_response(writer, platform_engine.list_posts_for_viewer(viewer_id))
            return

        if early_method == "GET" and early_path.startswith("/api/posts/"):
            post_id = early_path.replace("/api/posts/", "", 1).strip("/")
            viewer_id = parse_query_param(req_str, "viewerId") or headers.get("x-user-id", "")
            try:
                send_json_response(writer, platform_engine.get_post_for_viewer(post_id, viewer_id))
            except PlatformEngineError as pe:
                send_json_response(writer, {"status": "error", "code": pe.code, "message": pe.message}, status=pe.status)
            return

        # 20A. Creator Collaboration System API
        if early_path.startswith("/api/collaborations"):
            try:
                if early_method == "GET" and early_path == "/api/collaborations/creators/search":
                    caller_id = platform_engine.extract_verified_user_id(headers, parse_query_param(req_str, "userId"))
                    query = parse_query_param(req_str, "q") or parse_query_param(req_str, "query")
                    send_json_response(writer, platform_engine.search_creators(caller_id, query))
                    return

                if early_method == "POST" and early_path == "/api/collaborations/invite":
                    body = await read_json_body(reader, headers)
                    caller_id = platform_engine.extract_verified_user_id(headers, body.get("userId") or body.get("originalCreatorId", ""))
                    res = platform_engine.invite_collaborator(caller_id, body)
                    notif = res.get("notification")
                    if notif and notif.get("recipientUserId") in connected_sockets:
                        ws_payload = dict(notif)
                        ws_payload["eventType"] = "COLLAB_INVITE"
                        asyncio.create_task(connected_sockets[notif["recipientUserId"]].send_text(json.dumps(ws_payload)))
                    send_json_response(writer, res)
                    return

                if early_method == "POST" and early_path == "/api/collaborations/respond":
                    body = await read_json_body(reader, headers)
                    caller_id = platform_engine.extract_verified_user_id(headers, body.get("userId", ""))
                    res = platform_engine.respond_to_collaboration(caller_id, body)
                    notif = res.get("notification")
                    if notif and notif.get("recipientUserId") in connected_sockets:
                        ws_payload = dict(notif)
                        ws_payload["eventType"] = notif.get("type", "COLLAB_RESPONSE")
                        asyncio.create_task(connected_sockets[notif["recipientUserId"]].send_text(json.dumps(ws_payload)))
                    send_json_response(writer, res)
                    return

                if early_method == "POST" and early_path == "/api/collaborations/cancel":
                    body = await read_json_body(reader, headers)
                    caller_id = platform_engine.extract_verified_user_id(headers, body.get("userId", ""))
                    res = platform_engine.cancel_collaboration_invite(caller_id, body)
                    collab = res.get("collaboration") or {}
                    rec_id = collab.get("invitedCreatorId")
                    if rec_id in connected_sockets:
                        ws_payload = {"eventType": "COLLAB_CANCELLED", "collaboration": collab}
                        asyncio.create_task(connected_sockets[rec_id].send_text(json.dumps(ws_payload)))
                    send_json_response(writer, res)
                    return

                if early_method == "POST" and early_path == "/api/collaborations/leave":
                    body = await read_json_body(reader, headers)
                    caller_id = platform_engine.extract_verified_user_id(headers, body.get("userId", ""))
                    res = platform_engine.leave_collaboration(caller_id, body)
                    notif = res.get("notification")
                    if notif and notif.get("recipientUserId") in connected_sockets:
                        ws_payload = dict(notif)
                        ws_payload["eventType"] = "COLLAB_LEFT"
                        asyncio.create_task(connected_sockets[notif["recipientUserId"]].send_text(json.dumps(ws_payload)))
                    send_json_response(writer, res)
                    return

                if early_method == "GET" and early_path == "/api/collaborations/list":
                    caller_id = platform_engine.extract_verified_user_id(headers, parse_query_param(req_str, "userId"))
                    bucket = parse_query_param(req_str, "filter") or "ALL"
                    send_json_response(writer, platform_engine.list_collaborations(caller_id, bucket))
                    return
            except PlatformEngineError as pe:
                send_json_response(writer, {"status": "error", "code": pe.code, "message": pe.message}, status=pe.status)
                return

        # 20B. Group Chats API (membership + creator/admin RBAC + media + sharedPostId)
        if early_path.startswith("/api/groups"):
            try:
                if early_method == "POST" and early_path == "/api/groups/create":
                    body = await read_json_body(reader, headers)
                    caller_id = platform_engine.extract_verified_user_id(headers, body.get("creatorId", ""))
                    res = platform_engine.create_group(body, caller_id)
                    send_json_response(writer, res)
                    return

                if early_method == "GET" and early_path == "/api/groups/list":
                    uid = platform_engine.extract_verified_user_id(headers, parse_query_param(req_str, "userId"))
                    send_json_response(writer, platform_engine.list_groups(uid))
                    return

                if early_method == "POST" and early_path == "/api/groups/messages/send":
                    body = await read_json_body(reader, headers)
                    caller_id = platform_engine.extract_verified_user_id(headers, body.get("senderId", ""))
                    res = platform_engine.send_group_message(body, caller_id)
                    for member_id in res.get("recipientMemberIds", []):
                        if member_id in connected_sockets:
                            ws_payload = dict(res["message"])
                            ws_payload["type"] = "GROUP_MESSAGE"
                            asyncio.create_task(connected_sockets[member_id].send_text(json.dumps(ws_payload)))
                    send_json_response(writer, {"status": "ok", "message": res["message"], "group": res["group"]})
                    return

                if early_method == "GET" and early_path == "/api/groups/messages/list":
                    gid = parse_query_param(req_str, "groupId")
                    caller_id = platform_engine.extract_verified_user_id(headers, parse_query_param(req_str, "userId"))
                    send_json_response(writer, platform_engine.list_group_messages(gid, caller_id))
                    return

                if early_method == "POST" and early_path == "/api/groups/messages/read":
                    body = await read_json_body(reader, headers)
                    gid = str(body.get("groupId", "")).strip()
                    caller_id = platform_engine.extract_verified_user_id(headers, body.get("userId", ""))
                    send_json_response(writer, platform_engine.mark_group_read(gid, caller_id))
                    return

                if early_method == "POST" and early_path == "/api/groups/update":
                    body = await read_json_body(reader, headers)
                    gid = str(body.get("groupId", "")).strip()
                    caller_id = platform_engine.extract_verified_user_id(headers, body.get("userId", ""))
                    send_json_response(writer, platform_engine.update_group(gid, body, caller_id))
                    return

                if early_method == "POST" and early_path == "/api/groups/members/add":
                    body = await read_json_body(reader, headers)
                    gid = str(body.get("groupId", "")).strip()
                    caller_id = platform_engine.extract_verified_user_id(headers, body.get("userId", ""))
                    send_json_response(writer, platform_engine.add_group_member(gid, caller_id, body.get("targetUserId", "")))
                    return

                if early_method == "POST" and early_path == "/api/groups/members/remove":
                    body = await read_json_body(reader, headers)
                    gid = str(body.get("groupId", "")).strip()
                    caller_id = platform_engine.extract_verified_user_id(headers, body.get("userId", ""))
                    send_json_response(writer, platform_engine.remove_group_member(gid, caller_id, body.get("targetUserId", "")))
                    return

                if early_method == "POST" and early_path == "/api/groups/leave":
                    body = await read_json_body(reader, headers)
                    gid = str(body.get("groupId", "")).strip()
                    caller_id = platform_engine.extract_verified_user_id(headers, body.get("userId", ""))
                    send_json_response(writer, platform_engine.leave_group(gid, caller_id))
                    return
            except PlatformEngineError as pe:
                send_json_response(writer, {"status": "error", "code": pe.code, "message": pe.message}, status=pe.status)
                return

        # 20C. Feedback & AI Feedback Assistant + Notifications + Privacy-First Owner AI Review
        if early_path.startswith("/api/feedback/") or early_path.startswith("/api/admin/feedback") or early_path == "/api/ai/activity" or early_path == "/api/admin/ai-activity" or early_path.startswith("/api/notifications/"):
            try:
                if early_method == "POST" and early_path == "/api/feedback/submit":
                    body = await read_json_body(reader, headers)
                    caller_id = platform_engine.extract_verified_user_id(headers, body.get("userId", ""))
                    send_json_response(writer, platform_engine.submit_feedback(body, caller_id))
                    return

                if early_method == "GET" and early_path == "/api/feedback/mine":
                    uid = platform_engine.extract_verified_user_id(headers, parse_query_param(req_str, "userId"))
                    send_json_response(writer, platform_engine.list_my_feedback(uid))
                    return

                if early_method == "GET" and early_path == "/api/notifications/list":
                    uid = platform_engine.extract_verified_user_id(headers, parse_query_param(req_str, "userId"))
                    send_json_response(writer, platform_engine.list_notifications(uid))
                    return

                if early_method == "POST" and early_path == "/api/notifications/read":
                    body = await read_json_body(reader, headers)
                    uid = platform_engine.extract_verified_user_id(headers, body.get("userId", ""))
                    send_json_response(writer, platform_engine.mark_notifications_read(uid, body.get("notificationIds")))
                    return

                if early_method == "POST" and early_path == "/api/ai/activity":
                    body = await read_json_body(reader, headers)
                    uid = platform_engine.extract_verified_user_id(headers, body.get("userId", "anonymous"))
                    res = platform_engine.log_ai_activity(
                        user_id=uid,
                        username=body.get("username", ""),
                        source=body.get("source", "AI_CHAT"),
                        prompt_text=body.get("promptPreview") or body.get("prompt", ""),
                        response_text=body.get("responsePreview") or body.get("response", ""),
                        is_grounded=bool(body.get("isGrounded", False)),
                    )
                    send_json_response(writer, res)
                    return

                if early_path == "/api/admin/feedback" and early_method == "GET":
                    ads_engine.require_owner_auth(headers, get_registered_users())
                    send_json_response(writer, platform_engine.list_all_feedback())
                    return

                if early_path.startswith("/api/admin/feedback/") and early_path.endswith("/status") and early_method == "POST":
                    owner_id = ads_engine.require_owner_auth(headers, get_registered_users())
                    fb_id = early_path[len("/api/admin/feedback/"):-len("/status")].strip("/")
                    body = await read_json_body(reader, headers)
                    res = platform_engine.update_feedback(fb_id, body, owner_id)
                    notif = res.get("notification")
                    if notif and notif.get("recipientUserId") in connected_sockets:
                        ws_n = dict(notif)
                        ws_n["eventType"] = "FEEDBACK_NOTIFICATION"
                        asyncio.create_task(connected_sockets[notif["recipientUserId"]].send_text(json.dumps(ws_n)))
                    send_json_response(writer, res)
                    return

                if early_path == "/api/admin/ai-activity" and early_method == "GET":
                    owner_id = ads_engine.require_owner_auth(headers, get_registered_users())
                    filter_user = parse_query_param(req_str, "userId")
                    send_json_response(writer, platform_engine.list_ai_activity_for_owner(owner_id, filter_user))
                    return
            except AdsEngineError as ae:
                send_json_response(writer, {"status": "error", "code": ae.code, "message": ae.message}, status=ae.status)
                return
            except PlatformEngineError as pe:
                send_json_response(writer, {"status": "error", "code": pe.code, "message": pe.message}, status=pe.status)
                return

        # 21. Owner Auth & RBAC + Sponsored Ads, Rotation, Reward Verification & Analytics
        req_parts = req_str.split(" ")
        http_method = req_parts[0].upper() if len(req_parts) >= 2 else ""
        http_path = req_parts[1].split("?")[0] if len(req_parts) >= 2 else ""

        if http_path.startswith("/api/owner/auth/") or http_path.startswith("/api/admin/ads/") or http_path.startswith("/api/ads/"):
            try:
                if http_method == "GET" and http_path == "/api/owner/auth/status":
                    res = ads_engine.get_owner_auth_status()
                    send_json_response(writer, {"status": "ok", **res})
                    return

                if http_method == "POST" and http_path == "/api/owner/auth/setup":
                    body = await read_json_body(reader, headers)
                    res = ads_engine.setup_owner_passkey(
                        body.get("userId") or headers.get("x-user-id", ""),
                        body.get("passkey", ""),
                        get_registered_users(),
                        confirm_passkey=body.get("confirmPasskey"),
                    )
                    send_json_response(writer, res)
                    return

                if http_method == "POST" and http_path == "/api/owner/auth/login":
                    body = await read_json_body(reader, headers)
                    res = ads_engine.login_owner(
                        body.get("userId") or headers.get("x-user-id", ""),
                        body.get("passkey", ""),
                        get_registered_users(),
                    )
                    send_json_response(writer, res)
                    return

                if http_method == "POST" and http_path == "/api/owner/auth/reset":
                    body = await read_json_body(reader, headers)
                    res = ads_engine.reset_owner_passkey(
                        body.get("userId") or headers.get("x-user-id", ""),
                        body.get("recoverySecret", ""),
                        get_registered_users(),
                        headers=headers,
                    )
                    send_json_response(writer, res)
                    return

                if http_method == "POST" and http_path == "/api/owner/auth/change-password":
                    body = await read_json_body(reader, headers)
                    res = ads_engine.change_owner_passkey(
                        body.get("userId") or headers.get("x-user-id", ""),
                        headers,
                        body.get("currentPasskey", ""),
                        body.get("newPasskey", ""),
                        body.get("confirmPasskey", ""),
                        get_registered_users(),
                    )
                    send_json_response(writer, res)
                    return

                # Strict Server-Side Owner RBAC for all /api/admin/ads/* routes
                if http_path.startswith("/api/admin/ads"):
                    owner_id = ads_engine.require_owner_auth(headers, get_registered_users())

                    if http_method == "GET" and http_path == "/api/admin/ads/campaigns":
                        campaigns = ads_engine.list_campaigns_admin()
                        send_json_response(writer, {"status": "ok", "campaigns": campaigns})
                        return

                    if http_method == "POST" and http_path == "/api/admin/ads/campaigns":
                        body = await read_json_body(reader, headers)
                        campaign = ads_engine.create_campaign(body, owner_id)
                        send_json_response(writer, {"status": "ok", "campaign": campaign})
                        return

                    if http_method == "PUT" and http_path.startswith("/api/admin/ads/campaigns/"):
                        camp_id = http_path.replace("/api/admin/ads/campaigns/", "").strip("/")
                        body = await read_json_body(reader, headers)
                        campaign = ads_engine.update_campaign(camp_id, body)
                        send_json_response(writer, {"status": "ok", "campaign": campaign})
                        return

                    if http_method == "POST" and http_path.startswith("/api/admin/ads/campaigns/") and http_path.endswith("/status"):
                        camp_id = http_path[len("/api/admin/ads/campaigns/"):-len("/status")].strip("/")
                        body = await read_json_body(reader, headers)
                        campaign = ads_engine.change_campaign_status(camp_id, body.get("action") or body.get("status", ""))
                        send_json_response(writer, {"status": "ok", "campaign": campaign})
                        return

                    if http_method == "GET" and http_path.startswith("/api/admin/ads/campaigns/") and http_path.endswith("/analytics"):
                        camp_id = http_path[len("/api/admin/ads/campaigns/"):-len("/analytics")].strip("/")
                        range_key = parse_query_param(req_str, "range") or "all"
                        start_date = parse_query_param(req_str, "startDate")
                        end_date = parse_query_param(req_str, "endDate")
                        report = ads_engine.get_campaign_analytics(camp_id, range_key, start_date, end_date)
                        send_json_response(writer, report)
                        return

                    send_json_response(writer, {"status": "error", "message": "Unknown admin ads endpoint"}, status=404)
                    return

                # Public / User-facing Sponsored Ads endpoints
                if http_method == "GET" and http_path == "/api/ads/eligible":
                    user_id = parse_query_param(req_str, "userId") or headers.get("x-user-id", "")
                    exclude_id = parse_query_param(req_str, "excludeCampaignId") or None
                    res = ads_engine.get_eligible_campaign_for_user(user_id, exclude_campaign_id=exclude_id)
                    send_json_response(writer, res)
                    return

                if http_method == "POST" and http_path == "/api/ads/watch/start":
                    body = await read_json_body(reader, headers)
                    res = ads_engine.start_watch_session(
                        body.get("userId") or headers.get("x-user-id", ""),
                        body.get("campaignId", ""),
                        event_id=body.get("eventId"),
                    )
                    send_json_response(writer, res)
                    return

                if http_method == "POST" and http_path == "/api/ads/watch/progress":
                    body = await read_json_body(reader, headers)
                    res = ads_engine.record_watch_progress(
                        body.get("userId") or headers.get("x-user-id", ""),
                        body.get("sessionId", ""),
                        body.get("watchToken", ""),
                        position_seconds=body.get("positionSeconds", 0),
                        duration_seconds=body.get("durationSeconds", 0),
                        is_playing=bool(body.get("isPlaying", True)),
                        event_id=body.get("eventId"),
                    )
                    send_json_response(writer, res)
                    return

                if http_method == "POST" and http_path == "/api/ads/watch/complete":
                    body = await read_json_body(reader, headers)
                    res = ads_engine.complete_watch_and_reward(
                        body.get("userId") or headers.get("x-user-id", ""),
                        body.get("campaignId", ""),
                        body.get("sessionId", ""),
                        body.get("watchToken", ""),
                        watched_seconds=body.get("watchedSeconds", 0),
                        duration_seconds=body.get("durationSeconds", 0),
                        event_id=body.get("eventId"),
                    )
                    send_json_response(writer, res)
                    return

                if http_method == "GET" and http_path == "/api/ads/wallet":
                    user_id = parse_query_param(req_str, "userId") or headers.get("x-user-id", "")
                    res = ads_engine.get_user_wallet(user_id)
                    send_json_response(writer, res)
                    return

            except AdsEngineError as ae:
                send_json_response(writer, {"status": "error", "code": ae.code, "message": ae.message}, status=ae.status)
                return

        # Default Health
        send_json_response(writer, {
            "service": "AKASH SOCIAL Backend Services",
            "status": "online",
            "health": "healthy"
        })

    except Exception:
        try:
            writer.close()
        except Exception:
            pass

# ----------------- STORAGE HELPERS -----------------

def save_message(msg):
    msgs = load_json(MESSAGES_DB_FILE, [])
    # Check if duplicate ID
    existing_idx = next((i for i, m in enumerate(msgs) if m.get("id") == msg.get("id")), -1)
    if existing_idx >= 0:
        msgs[existing_idx] = msg
    else:
        msgs.append(msg)
    save_json(MESSAGES_DB_FILE, msgs)

def mark_messages_as_seen(sender_id, reader_id, message_ids):
    msgs = load_json(MESSAGES_DB_FILE, [])
    updated = False
    for m in msgs:
        if m.get("senderId") == sender_id and m.get("receiverId") == reader_id:
            if not message_ids or m.get("id") in message_ids:
                if m.get("status") != "READ":
                    m["status"] = "READ"
                    m["seenTimestampMs"] = int(time.time() * 1000)
                    updated = True
    if updated:
        save_json(MESSAGES_DB_FILE, msgs)

def update_user_presence(user_id, is_online):
    presence = load_json(PRESENCE_DB_FILE, {})
    presence[user_id] = {
        "isOnline": is_online,
        "lastSeenMs": int(time.time() * 1000)
    }
    save_json(PRESENCE_DB_FILE, presence)

async def read_json_body(reader, headers):
    content_len = int(headers.get("content-length", 0))
    if content_len <= 0:
        return {}
    body_bytes = await reader.readexactly(content_len)
    try:
        return json.loads(body_bytes.decode("utf-8", errors="ignore"))
    except Exception:
        return {}

def parse_query_param(req_str, key):
    try:
        url_part = req_str.split(" ")[1]
        if "?" in url_part:
            query_str = url_part.split("?")[1]
            params = urllib.parse.parse_qs(query_str)
            vals = params.get(key, [])
            return vals[0].strip() if vals else ""
    except Exception:
        pass
    return ""

def send_json_response(writer, payload, status=200):
    reason_map = {
        200: "OK",
        201: "Created",
        400: "Bad Request",
        401: "Unauthorized",
        403: "Forbidden",
        404: "Not Found",
        409: "Conflict",
        428: "Precondition Required",
        429: "Too Many Requests",
        500: "Internal Server Error",
        503: "Service Unavailable",
    }
    status_text = reason_map.get(status, "OK" if status < 300 else "Error")
    resp_bytes = json.dumps(payload, indent=2).encode("utf-8")
    resp_header = (
        f"HTTP/1.1 {status} {status_text}\r\n"
        f"Content-Type: application/json; charset=utf-8\r\n"
        f"Access-Control-Allow-Origin: *\r\n"
        f"Access-Control-Allow-Methods: GET, POST, PUT, DELETE, OPTIONS\r\n"
        f"Access-Control-Allow-Headers: Content-Type, Authorization, X-User-Id, X-File-Name, X-Media-Kind\r\n"
        f"Content-Length: {len(resp_bytes)}\r\n"
        f"Connection: close\r\n\r\n"
    )
    writer.write(resp_header.encode("utf-8") + resp_bytes)
    asyncio.create_task(drain_and_close(writer))

async def drain_and_close(writer):
    try:
        await writer.drain()
        writer.close()
    except Exception:
        pass

async def main():
    get_registered_users()  # Ensure initial registered creators saved
    server = await asyncio.start_server(handle_client, "0.0.0.0", PORT)
    print(f"AKASH SOCIAL Full Signaling, DM, Presence & Gateway running on port {PORT}...")
    async with server:
        await server.serve_forever()

if __name__ == "__main__":
    asyncio.run(main())
