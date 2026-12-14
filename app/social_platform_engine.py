#!/usr/bin/env python3
"""
AKASH SOCIAL — Modular Backend Platform Engine
Handles Salted Auth & Sessions, Post Privacy, Group Chats, Premium Trials & Earned Verification,
Feedback + Gemini AI Feedback Assistant, Notifications, App Version Manifest,
and Privacy-First Owner AI Review (strictly isolated from DMs & Group Chats).
"""

import base64
import hashlib
import hmac
import json
import os
import secrets
import threading
import time
from datetime import datetime, timedelta, timezone

IST_TZ = timezone(timedelta(hours=5, minutes=30))
OFFICIAL_OWNER_ID = "user_akash_dev"
USER_TOKEN_TTL_MS = 30 * 24 * 3600 * 1000  # 30 days
TRIAL_DURATION_DAYS = 20
REQUIRED_FANS_FOR_PREMIUM = 100
REQUIRED_REACH_FOR_PREMIUM = 500

VALID_FEEDBACK_STATUSES = [
    "submitted",
    "under_review",
    "accepted",
    "planned",
    "in_development",
    "released",
    "not_planned",
]

ALLOWED_AI_SOURCES = {
    "AI_CHAT",
    "AI_FEEDBACK",
    "AI_LYRICS",
    "AI_IMAGE",
    "AI_VIDEO",
    "DISCOVER_SEARCH",
    "CREATOR_ASSIST",
    "STUDIO_BOOST",
}
FORBIDDEN_AI_SOURCES = {"DM", "DIRECT_MESSAGE", "GROUP_CHAT", "PRIVATE_CHAT"}


class PlatformEngineError(Exception):
    def __init__(self, message, status=400, code="BAD_REQUEST"):
        super().__init__(message)
        self.message = message
        self.status = status
        self.code = code


class SocialPlatformEngine:
    def __init__(self, db_dir, ads_engine=None, gemini_fn=None, now_ms_fn=None):
        self.db_dir = db_dir
        os.makedirs(self.db_dir, exist_ok=True)
        self.ads_engine = ads_engine
        self.gemini_fn = gemini_fn
        self._now_ms_fn = now_ms_fn or (lambda: int(time.time() * 1000))
        self._lock = threading.RLock()

        self.users_file = os.path.join(self.db_dir, "users_db.json")
        self.revoked_tokens_file = os.path.join(self.db_dir, "revoked_tokens_db.json")
        self.blocks_file = os.path.join(self.db_dir, "blocks_db.json")
        self.privacy_file = os.path.join(self.db_dir, "privacy_db.json")
        self.posts_file = os.path.join(self.db_dir, "posts_db.json")
        self.collaborations_file = os.path.join(self.db_dir, "collaborations_db.json")
        self.stories_file = os.path.join(self.db_dir, "stories_db.json")
        self.groups_file = os.path.join(self.db_dir, "groups_db.json")
        self.group_messages_file = os.path.join(self.db_dir, "group_messages_db.json")
        self.feedback_file = os.path.join(self.db_dir, "feedback_db.json")
        self.notifications_file = os.path.join(self.db_dir, "notifications_db.json")
        self.ai_activity_file = os.path.join(self.db_dir, "ai_activity_db.json")
        self.ai_audit_file = os.path.join(self.db_dir, "ai_review_audit_db.json")
        self.app_version_file = os.path.join(self.db_dir, "app_version_db.json")
        self.fallback_secret_file = os.path.join(self.db_dir, "platform_token_secret.json")

    def now_ms(self):
        return int(self._now_ms_fn())

    def _load_json(self, path, default):
        if os.path.exists(path):
            try:
                with open(path, "r", encoding="utf-8") as f:
                    return json.load(f)
            except Exception:
                return default
        return default

    def _save_json(self, path, data):
        tmp_path = f"{path}.{os.getpid()}.{threading.get_ident()}.tmp"
        with open(tmp_path, "w", encoding="utf-8") as f:
            json.dump(data, f, indent=2)
        os.replace(tmp_path, path)

    def _get_token_secret(self):
        if self.ads_engine is not None:
            return self.ads_engine._get_or_init_token_secret()
        cfg = self._load_json(self.fallback_secret_file, {})
        sec = cfg.get("tokenSecret", "")
        if not sec:
            sec = secrets.token_hex(32)
            cfg["tokenSecret"] = sec
            self._save_json(self.fallback_secret_file, cfg)
        return sec

    # ----------------- USER STORE & SANITIZATION -----------------

    def default_seed_users(self):
        return [
            {
                "id": OFFICIAL_OWNER_ID,
                "username": "akash_dev",
                "name": "Akash Singh Parihar",
                "bio": "Owner, Creator & Developer of AKASH SOCIAL",
                "isOwner": True,
                "role": "OWNER",
                "isVip": True,
                "premiumSource": "LIFETIME",
                "premiumMemberSinceMs": 0,
                "premiumPaidExpiresAtMs": 0,
                "avatarUrl": "",
                "fansCount": 1200,
                "friendsCount": 5,
                "totalReach": 15000,
                "friendIds": ["user_aarav", "user_priya_sharma", "user_rohit_verma", "user_sneha_music", "user_vikram_fitness"],
                "closeFriendsIds": ["user_aarav", "user_priya_sharma"],
            },
            {
                "id": "user_aarav",
                "username": "aarav_creates",
                "name": "Aarav Sharma",
                "bio": "Digital artist & UI explorer from Bhopal",
                "isOwner": False,
                "role": "USER",
                "isVip": False,
                "premiumSource": "NONE",
                "premiumMemberSinceMs": 0,
                "avatarUrl": "",
                "fansCount": 140,
                "friendsCount": 2,
                "totalReach": 650,
                "friendIds": [OFFICIAL_OWNER_ID, "user_priya_sharma"],
                "closeFriendsIds": [OFFICIAL_OWNER_ID],
            },
            {
                "id": "user_priya_sharma",
                "username": "priya_art",
                "name": "Priya Sharma",
                "bio": "Digital Artist & Visual Storyteller",
                "isOwner": False,
                "role": "USER",
                "isVip": False,
                "premiumSource": "NONE",
                "premiumMemberSinceMs": 0,
                "avatarUrl": "",
                "fansCount": 95,
                "friendsCount": 2,
                "totalReach": 420,
                "friendIds": [OFFICIAL_OWNER_ID, "user_aarav"],
                "closeFriendsIds": [],
            },
            {
                "id": "user_rohit_verma",
                "username": "rohit_v",
                "name": "Rohit Verma",
                "bio": "Film Director & Reel Creator",
                "isOwner": False,
                "role": "USER",
                "isVip": False,
                "premiumSource": "NONE",
                "premiumMemberSinceMs": 0,
                "avatarUrl": "",
                "fansCount": 60,
                "friendsCount": 1,
                "totalReach": 300,
                "friendIds": [OFFICIAL_OWNER_ID],
                "closeFriendsIds": [],
            },
            {
                "id": "user_sneha_music",
                "username": "sneha_beats",
                "name": "Sneha Patel",
                "bio": "Music Producer & DJ",
                "isOwner": False,
                "role": "USER",
                "isVip": False,
                "premiumSource": "NONE",
                "premiumMemberSinceMs": 0,
                "avatarUrl": "",
                "fansCount": 115,
                "friendsCount": 1,
                "totalReach": 520,
                "friendIds": [OFFICIAL_OWNER_ID],
                "closeFriendsIds": [],
            },
            {
                "id": "user_vikram_fitness",
                "username": "vikram_fit",
                "name": "Vikram Rathore",
                "bio": "Fitness Coach & Calisthenics Athlete",
                "isOwner": False,
                "role": "USER",
                "isVip": False,
                "premiumSource": "NONE",
                "premiumMemberSinceMs": 0,
                "avatarUrl": "",
                "fansCount": 80,
                "friendsCount": 1,
                "totalReach": 310,
                "friendIds": [OFFICIAL_OWNER_ID],
                "closeFriendsIds": [],
            },
        ]

    def get_users_raw(self):
        with self._lock:
            if not os.path.exists(self.users_file):
                seeds = self.default_seed_users()
                self._save_json(self.users_file, seeds)
                return seeds
            users = self._load_json(self.users_file, [])
            if not isinstance(users, list):
                users = self.default_seed_users()
                self._save_json(self.users_file, users)
            return users

    def sanitize_user(self, user_obj):
        if not isinstance(user_obj, dict):
            return user_obj
        safe = dict(user_obj)
        for secret_key in ("passwordHash", "passwordSalt", "recoveryCodeHash", "recoveryCodeSalt"):
            safe.pop(secret_key, None)
        return safe

    def _hash_secret(self, value, salt_hex):
        return hashlib.pbkdf2_hmac(
            "sha256",
            (value or "").encode("utf-8"),
            bytes.fromhex(salt_hex),
            120_000,
        ).hex()

    def _issue_user_token(self, user_id, role="USER"):
        now = self.now_ms()
        exp = now + USER_TOKEN_TTL_MS
        payload = {
            "sub": user_id,
            "role": role,
            "iat": now,
            "exp": exp,
            "jti": secrets.token_hex(12),
        }
        payload_b64 = base64.urlsafe_b64encode(
            json.dumps(payload, separators=(",", ":")).encode("utf-8")
        ).decode("ascii").rstrip("=")
        secret = self._get_token_secret()
        sig = hmac.new(secret.encode("utf-8"), payload_b64.encode("ascii"), hashlib.sha256).hexdigest()
        return f"{payload_b64}.{sig}", exp

    def _decode_user_token(self, token):
        if not token or "." not in token:
            raise PlatformEngineError("Invalid authentication token.", status=401, code="UNAUTHORIZED")
        try:
            payload_b64, sig = token.split(".", 1)
            secret = self._get_token_secret()
            expected_sig = hmac.new(secret.encode("utf-8"), payload_b64.encode("ascii"), hashlib.sha256).hexdigest()
            if not hmac.compare_digest(sig, expected_sig):
                raise PlatformEngineError("Invalid token signature.", status=401, code="UNAUTHORIZED")
            padding = "=" * ((4 - len(payload_b64) % 4) % 4)
            payload = json.loads(base64.urlsafe_b64decode(payload_b64 + padding).decode("utf-8"))
        except PlatformEngineError:
            raise
        except Exception:
            raise PlatformEngineError("Malformed authentication token.", status=401, code="UNAUTHORIZED")

        if int(payload.get("exp", 0)) < self.now_ms():
            raise PlatformEngineError("Session expired. Please sign in again.", status=401, code="TOKEN_EXPIRED")

        revoked = set(self._load_json(self.revoked_tokens_file, []))
        if payload.get("jti") in revoked:
            raise PlatformEngineError("Session has been logged out.", status=401, code="TOKEN_REVOKED")
        return payload

    def extract_verified_user_id(self, headers, fallback_user_id="", required=False):
        auth_header = ""
        x_user_id = ""
        for k, v in (headers or {}).items():
            kl = str(k).lower()
            if kl == "authorization":
                auth_header = str(v).strip()
            elif kl == "x-user-id":
                x_user_id = str(v).strip()
        if auth_header.startswith("Bearer "):
            token = auth_header[7:].strip()
            payload = self._decode_user_token(token)
            return payload.get("sub", "")
        if required:
            raise PlatformEngineError("Authentication required.", status=401, code="UNAUTHORIZED")
        return (fallback_user_id or x_user_id or "").strip()

    # ----------------- AUTH ENDPOINTS -----------------

    def register_user(self, body):
        with self._lock:
            username = str(body.get("username", "")).strip().lstrip("@").lower()
            name = str(body.get("name", "")).strip() or username
            password = str(body.get("password", "")).strip()
            phone = str(body.get("phoneNumber", "")).strip()
            recovery_code = str(body.get("recoveryCode", "")).strip()
            requested_id = str(body.get("userId", "")).strip()

            if not username or len(username) < 3:
                raise PlatformEngineError("Username must be at least 3 characters.", status=400, code="INVALID_USERNAME")
            if not password or len(password) < 4:
                raise PlatformEngineError("Password must be at least 4 characters.", status=400, code="INVALID_PASSWORD")

            users = self.get_users_raw()
            if any(str(u.get("username", "")).lower() == username for u in users):
                raise PlatformEngineError(f"Username @{username} is already taken.", status=409, code="USERNAME_EXISTS")

            uid = requested_id if (requested_id and not any(u.get("id") == requested_id for u in users)) else f"user_{username}_{int(self.now_ms() % 1000000)}"
            salt_hex = secrets.token_hex(16)
            pw_hash = self._hash_secret(password, salt_hex)

            rec_salt = secrets.token_hex(16) if recovery_code else ""
            rec_hash = self._hash_secret(recovery_code, rec_salt) if recovery_code else ""

            new_user = {
                "id": uid,
                "username": username,
                "name": name,
                "bio": str(body.get("bio", "")).strip(),
                "phoneNumber": phone,
                "isOwner": False,
                "role": "USER",
                "isVip": False,
                "premiumSource": "NONE",
                "premiumMemberSinceMs": 0,
                "premiumTrialStartedAtMs": 0,
                "premiumTrialExpiresAtMs": 0,
                "premiumTasksEarnedExpiresAtMs": 0,
                "premiumPaidExpiresAtMs": 0,
                "isLaunchRewardClaimed": False,
                "avatarUrl": str(body.get("avatarUrl", "")).strip(),
                "fansCount": 0,
                "friendsCount": 0,
                "totalReach": 0,
                "friendIds": [],
                "closeFriendsIds": [],
                "passwordSalt": salt_hex,
                "passwordHash": pw_hash,
                "recoveryCodeSalt": rec_salt,
                "recoveryCodeHash": rec_hash,
                "createdAtMs": self.now_ms(),
            }
            users.append(new_user)
            self._save_json(self.users_file, users)
            token, exp = self._issue_user_token(uid, "USER")
            return {
                "status": "ok",
                "token": token,
                "expiresAtMs": exp,
                "user": self.sanitize_user(new_user),
            }

    def login_user(self, body):
        with self._lock:
            identifier = str(body.get("identifier") or body.get("username") or body.get("userId") or "").strip().lstrip("@").lower()
            password = str(body.get("password", "")).strip()
            if not identifier or not password:
                raise PlatformEngineError("Username and password are required.", status=400, code="MISSING_CREDENTIALS")

            users = self.get_users_raw()
            user_obj = next(
                (
                    u for u in users
                    if str(u.get("id", "")).lower() == identifier
                    or str(u.get("username", "")).lstrip("@").lower() == identifier
                    or (u.get("phoneNumber") and str(u.get("phoneNumber", "")).strip() == identifier)
                ),
                None,
            )
            if not user_obj:
                raise PlatformEngineError("Account not found.", status=404, code="USER_NOT_FOUND")

            salt_hex = user_obj.get("passwordSalt", "")
            pw_hash = user_obj.get("passwordHash", "")
            if not pw_hash or not salt_hex:
                # Seeded creator account first password activation ONLY if user hasn't set a password yet AND NOT owner
                raise PlatformEngineError("Password not configured for this account. Use account setup or recovery.", status=401, code="PASSWORD_NOT_SET")

            candidate = self._hash_secret(password, salt_hex)
            if not hmac.compare_digest(candidate, pw_hash):
                raise PlatformEngineError("Invalid username or password.", status=401, code="INVALID_CREDENTIALS")

            role = "OWNER" if (user_obj.get("id") == OFFICIAL_OWNER_ID or user_obj.get("isOwner")) else user_obj.get("role", "USER")
            token, exp = self._issue_user_token(user_obj["id"], role)
            return {
                "status": "ok",
                "token": token,
                "expiresAtMs": exp,
                "user": self.sanitize_user(user_obj),
            }

    def verify_user_session(self, headers):
        auth_header = ""
        for k, v in (headers or {}).items():
            if str(k).lower() == "authorization":
                auth_header = str(v).strip()
                break
        if not auth_header.startswith("Bearer "):
            raise PlatformEngineError("Authorization Bearer token required.", status=401, code="UNAUTHORIZED")
        payload = self._decode_user_token(auth_header[7:].strip())
        uid = payload.get("sub")
        users = self.get_users_raw()
        user_obj = next((u for u in users if u.get("id") == uid), None)
        if not user_obj:
            raise PlatformEngineError("User account no longer exists.", status=401, code="USER_NOT_FOUND")
        return {
            "status": "ok",
            "userId": uid,
            "role": payload.get("role", "USER"),
            "expiresAtMs": payload.get("exp"),
            "user": self.sanitize_user(user_obj),
        }

    def recover_account(self, body):
        with self._lock:
            identifier = str(body.get("identifier") or body.get("username") or "").strip().lstrip("@").lower()
            recovery_code = str(body.get("recoveryCode", "")).strip()
            new_password = str(body.get("newPassword", "")).strip()
            if not identifier or not recovery_code or len(new_password) < 4:
                raise PlatformEngineError("Identifier, recovery code, and new password (min 4 chars) are required.", status=400, code="INVALID_REQUEST")

            users = self.get_users_raw()
            user_obj = next(
                (
                    u for u in users
                    if str(u.get("username", "")).lstrip("@").lower() == identifier
                    or str(u.get("id", "")).lower() == identifier
                ),
                None,
            )
            if not user_obj:
                raise PlatformEngineError("Account not found.", status=404, code="USER_NOT_FOUND")

            rec_salt = user_obj.get("recoveryCodeSalt", "")
            rec_hash = user_obj.get("recoveryCodeHash", "")
            if not rec_salt or not rec_hash:
                raise PlatformEngineError("No recovery code is configured on this account.", status=400, code="NO_RECOVERY_CODE")

            if not hmac.compare_digest(self._hash_secret(recovery_code, rec_salt), rec_hash):
                raise PlatformEngineError("Invalid recovery code.", status=401, code="INVALID_RECOVERY_CODE")

            new_salt = secrets.token_hex(16)
            user_obj["passwordSalt"] = new_salt
            user_obj["passwordHash"] = self._hash_secret(new_password, new_salt)
            self._save_json(self.users_file, users)
            role = "OWNER" if (user_obj.get("id") == OFFICIAL_OWNER_ID or user_obj.get("isOwner")) else user_obj.get("role", "USER")
            token, exp = self._issue_user_token(user_obj["id"], role)
            return {
                "status": "ok",
                "message": "Password reset successfully.",
                "token": token,
                "expiresAtMs": exp,
                "user": self.sanitize_user(user_obj),
            }

    def logout_token(self, headers):
        with self._lock:
            auth_header = ""
            for k, v in (headers or {}).items():
                if str(k).lower() == "authorization":
                    auth_header = str(v).strip()
                    break
            if not auth_header.startswith("Bearer "):
                return {"status": "ok", "message": "Signed out locally."}
            token = auth_header[7:].strip()
            try:
                payload = self._decode_user_token(token)
            except PlatformEngineError:
                return {"status": "ok", "message": "Token already invalid or expired."}
            jti = payload.get("jti")
            if jti:
                revoked = self._load_json(self.revoked_tokens_file, [])
                if jti not in revoked:
                    revoked.append(jti)
                    if len(revoked) > 5000:
                        revoked = revoked[-3000:]
                    self._save_json(self.revoked_tokens_file, revoked)
            return {"status": "ok", "message": "Session revoked cleanly."}

    # ----------------- PREMIUM & CLOSE FRIENDS -----------------

    def get_premium_status(self, user_id):
        users = self.get_users_raw()
        user_obj = next((u for u in users if u.get("id") == user_id), None)
        now_ms = self.now_ms()
        if not user_obj:
            return {
                "status": "ok",
                "userId": user_id,
                "isOwner": False,
                "isPremiumActive": False,
                "membershipType": "NONE",
                "memberSinceMs": 0,
                "memberSinceLabel": "",
                "expiresAtMs": 0,
                "remainingDays": 0,
                "isLaunchRewardClaimed": False,
            }

        is_owner = bool(user_obj.get("isOwner")) or user_id == OFFICIAL_OWNER_ID
        if is_owner:
            return {
                "status": "ok",
                "userId": user_id,
                "isOwner": True,
                "isPremiumActive": True,
                "membershipType": "LIFETIME",
                "memberSinceMs": 0,
                "memberSinceLabel": "Lifetime",
                "expiresAtMs": 0,
                "remainingDays": 0,
                "isLaunchRewardClaimed": True,
            }

        paid_exp = int(user_obj.get("premiumPaidExpiresAtMs") or 0)
        trial_exp = int(user_obj.get("premiumTrialExpiresAtMs") or 0)
        tasks_exp = int(user_obj.get("premiumTasksEarnedExpiresAtMs") or 0)
        expires_at = max(paid_exp, trial_exp, tasks_exp)
        is_vip = bool(user_obj.get("isVip", False))
        is_active = is_vip and expires_at > now_ms

        member_since_ms = int(user_obj.get("premiumMemberSinceMs") or 0)
        member_since_label = ""
        if member_since_ms > 0:
            member_since_label = datetime.fromtimestamp(member_since_ms / 1000.0, tz=IST_TZ).strftime("%d %B %Y")

        remaining_days = max(0, int((expires_at - now_ms + 86399999) // 86400000)) if is_active else 0
        prem_src = user_obj.get("premiumSource", "NONE") if is_active else "NONE"
        return {
            "status": "ok",
            "userId": user_id,
            "isOwner": False,
            "isPremiumActive": is_active,
            "membershipType": prem_src,
            "memberSinceMs": member_since_ms,
            "memberSinceLabel": member_since_label,
            "expiresAtMs": expires_at if is_active else 0,
            "remainingDays": remaining_days,
            "isLaunchRewardClaimed": bool(user_obj.get("isLaunchRewardClaimed", False)),
        }

    def claim_launch_trial(self, user_id):
        with self._lock:
            if not user_id:
                raise PlatformEngineError("Missing userId.", status=400, code="MISSING_USER_ID")
            users = self.get_users_raw()
            user_obj = next((u for u in users if u.get("id") == user_id), None)
            if not user_obj:
                raise PlatformEngineError("User account not found.", status=404, code="USER_NOT_FOUND")
            if user_obj.get("isOwner") or user_id == OFFICIAL_OWNER_ID:
                return {"status": "ok", "message": "Owner already holds Lifetime Premium.", **self.get_premium_status(user_id)}
            if user_obj.get("isLaunchRewardClaimed"):
                raise PlatformEngineError("20-Day Launch Trial has already been claimed on this account.", status=409, code="TRIAL_ALREADY_CLAIMED")

            now_ms = self.now_ms()
            trial_exp = now_ms + TRIAL_DURATION_DAYS * 86400 * 1000
            user_obj["isLaunchRewardClaimed"] = True
            user_obj["isVip"] = True
            user_obj["premiumSource"] = "TRIAL"
            user_obj["premiumTrialStartedAtMs"] = now_ms
            user_obj["premiumTrialExpiresAtMs"] = trial_exp
            if not user_obj.get("premiumMemberSinceMs"):
                user_obj["premiumMemberSinceMs"] = now_ms
            self._save_json(self.users_file, users)
            return {
                "status": "ok",
                "message": "20-Day Launch Premium Trial activated!",
                **self.get_premium_status(user_id),
            }

    def claim_earned_premium(self, user_id):
        with self._lock:
            if not user_id:
                raise PlatformEngineError("Missing userId.", status=400, code="MISSING_USER_ID")
            users = self.get_users_raw()
            user_obj = next((u for u in users if u.get("id") == user_id), None)
            if not user_obj:
                raise PlatformEngineError("User account not found.", status=404, code="USER_NOT_FOUND")
            if user_obj.get("isOwner") or user_id == OFFICIAL_OWNER_ID:
                return {"status": "ok", "message": "Owner already holds Lifetime Premium.", **self.get_premium_status(user_id)}

            fans = int(user_obj.get("fansCount") or 0)
            reach = int(user_obj.get("totalReach") or 0)
            if fans < REQUIRED_FANS_FOR_PREMIUM or reach < REQUIRED_REACH_FOR_PREMIUM:
                raise PlatformEngineError(
                    f"Earn {REQUIRED_FANS_FOR_PREMIUM} Fans and {REQUIRED_REACH_FOR_PREMIUM} Total Reach to unlock 20-Day Earned Premium (current: {fans} Fans, {reach} Reach).",
                    status=403,
                    code="ELIGIBILITY_NOT_MET",
                )

            now_ms = self.now_ms()
            current_exp = max(
                now_ms,
                int(user_obj.get("premiumTasksEarnedExpiresAtMs") or 0),
                int(user_obj.get("premiumTrialExpiresAtMs") or 0),
            )
            new_exp = current_exp + TRIAL_DURATION_DAYS * 86400 * 1000
            user_obj["isVip"] = True
            user_obj["premiumSource"] = "TASKS"
            user_obj["premiumTasksEarnedExpiresAtMs"] = new_exp
            if not user_obj.get("premiumMemberSinceMs"):
                user_obj["premiumMemberSinceMs"] = now_ms
            self._save_json(self.users_file, users)
            return {
                "status": "ok",
                "message": "20-Day Earned Premium activated via 100 Fans & 500 Reach!",
                **self.get_premium_status(user_id),
            }

    def update_close_friends(self, user_id, close_friends_ids):
        with self._lock:
            if not user_id:
                raise PlatformEngineError("Missing userId.", status=400, code="MISSING_USER_ID")
            clean_ids = sorted(set(str(x).strip() for x in (close_friends_ids or []) if str(x).strip() and str(x).strip() != user_id))
            users = self.get_users_raw()
            user_obj = next((u for u in users if u.get("id") == user_id), None)
            if user_obj:
                user_obj["closeFriendsIds"] = clean_ids
                self._save_json(self.users_file, users)
            privacy_db = self._load_json(self.privacy_file, {})
            u_priv = privacy_db.setdefault(user_id, {})
            u_priv["closeFriendsIds"] = clean_ids
            self._save_json(self.privacy_file, privacy_db)
            return {"status": "ok", "userId": user_id, "closeFriendsIds": clean_ids}

    def toggle_fan(self, caller_id, body):
        with self._lock:
            users = self.get_users_raw()
            caller = self._require_registered_non_guest(
                caller_id, users=users, err_msg="Sign in with a creator account to become a fan."
            )
            target_id = str(body.get("targetUserId") or body.get("creatorId") or "").strip()
            if not target_id:
                raise PlatformEngineError("targetUserId is required.", status=400, code="MISSING_TARGET_ID")
            if target_id == caller_id:
                raise PlatformEngineError("You cannot become a fan of your own account.", status=400, code="SELF_FAN")
            target = next((u for u in users if u.get("id") == target_id), None)
            if not target:
                raise PlatformEngineError("Creator account not found.", status=404, code="USER_NOT_FOUND")

            blocks_db = self._load_json(self.blocks_file, {})
            privacy_db = self._load_json(self.privacy_file, {})
            if self._is_blocked_or_restricted_between(caller_id, target_id, blocks_db=blocks_db, privacy_db=privacy_db):
                raise PlatformEngineError("Action unavailable due to account block or restriction.", status=403, code="BLOCKED_USER")

            caller_following = list(caller.get("followingIds") or [])
            target_fans = list(target.get("fanIds") or [])
            caller_friends = list(caller.get("friendIds") or [])
            target_friends = list(target.get("friendIds") or [])
            caller_fans = list(caller.get("fanIds") or [])
            target_following = list(target.get("followingIds") or [])

            currently_fan = (target_id in caller_following) or (caller_id in target_fans)
            action = str(body.get("action") or "").strip().upper()
            if action == "FOLLOW" or action == "FAN":
                desired_fan = True
            elif action == "UNFOLLOW" or action == "UNFAN":
                desired_fan = False
            else:
                desired_fan = not currently_fan

            if desired_fan:
                if target_id not in caller_following:
                    caller_following.append(target_id)
                if caller_id not in target_fans:
                    target_fans.append(caller_id)
                if not currently_fan:
                    target["fansCount"] = max(len(target_fans), int(target.get("fansCount") or 0) + 1)
            else:
                caller_following = [x for x in caller_following if x != target_id]
                target_fans = [x for x in target_fans if x != caller_id]
                if currently_fan:
                    target["fansCount"] = max(0, int(target.get("fansCount") or 0) - 1)

            caller["followingIds"] = caller_following
            target["fanIds"] = target_fans

            # Mutual friendship when both creators are fans of each other (or already mutual friends)
            target_follows_caller = (caller_id in target_following) or (target_id in caller_fans)
            is_mutual = bool(desired_fan and target_follows_caller)
            if is_mutual:
                if target_id not in caller_friends:
                    caller_friends.append(target_id)
                if caller_id not in target_friends:
                    target_friends.append(caller_id)
            else:
                caller_friends = [x for x in caller_friends if x != target_id]
                target_friends = [x for x in target_friends if x != caller_id]

            caller["friendIds"] = caller_friends
            target["friendIds"] = target_friends
            caller["friendsCount"] = len(caller_friends)
            target["friendsCount"] = len(target_friends)

            self._save_json(self.users_file, users)

            notif = None
            if desired_fan and not currently_fan:
                caller_name = caller.get("name") or f"@{caller.get('username', caller_id)}"
                notif_type = "FRIEND_CONNECTED" if is_mutual else "FAN_GAINED"
                notif_title = "New Mutual Friend" if is_mutual else "New Fan"
                notif_desc = (
                    f"{caller_name} became your fan — you are now mutual Friends!"
                    if is_mutual
                    else f"{caller_name} started following you as a Fan."
                )
                notif = self.push_notification(
                    recipient_user_id=target_id,
                    title=notif_title,
                    description=notif_desc,
                    notif_type=notif_type,
                    target_id=caller_id,
                    extra={
                        "actorId": caller_id,
                        "actorName": caller_name,
                        "actorUsername": str(caller.get("username") or "").lstrip("@"),
                    },
                )

            return {
                "status": "ok",
                "isFan": desired_fan,
                "isFriend": is_mutual,
                "targetUser": self.sanitize_user(target),
                "callerUser": self.sanitize_user(caller),
                "notification": notif,
            }

    # ----------------- POST PRIVACY, VISIBILITY & COLLABORATIONS -----------------

    def normalize_post_privacy(self, raw_privacy):
        val = str(raw_privacy or "PUBLIC").strip().upper()
        if val in ("PUBLIC", "PRIVATE", "CLOSE_FRIENDS"):
            return val
        return "PUBLIC"

    def _post_all_creator_ids(self, post_obj):
        ids = []
        author_id = str((post_obj or {}).get("authorId") or "").strip()
        if author_id:
            ids.append(author_id)
        for c in (post_obj or {}).get("collaborators") or []:
            if isinstance(c, dict):
                cid = str(c.get("userId") or "").strip()
                if cid and cid not in ids:
                    ids.append(cid)
        return ids

    def _is_user_private_account(self, user_id, user_obj, privacy_db):
        if not user_id:
            return False
        if bool((privacy_db or {}).get(user_id, {}).get("isPrivateAccount", False)):
            return True
        if user_obj:
            ps = user_obj.get("privacySettings") or {}
            if bool(ps.get("isPrivateAccount", False)) or bool(user_obj.get("isPrivateAccount", False)):
                return True
        return False

    def _is_blocked_or_restricted_between(self, uid_a, uid_b, blocks_db=None, privacy_db=None):
        if not uid_a or not uid_b:
            return False
        blocks = blocks_db if blocks_db is not None else self._load_json(self.blocks_file, {})
        if uid_a in blocks.get(uid_b, []) or uid_b in blocks.get(uid_a, []):
            return True
        priv = privacy_db if privacy_db is not None else self._load_json(self.privacy_file, {})
        if uid_a in priv.get(uid_b, {}).get("restrictedUserIds", []) or uid_b in priv.get(uid_a, {}).get("restrictedUserIds", []):
            return True
        return False

    def _require_registered_non_guest(self, user_id, users=None, err_msg="Registered non-guest account is required."):
        uid = str(user_id or "").strip()
        if not uid or uid.lower().startswith("guest_"):
            raise PlatformEngineError(err_msg, status=403, code="GUEST_FORBIDDEN")
        users_list = users if users is not None else self.get_users_raw()
        user_obj = next((u for u in users_list if u.get("id") == uid), None)
        if not user_obj:
            raise PlatformEngineError("Creator account not found.", status=404, code="USER_NOT_FOUND")
        if bool(user_obj.get("isGuest", False)):
            raise PlatformEngineError(err_msg, status=403, code="GUEST_FORBIDDEN")
        return user_obj

    def _build_collaborator_summary(self, user_obj):
        return {
            "userId": user_obj.get("id", ""),
            "name": user_obj.get("name", ""),
            "username": str(user_obj.get("username", "")).lstrip("@"),
            "avatarUrl": str(user_obj.get("avatarUrl") or ""),
            "hasVipStar": bool(user_obj.get("isVip", False)),
            "isVerified": bool(user_obj.get("isVerified", False) or user_obj.get("isOwner", False)),
        }

    def can_viewer_see_post(self, viewer_id, post_obj, users_list=None, blocks_db=None, privacy_db=None):
        if not post_obj:
            return False
        author_id = str(post_obj.get("authorId") or "").strip()
        creator_ids = self._post_all_creator_ids(post_obj)
        blocks = blocks_db if blocks_db is not None else self._load_json(self.blocks_file, {})
        priv = privacy_db if privacy_db is not None else self._load_json(self.privacy_file, {})

        if viewer_id:
            for cid in creator_ids:
                if viewer_id in blocks.get(cid, []) or cid in blocks.get(viewer_id, []):
                    return False
                if viewer_id in priv.get(cid, {}).get("restrictedUserIds", []):
                    return False

        if viewer_id and viewer_id in creator_ids:
            return True

        users = users_list if users_list is not None else self.get_users_raw()
        users_by_id = {u.get("id"): u for u in users if u.get("id")}
        author = users_by_id.get(author_id)
        viewer = users_by_id.get(viewer_id) if viewer_id else None
        viewer_friends = set((viewer or {}).get("friendIds", []))

        privacy = self.normalize_post_privacy(post_obj.get("privacy"))

        # Check private accounts across all creators so collaborations never expose private-account content publicly
        private_creator_ids = [
            cid for cid in creator_ids
            if self._is_user_private_account(cid, users_by_id.get(cid), priv)
        ]
        if private_creator_ids:
            if not viewer_id:
                return False
            for pcid in private_creator_ids:
                pc_friends = set((users_by_id.get(pcid) or {}).get("friendIds", []))
                if (viewer_id not in pc_friends) and (pcid not in viewer_friends):
                    return False

        if privacy == "PUBLIC":
            return True

        if not viewer_id:
            return False

        if privacy == "CLOSE_FRIENDS":
            cf = (author or {}).get("closeFriendsIds", [])
            if not cf:
                cf = priv.get(author_id, {}).get("closeFriendsIds", [])
            return viewer_id in cf

        if privacy == "PRIVATE":
            author_friends = set((author or {}).get("friendIds", []))
            return (viewer_id in author_friends) or (author_id in viewer_friends)

        return False

    def _normalize_post_record(self, body, existing=None):
        base = dict(existing or {})
        post_id = str(body.get("id") or base.get("id") or f"post_{self.now_ms()}").strip()
        raw_media_uris = body.get("mediaUris")
        if isinstance(raw_media_uris, list):
            media_uris = [str(u).strip() for u in raw_media_uris if str(u or "").strip()]
        else:
            media_uris = list(base.get("mediaUris") or [])
        single_media = body.get("mediaUri") if "mediaUri" in body else base.get("mediaUri")
        if single_media and str(single_media).strip() and str(single_media).strip() not in media_uris:
            media_uris.insert(0, str(single_media).strip())

        media_tags_raw = body.get("mediaTags")
        if isinstance(media_tags_raw, list):
            media_tags = self._normalize_media_tags(
                author_id=body.get("authorId", base.get("authorId", "")),
                raw_tags=media_tags_raw,
            )
        else:
            media_tags = list(base.get("mediaTags") or [])

        reshared_from_id = body.get("resharedFromPostId", base.get("resharedFromPostId"))
        if reshared_from_id is not None:
            reshared_from_id = str(reshared_from_id).strip() or None
        raw_reshare_attr = body.get("reshareAttribution") if "reshareAttribution" in body else base.get("reshareAttribution")
        reshare_attr = self._normalize_reshare_attribution(raw_reshare_attr)
        collaborators = list(base.get("collaborators") or body.get("collaborators") or [])
        pending_invites = list(base.get("pendingCollaborationInvites") or body.get("pendingCollaborationInvites") or [])
        liked_by = list(base.get("likedByUserIds") or body.get("likedByUserIds") or [])
        comments = list(base.get("comments") or body.get("comments") or [])

        return {
            "id": post_id,
            "authorId": body.get("authorId", base.get("authorId", "")),
            "authorName": body.get("authorName", base.get("authorName", "")),
            "authorUsername": str(body.get("authorUsername", base.get("authorUsername", ""))).lstrip("@"),
            "authorAvatarUri": body.get("authorAvatarUri", base.get("authorAvatarUri")),
            "type": body.get("type", base.get("type", "PHOTO")),
            "caption": body.get("caption", base.get("caption", "")),
            "hashtags": body.get("hashtags", base.get("hashtags", [])),
            "mentions": body.get("mentions", base.get("mentions", [])),
            "mediaUri": single_media or (media_uris[0] if media_uris else None),
            "mediaUris": media_uris,
            "mediaTags": media_tags,
            "resharedFromPostId": reshared_from_id,
            "reshareAttribution": reshare_attr,
            "thumbnailUri": body.get("thumbnailUri", base.get("thumbnailUri")),
            "videoDurationSeconds": int(body.get("videoDurationSeconds", base.get("videoDurationSeconds", 0)) or 0),
            "videoCropAspect": body.get("videoCropAspect", base.get("videoCropAspect")),
            "trimStartMs": int(body.get("trimStartMs", base.get("trimStartMs", 0)) or 0),
            "trimEndMs": int(body.get("trimEndMs", base.get("trimEndMs", 0)) or 0),
            "audioTrack": body.get("audioTrack", base.get("audioTrack")),
            "privacy": self.normalize_post_privacy(body.get("privacy", base.get("privacy"))),
            "collaborators": collaborators,
            "pendingCollaborationInvites": pending_invites,
            "likedByUserIds": liked_by,
            "likesCount": int(base.get("likesCount", body.get("likesCount", len(liked_by))) or 0),
            "comments": comments,
            "commentsCount": int(base.get("commentsCount", body.get("commentsCount", len(comments))) or 0),
            "sharesCount": int(base.get("sharesCount", body.get("sharesCount", 0)) or 0),
            "repostsCount": int(base.get("repostsCount", body.get("repostsCount", 0)) or 0),
            "savedByUserIds": list(base.get("savedByUserIds") or body.get("savedByUserIds") or []),
            "savesCount": int(base.get("savesCount", body.get("savesCount", 0)) or 0),
            "timestampMs": int(body.get("timestampMs") or base.get("timestampMs") or self.now_ms()),
        }

    def _normalize_reshare_attribution(self, raw_attr):
        if not isinstance(raw_attr, dict):
            return None
        orig_id = str(raw_attr.get("postId") or "").strip()
        orig_author_id = str(raw_attr.get("authorId") or "").strip()
        if not orig_id and not orig_author_id:
            return None
        return {
            "postId": orig_id,
            "authorId": orig_author_id,
            "authorName": str(raw_attr.get("authorName") or ""),
            "authorUsername": str(raw_attr.get("authorUsername") or "").lstrip("@"),
            "postType": str(raw_attr.get("postType") or "PHOTO").upper(),
            "captionPreview": str(raw_attr.get("captionPreview") or "")[:140],
            "mediaPreviewUri": raw_attr.get("mediaPreviewUri") or None,
        }

    def _normalize_media_tags(self, author_id, raw_tags, users_list=None, blocks_db=None, privacy_db=None):
        if not isinstance(raw_tags, list):
            return []
        users = users_list if users_list is not None else self.get_users_raw()
        blocks = blocks_db if blocks_db is not None else self._load_json(self.blocks_file, {})
        priv = privacy_db if privacy_db is not None else self._load_json(self.privacy_file, {})
        users_by_id = {str(u.get("id") or ""): u for u in users}
        now_ms = self.now_ms()
        dedup = {}
        order = []
        for item in raw_tags:
            if not isinstance(item, dict):
                continue
            uid = str(item.get("userId") or "").strip()
            if not uid or uid == author_id:
                continue
            target_u = users_by_id.get(uid)
            if not target_u or uid.lower().startswith("guest_") or bool(target_u.get("isGuest", False)):
                continue
            if author_id and self._is_blocked_or_restricted_between(author_id, uid, blocks_db=blocks, privacy_db=priv):
                continue
            try:
                m_idx = max(0, int(item.get("mediaIndex", 0) or 0))
            except Exception:
                m_idx = 0
            x_raw = item.get("xFraction")
            y_raw = item.get("yFraction")
            x_val = None
            y_val = None
            if x_raw is not None and y_raw is not None:
                try:
                    x_f = float(x_raw)
                    y_f = float(y_raw)
                    x_val = round(min(0.95, max(0.05, x_f)), 4)
                    y_val = round(min(0.95, max(0.05, y_f)), 4)
                except Exception:
                    x_val, y_val = None, None
            key = uid
            tag_rec = {
                "userId": uid,
                "username": str(target_u.get("username") or item.get("username") or "").lstrip("@"),
                "name": str(target_u.get("name") or item.get("name") or ""),
                "avatarUri": target_u.get("avatarUrl") or item.get("avatarUri") or None,
                "isVerified": bool(target_u.get("isVerified", False)),
                "hasVipStar": bool(target_u.get("isVip", False)),
                "mediaIndex": m_idx,
                "xFraction": x_val,
                "yFraction": y_val,
                "taggedByUserId": str(item.get("taggedByUserId") or author_id or ""),
                "createdAtMs": int(item.get("createdAtMs") or now_ms),
            }
            if key not in dedup:
                order.append(key)
                dedup[key] = tag_rec
        return [dedup[k] for k in order]

    def _push_tag_notifications(self, post_obj, tagger_id, new_tags, users_list=None, blocks_db=None, privacy_db=None):
        if not new_tags:
            return []
        users = users_list if users_list is not None else self.get_users_raw()
        blocks = blocks_db if blocks_db is not None else self._load_json(self.blocks_file, {})
        priv = privacy_db if privacy_db is not None else self._load_json(self.privacy_file, {})
        tagger = next((u for u in users if u.get("id") == tagger_id), None)
        tagger_name = (tagger or {}).get("name") or post_obj.get("authorName") or "Creator"
        tagger_username = str((tagger or {}).get("username") or post_obj.get("authorUsername") or "").lstrip("@")
        post_id = post_obj.get("id", "")
        ctype = str(post_obj.get("type") or "PHOTO").upper()
        if ctype == "STORY":
            notif_type = "TAG_STORY"
            format_label = "a story"
        elif ctype in ("REEL", "STAR_CLIP"):
            notif_type = "TAG_REEL"
            format_label = "a reel"
        else:
            notif_type = "TAG_POST"
            format_label = "a post"

        notifs = []
        notified_users = set()
        for tag in new_tags:
            uid = str(tag.get("userId") or "")
            if not uid or uid == tagger_id or uid in notified_users:
                continue
            if self._is_blocked_or_restricted_between(tagger_id, uid, blocks_db=blocks, privacy_db=priv):
                continue
            notified_users.add(uid)
            notif = self.push_notification(
                recipient_user_id=uid,
                title=f"Tagged in {format_label}",
                description=f"{tagger_name} tagged you in {format_label}. Tap to view or reshare.",
                notif_type=notif_type,
                target_id=post_id,
                extra={
                    "postId": post_id,
                    "actorId": tagger_id,
                    "actorName": tagger_name,
                    "actorUsername": tagger_username,
                    "contentType": ctype,
                    "taggedUserId": uid,
                    "canReshare": True,
                },
            )
            if notif:
                notifs.append(notif)
        return notifs

    def create_or_update_post(self, body):
        with self._lock:
            post_id = str(body.get("id") or f"post_{self.now_ms()}").strip()
            posts = self._load_json(self.posts_file, [])
            existing = next((p for p in posts if p.get("id") == post_id), None)
            old_tagged_ids = {t.get("userId") for t in ((existing or {}).get("mediaTags") or []) if isinstance(t, dict)}
            post_obj = self._normalize_post_record(body, existing=existing)
            posts = [p for p in posts if p.get("id") != post_id]
            posts.insert(0, post_obj)
            self._save_json(self.posts_file, posts)

            new_tags = [t for t in (post_obj.get("mediaTags") or []) if t.get("userId") not in old_tagged_ids]
            notifs = self._push_tag_notifications(post_obj, post_obj.get("authorId", ""), new_tags)
            return {"status": "ok", "post": post_obj, "notifications": notifs}

    def edit_post(self, caller_id, body):
        with self._lock:
            self._require_registered_non_guest(caller_id)
            post_id = str(body.get("postId") or body.get("id") or "").strip()
            if not post_id:
                raise PlatformEngineError("Missing postId.", status=400, code="MISSING_POST_ID")
            posts = self._load_json(self.posts_file, [])
            post_obj = next((p for p in posts if p.get("id") == post_id), None)
            if not post_obj:
                raise PlatformEngineError("Post not found.", status=404, code="NOT_FOUND")
            if post_obj.get("authorId") != caller_id:
                raise PlatformEngineError("Only the original creator can edit this post.", status=403, code="FORBIDDEN")
            if "caption" in body:
                post_obj["caption"] = str(body.get("caption") or "")
            if "hashtags" in body and isinstance(body.get("hashtags"), list):
                post_obj["hashtags"] = [str(h).strip() for h in body.get("hashtags") if str(h).strip()]
            if "mentions" in body and isinstance(body.get("mentions"), list):
                post_obj["mentions"] = [str(m).strip() for m in body.get("mentions") if str(m).strip()]
            if "privacy" in body:
                post_obj["privacy"] = self.normalize_post_privacy(body.get("privacy"))
            if "mediaUris" in body and isinstance(body.get("mediaUris"), list):
                clean_uris = [str(u).strip() for u in body.get("mediaUris") if str(u or "").strip()]
                post_obj["mediaUris"] = clean_uris
                post_obj["mediaUri"] = clean_uris[0] if clean_uris else post_obj.get("mediaUri")
            notifs = []
            if "mediaTags" in body and isinstance(body.get("mediaTags"), list):
                old_ids = {t.get("userId") for t in (post_obj.get("mediaTags") or []) if isinstance(t, dict)}
                normalized_tags = self._normalize_media_tags(caller_id, body.get("mediaTags"))
                post_obj["mediaTags"] = normalized_tags
                added_tags = [t for t in normalized_tags if t.get("userId") not in old_ids]
                notifs = self._push_tag_notifications(post_obj, caller_id, added_tags)
            post_obj["editedAtMs"] = self.now_ms()
            self._save_json(self.posts_file, posts)
            return {"status": "ok", "post": post_obj, "notifications": notifs}

    def delete_post(self, caller_id, post_id):
        with self._lock:
            posts = self._load_json(self.posts_file, [])
            post_obj = next((p for p in posts if p.get("id") == post_id), None)
            if not post_obj:
                raise PlatformEngineError("Post not found.", status=404, code="NOT_FOUND")
            users = self.get_users_raw()
            caller = next((u for u in users if u.get("id") == caller_id), None)
            is_owner_admin = bool(caller and (caller.get("isOwner") or caller.get("id") == OFFICIAL_OWNER_ID))
            if post_obj.get("authorId") != caller_id and not is_owner_admin:
                raise PlatformEngineError("Only the original creator can delete this post.", status=403, code="FORBIDDEN")
            posts = [p for p in posts if p.get("id") != post_id]
            self._save_json(self.posts_file, posts)

            collabs = self._load_json(self.collaborations_file, [])
            changed = False
            for c in collabs:
                if c.get("contentId") == post_id and c.get("status") == "PENDING":
                    c["status"] = "CANCELLED"
                    c["updatedAtMs"] = self.now_ms()
                    changed = True
            if changed:
                self._save_json(self.collaborations_file, collabs)
            return {"status": "ok", "deletedPostId": post_id}

    def _fan_out_engagement_notifications(self, post_obj, actor_user, notif_type, description, blocks_db=None, privacy_db=None):
        actor_id = actor_user.get("id", "")
        actor_name = actor_user.get("name") or actor_user.get("username") or "Creator"
        post_id = post_obj.get("id", "")
        creator_ids = self._post_all_creator_ids(post_obj)
        title_map = {
            "LIKE": "New Like",
            "COMMENT": "New Comment",
            "COMMENT_REPLY": "New Reply",
            "SHARE": "Post Shared",
            "REPOST": "Post Reposted",
        }
        notifs = []
        for recipient_id in creator_ids:
            if not recipient_id or recipient_id == actor_id:
                continue
            if self._is_blocked_or_restricted_between(recipient_id, actor_id, blocks_db=blocks_db, privacy_db=privacy_db):
                continue
            notif = self.push_notification(
                recipient_user_id=recipient_id,
                title=title_map.get(notif_type, "Post Activity"),
                description=description,
                notif_type=notif_type,
                target_id=post_id,
                extra={
                    "postId": post_id,
                    "actorId": actor_id,
                    "actorName": actor_name,
                    "actorUsername": str(actor_user.get("username") or "").lstrip("@"),
                },
            )
            if notif:
                notifs.append(notif)
        return notifs

    def engage_post(self, caller_id, body):
        with self._lock:
            users = self.get_users_raw()
            actor = self._require_registered_non_guest(caller_id, users=users, err_msg="Sign in with a creator account to interact.")
            post_id = str(body.get("postId") or "").strip()
            action = str(body.get("action") or "").strip().upper()
            if not post_id or not action:
                raise PlatformEngineError("postId and action are required.", status=400, code="INVALID_ENGAGEMENT")

            posts = self._load_json(self.posts_file, [])
            post_obj = next((p for p in posts if p.get("id") == post_id), None)
            target_file = self.posts_file
            container = posts
            if not post_obj:
                stories = self._load_json(self.stories_file, [])
                post_obj = next((s for s in stories if s.get("id") == post_id), None)
                if post_obj:
                    target_file = self.stories_file
                    container = stories
            if not post_obj:
                raise PlatformEngineError("Content not found.", status=404, code="NOT_FOUND")

            blocks_db = self._load_json(self.blocks_file, {})
            privacy_db = self._load_json(self.privacy_file, {})
            if not self.can_viewer_see_post(caller_id, post_obj, users_list=users, blocks_db=blocks_db, privacy_db=privacy_db):
                raise PlatformEngineError("You do not have permission to interact with this content.", status=403, code="FORBIDDEN")

            actor_name = actor.get("name") or actor.get("username") or "Someone"
            notifications = []
            now_ms = self.now_ms()
            preview = str(post_obj.get("caption") or "your post").strip()[:50]

            if action in ("LIKE", "TOGGLE_LIKE", "UNLIKE"):
                liked_by = list(post_obj.get("likedByUserIds") or [])
                should_like = (action == "LIKE") or (action == "TOGGLE_LIKE" and caller_id not in liked_by)
                if should_like:
                    if caller_id not in liked_by:
                        liked_by.append(caller_id)
                        post_obj["likesCount"] = max(int(post_obj.get("likesCount", 0) or 0) + 1, len(liked_by))
                        notifications = self._fan_out_engagement_notifications(
                            post_obj, actor, "LIKE",
                            f"{actor_name} liked \"{preview}\"",
                            blocks_db=blocks_db, privacy_db=privacy_db
                        )
                else:
                    if caller_id in liked_by:
                        liked_by.remove(caller_id)
                        post_obj["likesCount"] = max(0, int(post_obj.get("likesCount", 0) or 0) - 1)
                post_obj["likedByUserIds"] = liked_by

            elif action == "COMMENT":
                text = str(body.get("text") or "").strip()
                if not text:
                    raise PlatformEngineError("Comment text cannot be empty.", status=400, code="EMPTY_COMMENT")
                now_ist = datetime.fromtimestamp(now_ms / 1000.0, tz=IST_TZ)
                comment_obj = {
                    "id": str(body.get("commentId") or f"c_{now_ms}_{secrets.token_hex(3)}"),
                    "authorId": caller_id,
                    "authorName": actor_name,
                    "authorUsername": str(actor.get("username") or "").lstrip("@"),
                    "authorHasVipStar": bool(actor.get("isVip", False)),
                    "text": text[:1000],
                    "timestampMs": now_ms,
                    "timestampText": now_ist.strftime("%I:%M %p"),
                    "isPinned": False,
                    "replies": [],
                }
                comments = list(post_obj.get("comments") or [])
                comments.append(comment_obj)
                post_obj["comments"] = comments
                post_obj["commentsCount"] = int(post_obj.get("commentsCount", 0) or 0) + 1
                notifications = self._fan_out_engagement_notifications(
                    post_obj, actor, "COMMENT",
                    f"{actor_name} commented: \"{text[:80]}\"",
                    blocks_db=blocks_db, privacy_db=privacy_db
                )

            elif action == "REPLY":
                parent_id = str(body.get("commentId") or "").strip()
                text = str(body.get("text") or "").strip()
                if not parent_id or not text:
                    raise PlatformEngineError("commentId and reply text are required.", status=400, code="INVALID_REPLY")
                comments = list(post_obj.get("comments") or [])
                target_comment = next((c for c in comments if c.get("id") == parent_id), None)
                if not target_comment:
                    raise PlatformEngineError("Parent comment not found.", status=404, code="COMMENT_NOT_FOUND")
                now_ist = datetime.fromtimestamp(now_ms / 1000.0, tz=IST_TZ)
                reply_obj = {
                    "id": f"r_{now_ms}_{secrets.token_hex(3)}",
                    "authorId": caller_id,
                    "authorName": actor_name,
                    "authorUsername": str(actor.get("username") or "").lstrip("@"),
                    "text": text[:1000],
                    "timestampMs": now_ms,
                    "timestampText": now_ist.strftime("%I:%M %p"),
                }
                target_comment.setdefault("replies", []).append(reply_obj)
                post_obj["comments"] = comments
                post_obj["commentsCount"] = int(post_obj.get("commentsCount", 0) or 0) + 1
                notifications = self._fan_out_engagement_notifications(
                    post_obj, actor, "COMMENT_REPLY",
                    f"{actor_name} replied on \"{preview}\": \"{text[:70]}\"",
                    blocks_db=blocks_db, privacy_db=privacy_db
                )

            elif action in ("SHARE", "REPOST"):
                post_obj["sharesCount"] = int(post_obj.get("sharesCount", 0) or 0) + 1
                if action == "REPOST":
                    post_obj["repostsCount"] = int(post_obj.get("repostsCount", 0) or 0) + 1
                notifications = self._fan_out_engagement_notifications(
                    post_obj, actor, action,
                    f"{actor_name} {'reposted' if action == 'REPOST' else 'shared'} \"{preview}\"",
                    blocks_db=blocks_db, privacy_db=privacy_db
                )

            elif action == "SAVE":
                saved_by = list(post_obj.get("savedByUserIds") or [])
                if caller_id in saved_by:
                    saved_by.remove(caller_id)
                    post_obj["savesCount"] = max(0, int(post_obj.get("savesCount", 0) or 0) - 1)
                else:
                    saved_by.append(caller_id)
                    post_obj["savesCount"] = int(post_obj.get("savesCount", 0) or 0) + 1
                post_obj["savedByUserIds"] = saved_by

            elif action == "PIN_COMMENT":
                if caller_id not in self._post_all_creator_ids(post_obj):
                    raise PlatformEngineError("Only creators of this post can pin comments.", status=403, code="FORBIDDEN")
                cid = str(body.get("commentId") or "").strip()
                comments = list(post_obj.get("comments") or [])
                for c in comments:
                    c["isPinned"] = (c.get("id") == cid and not bool(c.get("isPinned", False)))
                post_obj["comments"] = comments
            else:
                raise PlatformEngineError(f"Unsupported engagement action '{action}'.", status=400, code="INVALID_ACTION")

            self._save_json(target_file, container)
            return {"status": "ok", "post": post_obj, "notifications": notifications}

    def search_creators(self, caller_id, query=""):
        users = self.get_users_raw()
        blocks = self._load_json(self.blocks_file, {})
        priv = self._load_json(self.privacy_file, {})
        q = str(query or "").strip().lstrip("@").lower()
        results = []
        for u in users:
            uid = str(u.get("id") or "")
            if not uid or uid == caller_id or uid.lower().startswith("guest_") or bool(u.get("isGuest", False)):
                continue
            if self._is_blocked_or_restricted_between(caller_id, uid, blocks_db=blocks, privacy_db=priv):
                continue
            uname = str(u.get("username") or "").lstrip("@").lower()
            dname = str(u.get("name") or "").lower()
            if not q or q in uname or q in dname:
                results.append(self._build_collaborator_summary(u) | {
                    "bio": str(u.get("bio") or ""),
                    "fansCount": int(u.get("fansCount") or 0),
                })
        return {"status": "ok", "creators": results[:40]}

    def _find_content_and_save_target(self, content_id, content_type=""):
        posts = self._load_json(self.posts_file, [])
        target = next((p for p in posts if p.get("id") == content_id), None)
        if target:
            return target, posts, self.posts_file
        stories = self._load_json(self.stories_file, [])
        target = next((s for s in stories if s.get("id") == content_id), None)
        if target:
            return target, stories, self.stories_file
        return None, None, None

    def invite_collaborator(self, caller_id, body):
        with self._lock:
            users = self.get_users_raw()
            inviter = self._require_registered_non_guest(
                caller_id, users=users, err_msg="Guest accounts cannot send collaboration invitations."
            )
            invited_id = str(body.get("invitedCreatorId") or "").strip()
            invited = self._require_registered_non_guest(
                invited_id, users=users, err_msg="Collaborator must be a registered non-guest creator."
            )
            if caller_id == invited_id:
                raise PlatformEngineError("You cannot invite yourself to collaborate.", status=400, code="SELF_INVITE")

            blocks = self._load_json(self.blocks_file, {})
            priv = self._load_json(self.privacy_file, {})
            if self._is_blocked_or_restricted_between(caller_id, invited_id, blocks_db=blocks, privacy_db=priv):
                raise PlatformEngineError("Collaboration blocked due to account block or restriction.", status=403, code="BLOCKED_USER")

            content_id = str(body.get("contentId") or "").strip()
            content_type = str(body.get("contentType") or "PHOTO").strip().upper()
            if not content_id:
                raise PlatformEngineError("contentId is required.", status=400, code="MISSING_CONTENT_ID")

            target, container, target_file = self._find_content_and_save_target(content_id, content_type)
            if not target and isinstance(body.get("post"), dict):
                snap = dict(body.get("post"))
                if not snap.get("id"):
                    snap["id"] = content_id
                if not snap.get("authorId"):
                    snap["authorId"] = caller_id
                if snap.get("authorId") != caller_id:
                    raise PlatformEngineError("Cannot invite collaborators on someone else's content.", status=403, code="FORBIDDEN")
                if content_type == "STORY":
                    stories = self._load_json(self.stories_file, [])
                    target = self._normalize_post_record(snap)
                    stories.insert(0, target)
                    self._save_json(self.stories_file, stories)
                    container, target_file = stories, self.stories_file
                else:
                    posts = self._load_json(self.posts_file, [])
                    target = self._normalize_post_record(snap)
                    posts.insert(0, target)
                    self._save_json(self.posts_file, posts)
                    container, target_file = posts, self.posts_file

            if not target:
                raise PlatformEngineError("Target post, reel, or story was not found.", status=404, code="CONTENT_NOT_FOUND")
            if target.get("authorId") != caller_id:
                raise PlatformEngineError("Only the original creator can invite collaborators.", status=403, code="FORBIDDEN")

            collabs = self._load_json(self.collaborations_file, [])
            dup = next(
                (
                    c for c in collabs
                    if c.get("contentId") == content_id
                    and c.get("invitedCreatorId") == invited_id
                    and c.get("status") in ("PENDING", "ACCEPTED")
                ),
                None,
            )
            if dup:
                raise PlatformEngineError("A collaboration invite or membership already exists for this creator and content.", status=409, code="DUPLICATE_INVITE")

            now_ms = self.now_ms()
            actual_type = str(target.get("type") or content_type or "PHOTO").upper()
            media_uris = target.get("mediaUris") or []
            preview_media = target.get("mediaUri") or (media_uris[0] if media_uris else None)
            caption_preview = str(target.get("caption") or "").strip()[:120]

            collab = {
                "id": str(body.get("collaborationId") or f"collab_{now_ms}_{secrets.token_hex(4)}"),
                "contentId": content_id,
                "contentType": actual_type,
                "originalCreatorId": caller_id,
                "originalCreatorName": inviter.get("name", ""),
                "originalCreatorUsername": str(inviter.get("username", "")).lstrip("@"),
                "originalCreatorAvatarUrl": str(inviter.get("avatarUrl") or ""),
                "invitedCreatorId": invited_id,
                "invitedCreatorName": invited.get("name", ""),
                "invitedCreatorUsername": str(invited.get("username", "")).lstrip("@"),
                "invitedCreatorAvatarUrl": str(invited.get("avatarUrl") or ""),
                "contentPreview": caption_preview,
                "contentMediaUri": preview_media,
                "postPrivacy": self.normalize_post_privacy(target.get("privacy")),
                "status": "PENDING",
                "createdAtMs": now_ms,
                "updatedAtMs": now_ms,
                "respondedAtMs": 0,
            }
            collabs.insert(0, collab)
            self._save_json(self.collaborations_file, collabs)

            pending_list = list(target.get("pendingCollaborationInvites") or [])
            if invited_id not in pending_list:
                pending_list.append(invited_id)
            target["pendingCollaborationInvites"] = pending_list
            self._save_json(target_file, container)

            format_label = "reel" if "REEL" in actual_type else ("story" if actual_type == "STORY" else "post")
            inviter_name = inviter.get("name") or f"@{collab['originalCreatorUsername']}"
            notif = self.push_notification(
                recipient_user_id=invited_id,
                title="Collaboration Invitation",
                description=f"{inviter_name} invited you to collaborate on a {format_label}.",
                notif_type="COLLAB_INVITE",
                target_id=content_id,
                extra={
                    "collaborationId": collab["id"],
                    "postId": content_id,
                    "actorId": caller_id,
                    "actorName": inviter_name,
                    "actorUsername": collab["originalCreatorUsername"],
                    "contentType": actual_type,
                    "contentPreview": caption_preview,
                },
            )
            return {"status": "ok", "collaboration": collab, "notification": notif}

    def respond_to_collaboration(self, caller_id, body):
        with self._lock:
            users = self.get_users_raw()
            responder = self._require_registered_non_guest(
                caller_id, users=users, err_msg="Registered account required to respond to collaboration invites."
            )
            collab_id = str(body.get("collaborationId") or "").strip()
            action = str(body.get("action") or "").strip().upper()
            if action not in ("ACCEPT", "DECLINE"):
                raise PlatformEngineError("Action must be ACCEPT or DECLINE.", status=400, code="INVALID_ACTION")

            collabs = self._load_json(self.collaborations_file, [])
            collab = next((c for c in collabs if c.get("id") == collab_id), None)
            if not collab:
                raise PlatformEngineError("Collaboration invitation not found.", status=404, code="COLLAB_NOT_FOUND")
            if collab.get("invitedCreatorId") != caller_id:
                raise PlatformEngineError("Only the invited creator can respond to this invitation.", status=403, code="FORBIDDEN")
            if collab.get("status") != "PENDING":
                raise PlatformEngineError(f"Invitation already {collab.get('status', 'handled').lower()}.", status=409, code="ALREADY_RESPONDED")

            orig_id = collab.get("originalCreatorId", "")
            blocks = self._load_json(self.blocks_file, {})
            priv = self._load_json(self.privacy_file, {})
            if action == "ACCEPT" and self._is_blocked_or_restricted_between(caller_id, orig_id, blocks_db=blocks, privacy_db=priv):
                raise PlatformEngineError("Cannot accept collaboration because one of the accounts has blocked or restricted the other.", status=403, code="BLOCKED_USER")

            target, container, target_file = self._find_content_and_save_target(collab.get("contentId", ""), collab.get("contentType", ""))
            if not target:
                raise PlatformEngineError("Collaborative content no longer exists.", status=404, code="CONTENT_NOT_FOUND")

            now_ms = self.now_ms()
            collab["status"] = "ACCEPTED" if action == "ACCEPT" else "DECLINED"
            collab["updatedAtMs"] = now_ms
            collab["respondedAtMs"] = now_ms
            self._save_json(self.collaborations_file, collabs)

            pending_list = [uid for uid in (target.get("pendingCollaborationInvites") or []) if uid != caller_id]
            target["pendingCollaborationInvites"] = pending_list

            responder_name = responder.get("name") or f"@{responder.get('username', caller_id)}"
            if action == "ACCEPT":
                col_list = list(target.get("collaborators") or [])
                if not any(isinstance(c, dict) and c.get("userId") == caller_id for c in col_list):
                    col_list.append(self._build_collaborator_summary(responder))
                target["collaborators"] = col_list
                self._save_json(target_file, container)

                notif = self.push_notification(
                    recipient_user_id=orig_id,
                    title="Collaboration Accepted",
                    description=f"{responder_name} accepted your collaboration invite.",
                    notif_type="COLLAB_ACCEPTED",
                    target_id=collab.get("contentId", ""),
                    extra={
                        "collaborationId": collab["id"],
                        "postId": collab.get("contentId", ""),
                        "actorId": caller_id,
                        "actorName": responder_name,
                        "actorUsername": str(responder.get("username") or "").lstrip("@"),
                    },
                )
            else:
                self._save_json(target_file, container)
                notif = self.push_notification(
                    recipient_user_id=orig_id,
                    title="Collaboration Declined",
                    description=f"{responder_name} declined your collaboration invite.",
                    notif_type="COLLAB_DECLINED",
                    target_id=collab.get("contentId", ""),
                    extra={
                        "collaborationId": collab["id"],
                        "postId": collab.get("contentId", ""),
                        "actorId": caller_id,
                        "actorName": responder_name,
                        "actorUsername": str(responder.get("username") or "").lstrip("@"),
                    },
                )

            return {"status": "ok", "collaboration": collab, "post": target, "notification": notif}

    def cancel_collaboration_invite(self, caller_id, body):
        with self._lock:
            self._require_registered_non_guest(caller_id)
            collab_id = str(body.get("collaborationId") or "").strip()
            collabs = self._load_json(self.collaborations_file, [])
            collab = next((c for c in collabs if c.get("id") == collab_id), None)
            if not collab:
                raise PlatformEngineError("Collaboration invitation not found.", status=404, code="COLLAB_NOT_FOUND")
            if collab.get("originalCreatorId") != caller_id:
                raise PlatformEngineError("Only the original creator can cancel this pending invitation.", status=403, code="FORBIDDEN")
            if collab.get("status") != "PENDING":
                raise PlatformEngineError("Only pending invitations can be cancelled.", status=409, code="NOT_PENDING")

            collab["status"] = "CANCELLED"
            collab["updatedAtMs"] = self.now_ms()
            self._save_json(self.collaborations_file, collabs)

            target, container, target_file = self._find_content_and_save_target(collab.get("contentId", ""))
            if target:
                inv_id = collab.get("invitedCreatorId")
                target["pendingCollaborationInvites"] = [uid for uid in (target.get("pendingCollaborationInvites") or []) if uid != inv_id]
                self._save_json(target_file, container)

            return {"status": "ok", "collaboration": collab}

    def leave_collaboration(self, caller_id, body):
        with self._lock:
            users = self.get_users_raw()
            leaver = self._require_registered_non_guest(caller_id, users=users)
            collab_id = str(body.get("collaborationId") or "").strip()
            content_id = str(body.get("contentId") or "").strip()
            collabs = self._load_json(self.collaborations_file, [])
            collab = next(
                (
                    c for c in collabs
                    if (c.get("id") == collab_id if collab_id else (c.get("contentId") == content_id and c.get("invitedCreatorId") == caller_id and c.get("status") == "ACCEPTED"))
                ),
                None,
            )
            if not collab:
                raise PlatformEngineError("Accepted collaboration not found.", status=404, code="COLLAB_NOT_FOUND")
            if collab.get("invitedCreatorId") != caller_id:
                raise PlatformEngineError("Only the co-creator can leave this collaboration.", status=403, code="FORBIDDEN")
            if collab.get("status") != "ACCEPTED":
                raise PlatformEngineError("You are not currently an active collaborator on this content.", status=409, code="NOT_ACCEPTED")

            collab["status"] = "LEFT"
            collab["updatedAtMs"] = self.now_ms()
            self._save_json(self.collaborations_file, collabs)

            target, container, target_file = self._find_content_and_save_target(collab.get("contentId", ""))
            if target:
                target["collaborators"] = [
                    c for c in (target.get("collaborators") or [])
                    if not (isinstance(c, dict) and c.get("userId") == caller_id)
                ]
                self._save_json(target_file, container)

            leaver_name = leaver.get("name") or f"@{leaver.get('username', caller_id)}"
            notif = self.push_notification(
                recipient_user_id=collab.get("originalCreatorId", ""),
                title="Collaborator Left",
                description=f"{leaver_name} left the collaboration on your post. Your original post remains intact.",
                notif_type="COLLAB_LEFT",
                target_id=collab.get("contentId", ""),
                extra={
                    "collaborationId": collab["id"],
                    "postId": collab.get("contentId", ""),
                    "actorId": caller_id,
                    "actorName": leaver_name,
                    "actorUsername": str(leaver.get("username") or "").lstrip("@"),
                },
            )
            return {"status": "ok", "collaboration": collab, "post": target, "notification": notif}

    def list_collaborations(self, caller_id, filter_bucket="ALL"):
        if not caller_id:
            return {"status": "ok", "collaborations": []}
        collabs = self._load_json(self.collaborations_file, [])
        mine = [
            c for c in collabs
            if c.get("originalCreatorId") == caller_id or c.get("invitedCreatorId") == caller_id
        ]
        bucket = str(filter_bucket or "ALL").strip().upper()
        if bucket == "RECEIVED":
            mine = [c for c in mine if c.get("invitedCreatorId") == caller_id]
        elif bucket == "SENT":
            mine = [c for c in mine if c.get("originalCreatorId") == caller_id]
        elif bucket in ("PENDING", "ACCEPTED", "DECLINED", "CANCELLED", "LEFT"):
            mine = [c for c in mine if c.get("status") == bucket]
        mine.sort(key=lambda c: int(c.get("updatedAtMs") or c.get("createdAtMs") or 0), reverse=True)
        return {"status": "ok", "collaborations": mine}

    def list_posts_for_viewer(self, viewer_id):
        posts = self._load_json(self.posts_file, [])
        users = self.get_users_raw()
        blocks_db = self._load_json(self.blocks_file, {})
        privacy_db = self._load_json(self.privacy_file, {})
        visible = [p for p in posts if self.can_viewer_see_post(viewer_id, p, users, blocks_db, privacy_db)]
        return {"status": "ok", "posts": visible}

    def get_post_for_viewer(self, post_id, viewer_id):
        posts = self._load_json(self.posts_file, [])
        post_obj = next((p for p in posts if p.get("id") == post_id), None)
        if not post_obj:
            raise PlatformEngineError("Post not found.", status=404, code="NOT_FOUND")
        if not self.can_viewer_see_post(viewer_id, post_obj):
            raise PlatformEngineError("You do not have permission to view this private post.", status=403, code="FORBIDDEN")
        return {"status": "ok", "post": post_obj}

    # ----------------- INSTANT PEOPLE TAGGING & RESHARE SYSTEM -----------------

    def update_post_tags(self, caller_id, body):
        with self._lock:
            users = self.get_users_raw()
            self._require_registered_non_guest(caller_id, users=users, err_msg="Sign in with a registered creator account to manage tags.")
            content_id = str(body.get("postId") or body.get("contentId") or "").strip()
            if not content_id:
                raise PlatformEngineError("postId is required.", status=400, code="MISSING_POST_ID")
            target, container, target_file = self._find_content_and_save_target(content_id)
            if not target:
                raise PlatformEngineError("Content not found.", status=404, code="NOT_FOUND")
            if target.get("authorId") != caller_id:
                raise PlatformEngineError("Only the original creator can edit tags on this content.", status=403, code="FORBIDDEN")

            blocks = self._load_json(self.blocks_file, {})
            priv = self._load_json(self.privacy_file, {})
            old_ids = {t.get("userId") for t in (target.get("mediaTags") or []) if isinstance(t, dict)}
            raw_tags = body.get("mediaTags")
            if not isinstance(raw_tags, list):
                raise PlatformEngineError("mediaTags array is required.", status=400, code="INVALID_TAGS")

            normalized = self._normalize_media_tags(caller_id, raw_tags, users_list=users, blocks_db=blocks, privacy_db=priv)
            target["mediaTags"] = normalized
            target["editedAtMs"] = self.now_ms()
            self._save_json(target_file, container)

            newly_added = [t for t in normalized if t.get("userId") not in old_ids]
            notifs = self._push_tag_notifications(target, caller_id, newly_added, users_list=users, blocks_db=blocks, privacy_db=priv)
            return {"status": "ok", "post": target, "notifications": notifs}

    def remove_self_tag(self, caller_id, body):
        with self._lock:
            users = self.get_users_raw()
            self._require_registered_non_guest(caller_id, users=users, err_msg="Registered account required to update tags.")
            content_id = str(body.get("postId") or body.get("contentId") or "").strip()
            if not content_id:
                raise PlatformEngineError("postId is required.", status=400, code="MISSING_POST_ID")
            target_user_id = str(body.get("targetUserId") or caller_id).strip()
            target, container, target_file = self._find_content_and_save_target(content_id)
            if not target:
                raise PlatformEngineError("Content not found.", status=404, code="NOT_FOUND")
            if caller_id != target_user_id and caller_id != target.get("authorId"):
                raise PlatformEngineError("You can only remove your own tag or tags on your own posts.", status=403, code="FORBIDDEN")

            before = list(target.get("mediaTags") or [])
            after = [t for t in before if not (isinstance(t, dict) and t.get("userId") == target_user_id)]
            target["mediaTags"] = after
            self._save_json(target_file, container)
            return {"status": "ok", "post": target, "removedUserId": target_user_id}

    def list_tagged_posts_for_viewer(self, target_user_id, viewer_id):
        if not target_user_id:
            return {"status": "ok", "posts": []}
        posts = self._load_json(self.posts_file, [])
        users = self.get_users_raw()
        blocks_db = self._load_json(self.blocks_file, {})
        privacy_db = self._load_json(self.privacy_file, {})
        if viewer_id and self._is_blocked_or_restricted_between(target_user_id, viewer_id, blocks_db=blocks_db, privacy_db=privacy_db):
            return {"status": "ok", "posts": []}
        tagged = [
            p for p in posts
            if any(isinstance(t, dict) and t.get("userId") == target_user_id for t in (p.get("mediaTags") or []))
            and self.can_viewer_see_post(viewer_id, p, users_list=users, blocks_db=blocks_db, privacy_db=privacy_db)
        ]
        return {"status": "ok", "posts": tagged}

    def reshare_content(self, caller_id, body):
        with self._lock:
            users = self.get_users_raw()
            actor = self._require_registered_non_guest(caller_id, users=users, err_msg="Sign in with a registered creator account to reshare.")
            source_id = str(body.get("sourcePostId") or body.get("postId") or "").strip()
            target_type = str(body.get("targetType") or "FEED").strip().upper()
            if target_type not in ("STORY", "FEED"):
                raise PlatformEngineError("targetType must be STORY or FEED.", status=400, code="INVALID_TARGET_TYPE")
            if not source_id:
                raise PlatformEngineError("sourcePostId is required.", status=400, code="MISSING_SOURCE_ID")

            source, source_container, source_file = self._find_content_and_save_target(source_id)
            if not source:
                raise PlatformEngineError("Original content to reshare was not found.", status=404, code="NOT_FOUND")

            blocks_db = self._load_json(self.blocks_file, {})
            privacy_db = self._load_json(self.privacy_file, {})
            if not self.can_viewer_see_post(caller_id, source, users_list=users, blocks_db=blocks_db, privacy_db=privacy_db):
                raise PlatformEngineError("You do not have permission to view or reshare this content.", status=403, code="FORBIDDEN")

            source_privacy = self.normalize_post_privacy(source.get("privacy"))
            source_is_private_story = (str(source.get("type") or "").upper() == "STORY" and source.get("storyAudience") == "PRIVATE")
            if source.get("authorId") != caller_id and (source_privacy in ("PRIVATE", "CLOSE_FRIENDS") or source_is_private_story):
                raise PlatformEngineError("Private or Close Friends content cannot be reshared publicly.", status=403, code="PRIVACY_RESTRICTED")

            now_ms = self.now_ms()
            src_media_uris = list(source.get("mediaUris") or [])
            src_primary_media = source.get("mediaUri") or (src_media_uris[0] if src_media_uris else None)
            reshare_attr = {
                "postId": source_id,
                "authorId": str(source.get("authorId") or ""),
                "authorName": str(source.get("authorName") or ""),
                "authorUsername": str(source.get("authorUsername") or "").lstrip("@"),
                "postType": str(source.get("type") or "PHOTO").upper(),
                "captionPreview": str(source.get("caption") or "")[:140],
                "mediaPreviewUri": source.get("thumbnailUri") or src_primary_media,
            }

            source["sharesCount"] = int(source.get("sharesCount", 0) or 0) + 1
            if target_type == "FEED":
                source["repostsCount"] = int(source.get("repostsCount", 0) or 0) + 1
            self._save_json(source_file, source_container)

            actor_username = str(actor.get("username") or "").lstrip("@")
            actor_name = str(actor.get("name") or actor_username)
            caption_override = str(body.get("caption") or "").strip()
            default_caption = f"Reshared from @{reshare_attr['authorUsername']}: {reshare_attr['captionPreview']}".strip()

            if target_type == "STORY":
                stories = self._load_json(self.stories_file, [])
                story_id = str(body.get("id") or f"story_reshare_{now_ms}_{secrets.token_hex(3)}")
                val_aud = story_aud = str(body.get("storyAudience") or "FANS_FRIENDS").strip().upper()
                if story_aud not in ("FANS_FRIENDS", "PUBLIC", "CLOSE_FRIENDS", "PRIVATE"):
                    story_aud = "FANS_FRIENDS"
                new_item = {
                    "id": story_id,
                    "authorId": caller_id,
                    "authorName": actor_name,
                    "authorUsername": actor_username,
                    "authorAvatarUri": actor.get("avatarUrl"),
                    "authorHasVipStar": bool(actor.get("isVip", False)),
                    "type": "STORY",
                    "caption": caption_override or default_caption,
                    "mediaUri": src_primary_media,
                    "mediaUris": src_media_uris,
                    "thumbnailUri": source.get("thumbnailUri"),
                    "audioTrack": source.get("audioTrack"),
                    "videoDurationSeconds": int(source.get("videoDurationSeconds") or 15),
                    "reachCount": 1,
                    "viewsCount": 0,
                    "likesCount": 0,
                    "commentsCount": 0,
                    "sharesCount": 0,
                    "savesCount": 0,
                    "collaborators": [],
                    "pendingCollaborationInvites": [],
                    "mediaTags": [],
                    "resharedFromPostId": source_id,
                    "reshareAttribution": reshare_attr,
                    "storyAudience": story_aud,
                    "storyTextOverlays": [],
                    "storyMusicVolume": 1.0,
                    "storyOriginalAudioVolume": 1.0,
                    "isStoryOriginalMuted": False,
                    "storyViewers": [],
                    "timestampMs": now_ms,
                    "timestampText": "Just now",
                    "storyExpiresAtMs": now_ms + 24 * 3600 * 1000,
                }
                stories.insert(0, new_item)
                self._save_json(self.stories_file, stories)
            else:
                posts = self._load_json(self.posts_file, [])
                feed_id = str(body.get("id") or f"post_reshare_{now_ms}_{secrets.token_hex(3)}")
                feed_privacy = self.normalize_post_privacy(body.get("privacy", "PUBLIC"))
                new_item = self._normalize_post_record({
                    "id": feed_id,
                    "authorId": caller_id,
                    "authorName": actor_name,
                    "authorUsername": actor_username,
                    "authorAvatarUri": actor.get("avatarUrl"),
                    "type": source.get("type") if source.get("type") in ("PHOTO", "VIDEO", "REEL", "STAR_CLIP") else "PHOTO",
                    "caption": caption_override or default_caption,
                    "mediaUri": src_primary_media,
                    "mediaUris": src_media_uris,
                    "thumbnailUri": source.get("thumbnailUri"),
                    "videoDurationSeconds": int(source.get("videoDurationSeconds") or 0),
                    "audioTrack": source.get("audioTrack"),
                    "privacy": feed_privacy,
                    "resharedFromPostId": source_id,
                    "reshareAttribution": reshare_attr,
                    "timestampMs": now_ms,
                })
                posts.insert(0, new_item)
                self._save_json(self.posts_file, posts)

            notif = None
            orig_author_id = str(source.get("authorId") or "")
            if orig_author_id and orig_author_id != caller_id and not self._is_blocked_or_restricted_between(orig_author_id, caller_id, blocks_db=blocks_db, privacy_db=privacy_db):
                dest_label = "their Story" if target_type == "STORY" else "their Feed"
                notif = self.push_notification(
                    recipient_user_id=orig_author_id,
                    title="Tagged Content Reshared",
                    description=f"{actor_name} reshared your post to {dest_label}.",
                    notif_type="TAG_RESHARE",
                    target_id=new_item["id"],
                    extra={
                        "postId": new_item["id"],
                        "sourcePostId": source_id,
                        "actorId": caller_id,
                        "actorName": actor_name,
                        "actorUsername": actor_username,
                        "targetType": target_type,
                    },
                )
            return {"status": "ok", "post": new_item, "sourcePost": source, "notification": notif}

    # ----------------- GROUP CHATS & SHARED POSTS -----------------

    def create_group(self, body, caller_id):
        with self._lock:
            creator_id = (caller_id or body.get("creatorId") or "").strip()
            name = str(body.get("name", "")).strip()
            if not creator_id or not name:
                raise PlatformEngineError("Group name and creatorId are required.", status=400, code="INVALID_GROUP")
            raw_members = list(body.get("memberIds") or [])
            if creator_id not in raw_members:
                raw_members.insert(0, creator_id)
            member_ids = []
            for m in raw_members:
                ms = str(m).strip()
                if ms and ms not in member_ids:
                    member_ids.append(ms)

            now_ms = self.now_ms()
            group_id = str(body.get("id") or f"grp_{now_ms}_{secrets.token_hex(4)}")
            group = {
                "id": group_id,
                "name": name[:80],
                "avatarUrl": str(body.get("avatarUrl") or "").strip(),
                "creatorId": creator_id,
                "adminIds": [creator_id],
                "memberIds": member_ids,
                "lastMessage": "Group created",
                "lastMessageTimestampMs": now_ms,
                "createdAtMs": now_ms,
                "unreadCounts": {m: 0 for m in member_ids},
            }
            groups = self._load_json(self.groups_file, [])
            groups = [g for g in groups if g.get("id") != group_id]
            groups.insert(0, group)
            self._save_json(self.groups_file, groups)
            return {"status": "ok", "group": group}

    def list_groups(self, user_id):
        if not user_id:
            return {"status": "ok", "groups": []}
        groups = self._load_json(self.groups_file, [])
        mine = [g for g in groups if user_id in g.get("memberIds", [])]
        mine.sort(key=lambda g: g.get("lastMessageTimestampMs", 0), reverse=True)
        return {"status": "ok", "groups": mine}

    def _require_group_and_member(self, group_id, caller_id, require_admin=False):
        groups = self._load_json(self.groups_file, [])
        grp = next((g for g in groups if g.get("id") == group_id), None)
        if not grp:
            raise PlatformEngineError("Group not found.", status=404, code="GROUP_NOT_FOUND")
        if not caller_id or caller_id not in grp.get("memberIds", []):
            raise PlatformEngineError("You are not a member of this group.", status=403, code="FORBIDDEN")
        if require_admin:
            admins = set(grp.get("adminIds") or [grp.get("creatorId")])
            if caller_id not in admins:
                raise PlatformEngineError("Only group admins can perform this action.", status=403, code="ADMIN_REQUIRED")
        return groups, grp

    def update_group(self, group_id, body, caller_id):
        with self._lock:
            groups, grp = self._require_group_and_member(group_id, caller_id, require_admin=False)
            if "name" in body and str(body.get("name", "")).strip():
                grp["name"] = str(body.get("name")).strip()[:80]
            if "avatarUrl" in body:
                grp["avatarUrl"] = str(body.get("avatarUrl") or "").strip()
            self._save_json(self.groups_file, groups)
            return {"status": "ok", "group": grp}

    def add_group_member(self, group_id, caller_id, target_user_id):
        with self._lock:
            groups, grp = self._require_group_and_member(group_id, caller_id, require_admin=True)
            tid = str(target_user_id or "").strip()
            if not tid:
                raise PlatformEngineError("Missing targetUserId.", status=400, code="INVALID_MEMBER")
            members = grp.setdefault("memberIds", [])
            if tid not in members:
                members.append(tid)
                grp.setdefault("unreadCounts", {})[tid] = 0
                self._save_json(self.groups_file, groups)
            return {"status": "ok", "group": grp}

    def remove_group_member(self, group_id, caller_id, target_user_id):
        with self._lock:
            groups, grp = self._require_group_and_member(group_id, caller_id, require_admin=True)
            tid = str(target_user_id or "").strip()
            if tid == grp.get("creatorId") and caller_id != tid:
                raise PlatformEngineError("Cannot remove group creator.", status=403, code="FORBIDDEN")
            grp["memberIds"] = [m for m in grp.get("memberIds", []) if m != tid]
            grp["adminIds"] = [a for a in grp.get("adminIds", []) if a != tid]
            self._save_json(self.groups_file, groups)
            return {"status": "ok", "group": grp}

    def leave_group(self, group_id, caller_id):
        with self._lock:
            groups, grp = self._require_group_and_member(group_id, caller_id, require_admin=False)
            grp["memberIds"] = [m for m in grp.get("memberIds", []) if m != caller_id]
            grp["adminIds"] = [a for a in grp.get("adminIds", []) if a != caller_id]
            if not grp["adminIds"] and grp["memberIds"]:
                grp["adminIds"] = [grp["memberIds"][0]]
            self._save_json(self.groups_file, groups)
            return {"status": "ok", "group": grp}

    def send_group_message(self, body, caller_id):
        with self._lock:
            group_id = str(body.get("groupId", "")).strip()
            sender_id = (caller_id or body.get("senderId") or "").strip()
            groups, grp = self._require_group_and_member(group_id, sender_id, require_admin=False)

            text = str(body.get("text", "")).strip()
            media_url = body.get("mediaUrl")
            media_type = body.get("mediaType")
            shared_post_id = body.get("sharedPostId")
            if not text and not media_url and not shared_post_id:
                raise PlatformEngineError("Group message content cannot be empty.", status=400, code="EMPTY_MESSAGE")

            if shared_post_id:
                posts = self._load_json(self.posts_file, [])
                post_obj = next((p for p in posts if p.get("id") == shared_post_id), None)
                if post_obj and not self.can_viewer_see_post(sender_id, post_obj):
                    raise PlatformEngineError("Cannot share a post you cannot access.", status=403, code="FORBIDDEN")

            now_ms = self.now_ms()
            now_ist = datetime.fromtimestamp(now_ms / 1000.0, tz=IST_TZ)
            msg_id = str(body.get("id") or f"gmsg_{now_ms}_{secrets.token_hex(4)}")
            users = self.get_users_raw()
            sender_obj = next((u for u in users if u.get("id") == sender_id), None)
            sender_name = str(body.get("senderName") or (sender_obj or {}).get("name") or "Member")

            msg_record = {
                "id": msg_id,
                "groupId": group_id,
                "senderId": sender_id,
                "senderName": sender_name,
                "text": text,
                "mediaUrl": media_url,
                "mediaType": media_type,
                "sharedPostId": shared_post_id,
                "timestampText": now_ist.strftime("%I:%M %p"),
                "timestampMs": now_ms,
                "status": "DELIVERED",
                "readBy": [sender_id],
            }
            all_msgs = self._load_json(self.group_messages_file, [])
            if not any(m.get("id") == msg_id for m in all_msgs):
                all_msgs.append(msg_record)
            self._save_json(self.group_messages_file, all_msgs)

            preview = text or ("Shared a post" if shared_post_id else ("Shared a video" if media_type == "VIDEO" else "Shared a photo"))
            grp["lastMessage"] = f"{sender_name}: {preview}"
            grp["lastMessageTimestampMs"] = now_ms
            unreads = grp.setdefault("unreadCounts", {})
            for m in grp.get("memberIds", []):
                if m == sender_id:
                    unreads[m] = 0
                else:
                    unreads[m] = int(unreads.get(m, 0)) + 1
            self._save_json(self.groups_file, groups)
            return {"status": "ok", "message": msg_record, "group": grp, "recipientMemberIds": [m for m in grp.get("memberIds", []) if m != sender_id]}

    def list_group_messages(self, group_id, caller_id):
        _, _ = self._require_group_and_member(group_id, caller_id, require_admin=False)
        all_msgs = self._load_json(self.group_messages_file, [])
        thread = [m for m in all_msgs if m.get("groupId") == group_id]
        thread.sort(key=lambda m: m.get("timestampMs", 0))
        return {"status": "ok", "messages": thread}

    def mark_group_read(self, group_id, caller_id):
        with self._lock:
            groups, grp = self._require_group_and_member(group_id, caller_id, require_admin=False)
            grp.setdefault("unreadCounts", {})[caller_id] = 0
            self._save_json(self.groups_file, groups)
            all_msgs = self._load_json(self.group_messages_file, [])
            changed = False
            for m in all_msgs:
                if m.get("groupId") == group_id:
                    rb = m.setdefault("readBy", [])
                    if caller_id not in rb:
                        rb.append(caller_id)
                        changed = True
            if changed:
                self._save_json(self.group_messages_file, all_msgs)
            return {"status": "ok", "groupId": group_id}

    # ----------------- NOTIFICATIONS -----------------

    def push_notification(self, recipient_user_id, title, description, notif_type="SYSTEM", target_id="", extra=None):
        with self._lock:
            if not recipient_user_id:
                return None
            now_ms = self.now_ms()
            now_ist = datetime.fromtimestamp(now_ms / 1000.0, tz=IST_TZ)
            item = {
                "id": f"notif_{now_ms}_{secrets.token_hex(4)}",
                "recipientUserId": recipient_user_id,
                "title": title,
                "description": description,
                "type": notif_type,
                "targetId": target_id,
                "timestampMs": now_ms,
                "timestampText": now_ist.strftime("%d %b %Y, %I:%M %p IST"),
                "isRead": False,
            }
            if isinstance(extra, dict):
                for ek, ev in extra.items():
                    if ek not in item and ev is not None:
                        item[ek] = ev
            notifs = self._load_json(self.notifications_file, [])
            notifs.insert(0, item)
            if len(notifs) > 3000:
                notifs = notifs[:3000]
            self._save_json(self.notifications_file, notifs)
            return item

    def list_notifications(self, user_id):
        notifs = self._load_json(self.notifications_file, [])
        mine = [n for n in notifs if n.get("recipientUserId") == user_id]
        return {"status": "ok", "notifications": mine}

    def mark_notifications_read(self, user_id, notification_ids=None):
        with self._lock:
            notifs = self._load_json(self.notifications_file, [])
            target_set = set(notification_ids or [])
            changed = False
            for n in notifs:
                if n.get("recipientUserId") == user_id:
                    if not target_set or n.get("id") in target_set:
                        if not n.get("isRead"):
                            n["isRead"] = True
                            changed = True
            if changed:
                self._save_json(self.notifications_file, notifs)
            return {"status": "ok"}

    # ----------------- GOOGLE SEARCH GROUNDING HELPERS -----------------

    @staticmethod
    def extract_grounding_metadata(candidate):
        """
        Extracts deduplicated, sanitized HTTP/HTTPS citations and web search queries
        from Gemini groundingMetadata. Marks is_grounded=True ONLY when genuine
        webSearchQueries or valid HTTP/HTTPS groundingChunks exist.
        """
        if not isinstance(candidate, dict):
            return [], [], False
        grounding = candidate.get("groundingMetadata") or {}
        if not isinstance(grounding, dict):
            return [], [], False

        queries = []
        seen_q = set()
        for q in grounding.get("webSearchQueries") or []:
            qs = str(q or "").strip()
            if qs and qs.lower() not in seen_q:
                seen_q.add(qs.lower())
                queries.append(qs)
            if len(queries) >= 6:
                break

        sources = []
        seen_urls = set()
        for chunk in grounding.get("groundingChunks") or []:
            if not isinstance(chunk, dict):
                continue
            web = chunk.get("web") or {}
            if not isinstance(web, dict):
                continue
            raw_url = str(web.get("uri") or "").strip()
            lower_url = raw_url.lower()
            if not (lower_url.startswith("https://") or lower_url.startswith("http://")):
                continue
            norm_key = raw_url.rstrip("/").lower()
            if norm_key in seen_urls:
                continue
            seen_urls.add(norm_key)
            raw_title = str(web.get("title") or "").strip()
            if not raw_title:
                try:
                    from urllib.parse import urlparse
                    raw_title = (urlparse(raw_url).netloc or "").removeprefix("www.")
                except Exception:
                    raw_title = ""
            title = raw_title or "Web Source"
            sources.append({"title": title[:120], "url": raw_url})
            if len(sources) >= 8:
                break

        is_grounded = bool(sources or queries)
        return sources, queries, is_grounded

    def _call_gemini_with_search(self, payload, timeout=12):
        """
        Executes Gemini with Google Search grounding enabled, then falls back cleanly
        to non-grounded generation if the search tool call returns empty/rate-limited.
        Returns (candidate_dict_or_none, text, sources, queries, is_grounded).
        """
        if not self.gemini_fn:
            return None, "", [], [], False

        g_payload = dict(payload)
        g_payload["tools"] = [{"googleSearch": {}}]
        res_data, _ = self.gemini_fn(g_payload, timeout=timeout)
        if not res_data or not res_data.get("candidates"):
            res_data, _ = self.gemini_fn(payload, timeout=timeout)

        if not res_data or not res_data.get("candidates"):
            return None, "", [], [], False

        cand = res_data["candidates"][0]
        parts = cand.get("content", {}).get("parts", [])
        text = "\n".join(str(p.get("text") or "") for p in parts if isinstance(p, dict)).strip()
        sources, queries, is_grounded = self.extract_grounding_metadata(cand)
        return cand, text, sources, queries, is_grounded

    def discover_web_summary(self, query, caller_id="", username=""):
        clean_q = str(query or "").strip()
        if len(clean_q) < 2:
            raise PlatformEngineError("Search query must be at least 2 characters.", status=400, code="INVALID_QUERY")
        if not self.gemini_fn:
            return {
                "status": "unavailable",
                "query": clean_q,
                "summary": "",
                "isGrounded": False,
                "searchQueries": [],
                "sources": [],
                "message": "Live web search is not configured on the server.",
            }

        sys_inst = (
            "You are AKASH SOCIAL Discover Search Assistant. Provide an accurate, concise "
            "2 to 3 sentence factual web summary for the user's search query using Google Search. "
            "Focus on up-to-date context, facts, or creator/trend background. Use plain readable prose "
            "without markdown headers or excessive bullet lists."
        )
        payload = {
            "contents": [{"role": "user", "parts": [{"text": f"Summarize current, verified web info for: {clean_q}"}]}],
            "systemInstruction": {"parts": [{"text": sys_inst}]},
            "generationConfig": {"temperature": 0.35, "maxOutputTokens": 400},
        }
        cand, text, sources, queries, is_grounded = self._call_gemini_with_search(payload, timeout=14)
        if not cand or not text:
            return {
                "status": "unavailable",
                "query": clean_q,
                "summary": "",
                "isGrounded": False,
                "searchQueries": [],
                "sources": [],
                "message": "Web insights temporarily unavailable. Showing in-app social results.",
            }

        if caller_id:
            try:
                self.log_ai_activity(
                    user_id=caller_id,
                    username=username,
                    source="DISCOVER_SEARCH",
                    prompt_text=clean_q,
                    response_text=text,
                    is_grounded=is_grounded,
                )
            except Exception:
                pass

        return {
            "status": "ok",
            "query": clean_q,
            "summary": text[:900],
            "isGrounded": is_grounded,
            "searchQueries": queries,
            "sources": sources,
        }

    def creator_search_assist(self, mode, topic, draft_caption="", post_type="POST", caller_id="", username=""):
        clean_mode = str(mode or "HASHTAGS").strip().upper()
        if clean_mode not in {"HASHTAGS", "CAPTION_FACT_CHECK", "REEL_SCRIPT", "STUDIO_BOOST"}:
            clean_mode = "HASHTAGS"
        clean_topic = str(topic or draft_caption or "").strip()
        if not clean_topic:
            raise PlatformEngineError("Please enter a topic or draft caption first.", status=400, code="EMPTY_TOPIC")
        if not self.gemini_fn:
            return {
                "status": "unavailable",
                "mode": clean_mode,
                "suggestedText": "",
                "hashtags": [],
                "isGrounded": False,
                "searchQueries": [],
                "sources": [],
                "message": "Live Google Search creator assist is not configured on the server.",
            }

        if clean_mode == "HASHTAGS":
            instruction = (
                "You are AKASH SOCIAL Creator Growth Assistant. Using Google Search for current trends on this topic, "
                "suggest 6-8 relevant hashtags and a crisp 1-2 line engaging social caption tailored for an Indian creator audience. "
                "Output clean JSON with keys: suggestedText (string caption), hashtags (array of #strings)."
            )
        elif clean_mode == "CAPTION_FACT_CHECK":
            instruction = (
                "You are AKASH SOCIAL Fact-Check & Caption Polisher. Verify any real-world facts, dates, names, or stats in the draft "
                "via Google Search, then return an accurate, punchy rewritten caption and up to 5 fitting hashtags. "
                "Output clean JSON with keys: suggestedText (string caption), hashtags (array of #strings)."
            )
        elif clean_mode == "STUDIO_BOOST":
            instruction = (
                "You are AKASH AI Studio Creative Research Assistant. Use Google Search to enrich this creative prompt with authentic "
                "visual, cultural, architectural, or musical details without fabricating facts. "
                "Output clean JSON with keys: suggestedText (enriched prompt string under 80 words), hashtags (array of up to 4 style keywords)."
            )
        else:
            instruction = (
                "You are AKASH SOCIAL Reel Script Assistant. Research the topic with Google Search for fresh hooks and accurate facts, "
                "then write a snappy 3-beat vertical Reel script (Hook -> Value -> CTA) under 100 words plus 5 hashtags. "
                "Output clean JSON with keys: suggestedText (script string), hashtags (array of #strings)."
            )

        user_prompt = f"Format: {post_type}\nTopic/Prompt: {clean_topic}\nExisting draft: {draft_caption}"
        payload = {
            "contents": [{"role": "user", "parts": [{"text": user_prompt}]}],
            "systemInstruction": {"parts": [{"text": instruction}]},
            "generationConfig": {"temperature": 0.5, "maxOutputTokens": 650},
        }
        cand, raw_text, sources, queries, is_grounded = self._call_gemini_with_search(payload, timeout=15)
        if not cand or not raw_text:
            return {
                "status": "unavailable",
                "mode": clean_mode,
                "suggestedText": "",
                "hashtags": [],
                "isGrounded": False,
                "searchQueries": [],
                "sources": [],
                "message": "Creator Search Assist is temporarily unavailable.",
            }

        suggested_text = raw_text
        hashtags = []
        cleaned = raw_text
        if cleaned.startswith("```"):
            cleaned = cleaned.strip("`").strip()
            if cleaned.lower().startswith("json"):
                cleaned = cleaned[4:].strip()
        try:
            parsed = json.loads(cleaned)
            if isinstance(parsed, dict):
                suggested_text = str(parsed.get("suggestedText") or raw_text).strip()
                raw_tags = parsed.get("hashtags") or []
                if isinstance(raw_tags, list):
                    for t in raw_tags:
                        ts = str(t or "").strip()
                        if ts:
                            if clean_mode != "STUDIO_BOOST" and not ts.startswith("#"):
                                ts = "#" + ts.lstrip("#").replace(" ", "")
                            if ts not in hashtags:
                                hashtags.append(ts)
        except Exception:
            pass

        if caller_id:
            try:
                self.log_ai_activity(
                    user_id=caller_id,
                    username=username,
                    source="STUDIO_BOOST" if clean_mode == "STUDIO_BOOST" else "CREATOR_ASSIST",
                    prompt_text=f"[{clean_mode}] {clean_topic}",
                    response_text=suggested_text,
                    is_grounded=is_grounded,
                )
            except Exception:
                pass

        return {
            "status": "ok",
            "mode": clean_mode,
            "suggestedText": suggested_text[:1000],
            "hashtags": hashtags[:10],
            "isGrounded": is_grounded,
            "searchQueries": queries,
            "sources": sources,
        }

    # ----------------- FEEDBACK + AI FEEDBACK ASSISTANT -----------------

    def _generate_ai_feedback_response(self, category, title, message):
        fallback = {
            "category": category or "GENERAL",
            "summary": f"Received feedback regarding '{title[:80]}'.",
            "helpfulReply": (
                "Thank you for sharing this feedback with AKASH SOCIAL. "
                "Your report has been logged for review by our team. "
                "Note: this is an automated AI triage reply and does not confirm a timeline or roadmap commitment."
            ),
            "followUpQuestion": "Could you share which screen or steps led to this so our review team can inspect it faster?",
            "isAiGenerated": True,
            "aiAssistantBadge": "AI Assistant Response",
            "isGrounded": False,
            "searchQueries": [],
            "sources": [],
        }
        if not self.gemini_fn:
            return fallback

        sys_inst = (
            "You are the AKASH SOCIAL AI Feedback Assistant. "
            "Your job is ONLY to summarize the user's feedback, classify it cleanly into one of "
            "[BUG, FEATURE, ACCOUNT, PRIVACY, PERFORMANCE, GENERAL], provide a concise helpful acknowledgement "
            "(using Google Search when verified Android/device troubleshooting steps are relevant), "
            "and optionally ask 1 short clarifying question. "
            "CRITICAL RULES: NEVER promise feature delivery, ETAs, roadmap commitments, or that a request has been approved by the Owner. "
            "Respond strictly as compact JSON with keys: category, summary, helpfulReply, followUpQuestion."
        )
        prompt_text = f"Category hint: {category}\nTitle: {title}\nDetails: {message}"
        payload = {
            "contents": [{"role": "user", "parts": [{"text": prompt_text}]}],
            "systemInstruction": {"parts": [{"text": sys_inst}]},
            "generationConfig": {"temperature": 0.4, "maxOutputTokens": 500},
        }
        try:
            cand, raw_text, sources, queries, is_grounded = self._call_gemini_with_search(payload, timeout=12)
            if cand and raw_text:
                cleaned = raw_text
                if cleaned.startswith("```"):
                    cleaned = cleaned.strip("`")
                    if cleaned.startswith("json"):
                        cleaned = cleaned[4:].strip()
                parsed = json.loads(cleaned)
                return {
                    "category": str(parsed.get("category") or category or "GENERAL").upper()[:32],
                    "summary": str(parsed.get("summary") or fallback["summary"])[:320],
                    "helpfulReply": str(parsed.get("helpfulReply") or fallback["helpfulReply"])[:600],
                    "followUpQuestion": str(parsed.get("followUpQuestion") or "")[:240],
                    "isAiGenerated": True,
                    "aiAssistantBadge": "AI Assistant Response",
                    "isGrounded": is_grounded,
                    "searchQueries": queries,
                    "sources": sources,
                }
        except Exception:
            pass
        return fallback

    def submit_feedback(self, body, caller_id):
        uid = (caller_id or body.get("userId") or "").strip()
        if not uid:
            raise PlatformEngineError("Missing userId.", status=400, code="MISSING_USER_ID")
        title = str(body.get("title", "")).strip()
        message = str(body.get("message", "")).strip()
        category = str(body.get("category", "GENERAL")).strip().upper()
        if not title or not message:
            raise PlatformEngineError("Feedback title and message are required.", status=400, code="INVALID_FEEDBACK")

        ai_reply = self._generate_ai_feedback_response(category, title, message)
        with self._lock:
            now_ms = self.now_ms()
            now_ist = datetime.fromtimestamp(now_ms / 1000.0, tz=IST_TZ)
            users = self.get_users_raw()
            u_obj = next((u for u in users if u.get("id") == uid), None)
            ticket = {
                "id": f"fb_{now_ms}_{secrets.token_hex(4)}",
                "userId": uid,
                "username": str(body.get("username") or (u_obj or {}).get("username") or uid).lstrip("@"),
                "displayName": str(body.get("displayName") or (u_obj or {}).get("name") or "Creator"),
                "category": ai_reply.get("category", category),
                "title": title[:160],
                "message": message[:2000],
                "appVersion": str(body.get("appVersion", "2.0")),
                "deviceInfo": str(body.get("deviceInfo", "Android"))[:120],
                "status": "submitted",
                "aiReply": ai_reply,
                "ownerReply": "",
                "reviewedBy": "",
                "createdAtMs": now_ms,
                "updatedAtMs": now_ms,
                "createdAtText": now_ist.strftime("%d %b %Y, %I:%M %p IST"),
            }
            tickets = self._load_json(self.feedback_file, [])
            tickets.insert(0, ticket)
            self._save_json(self.feedback_file, tickets)

        try:
            self.log_ai_activity(
                user_id=uid,
                username=ticket["username"],
                source="AI_FEEDBACK",
                prompt_text=f"[{title}] {message}",
                response_text=ai_reply.get("helpfulReply", ""),
                is_grounded=bool(ai_reply.get("isGrounded", False)),
            )
        except PlatformEngineError:
            pass
        return {"status": "ok", "feedback": ticket}

    def list_my_feedback(self, user_id):
        tickets = self._load_json(self.feedback_file, [])
        mine = [t for t in tickets if t.get("userId") == user_id]
        mine.sort(key=lambda t: t.get("createdAtMs", 0), reverse=True)
        return {"status": "ok", "feedbackList": mine}

    def list_all_feedback(self):
        tickets = self._load_json(self.feedback_file, [])
        tickets.sort(key=lambda t: t.get("updatedAtMs", t.get("createdAtMs", 0)), reverse=True)
        return {"status": "ok", "feedbackList": tickets}

    def update_feedback(self, feedback_id, body, owner_id):
        with self._lock:
            tickets = self._load_json(self.feedback_file, [])
            ticket = next((t for t in tickets if t.get("id") == feedback_id), None)
            if not ticket:
                raise PlatformEngineError("Feedback ticket not found.", status=404, code="NOT_FOUND")
            new_status = str(body.get("status", ticket.get("status", "submitted"))).strip().lower()
            if new_status not in VALID_FEEDBACK_STATUSES:
                raise PlatformEngineError(
                    f"Invalid status '{new_status}'. Allowed: {', '.join(VALID_FEEDBACK_STATUSES)}",
                    status=400,
                    code="INVALID_STATUS",
                )
            owner_reply = str(body.get("ownerReply", ticket.get("ownerReply", ""))).strip()
            ticket["status"] = new_status
            ticket["ownerReply"] = owner_reply[:1500]
            ticket["reviewedBy"] = owner_id
            ticket["updatedAtMs"] = self.now_ms()
            self._save_json(self.feedback_file, tickets)

        status_label = new_status.replace("_", " ").title()
        notif_desc = f"Your feedback \"{ticket.get('title', '')}\" was updated to {status_label}."
        if owner_reply:
            notif_desc += f" Owner reply: {owner_reply[:140]}"
        notif = self.push_notification(
            recipient_user_id=ticket.get("userId", ""),
            title="Feedback Status Updated",
            description=notif_desc,
            notif_type="FEEDBACK_UPDATE",
            target_id=feedback_id,
        )
        return {"status": "ok", "feedback": ticket, "notification": notif}

    # ----------------- PRIVACY-FIRST OWNER AI REVIEW -----------------

    def log_ai_activity(self, user_id, username="", source="AI_CHAT", prompt_text="", response_text="", is_grounded=False):
        clean_src = str(source or "AI_CHAT").strip().upper()
        if clean_src in FORBIDDEN_AI_SOURCES:
            raise PlatformEngineError(
                "Privacy boundary violation: Direct Messages and Group Chats are strictly isolated from AI Review.",
                status=403,
                code="ISOLATION_POLICY_VIOLATION",
            )
        if clean_src not in ALLOWED_AI_SOURCES:
            clean_src = "AI_CHAT"

        with self._lock:
            now_ms = self.now_ms()
            now_ist = datetime.fromtimestamp(now_ms / 1000.0, tz=IST_TZ)
            entry = {
                "id": f"aia_{now_ms}_{secrets.token_hex(4)}",
                "userId": str(user_id or "anonymous"),
                "username": str(username or "").lstrip("@"),
                "source": clean_src,
                "promptPreview": str(prompt_text or "").strip()[:280],
                "responsePreview": str(response_text or "").strip()[:360],
                "isGrounded": bool(is_grounded),
                "timestampMs": now_ms,
                "timestampText": now_ist.strftime("%d %b %Y, %I:%M %p IST"),
            }
            entries = self._load_json(self.ai_activity_file, [])
            entries.insert(0, entry)
            if len(entries) > 2000:
                entries = entries[:2000]
            self._save_json(self.ai_activity_file, entries)
            return {"status": "ok", "entry": entry}

    def list_ai_activity_for_owner(self, owner_id, filter_user_id=""):
        with self._lock:
            now_ms = self.now_ms()
            now_ist = datetime.fromtimestamp(now_ms / 1000.0, tz=IST_TZ)
            audit_logs = self._load_json(self.ai_audit_file, [])
            audit_logs.insert(0, {
                "id": f"audit_{now_ms}_{secrets.token_hex(3)}",
                "ownerId": owner_id,
                "action": "VIEW_AI_ACTIVITY",
                "filterUserId": filter_user_id or "ALL",
                "timestampMs": now_ms,
                "timestampText": now_ist.strftime("%d %b %Y, %I:%M %p IST"),
            })
            if len(audit_logs) > 500:
                audit_logs = audit_logs[:500]
            self._save_json(self.ai_audit_file, audit_logs)

            entries = self._load_json(self.ai_activity_file, [])
            entries = [e for e in entries if e.get("source") in ALLOWED_AI_SOURCES]
            if filter_user_id:
                fid = filter_user_id.strip().lower().lstrip("@")
                entries = [
                    e for e in entries
                    if e.get("userId", "").lower() == fid or e.get("username", "").lower() == fid
                ]
            return {
                "status": "ok",
                "privacyBoundaryNotice": (
                    "Strict Privacy Isolation Active: Owner AI Review logs ONLY AI Studio, AI Chat, and "
                    "AI Feedback Assistant interactions for safety/quality review. Private Direct Messages (DMs) "
                    "and Group Chats are completely isolated and never readable here. Every review is audit-logged."
                ),
                "entries": entries,
                "auditLogs": audit_logs[:30],
            }

    # ----------------- APP VERSION MANIFEST -----------------

    def get_app_version(self):
        default_manifest = {
            "status": "ok",
            "latestVersionName": "2.0",
            "latestVersionCode": 2,
            "minSupportedVersionCode": 1,
            "isMandatory": False,
            "updateEnabled": False,
            "hasPublishedUpdate": False,
            "releaseNotes": "AKASH SOCIAL v2.0 — Genuine real-time social networking, Reels, Stories, Group Chats & AI Studio.",
            "downloadUrl": "https://ais-pre-nbduqyjp2ctwlyv7a2wxcb-764182476745.asia-southeast1.run.app/AKASH_SOCIAL_RELEASE.apk",
            "publishedAtMs": 0,
        }
        stored = self._load_json(self.app_version_file, None)
        if not isinstance(stored, dict):
            return default_manifest
        merged = dict(default_manifest)
        merged.update(stored)
        return merged

    def publish_app_version(self, body, owner_id):
        with self._lock:
            current = self.get_app_version()
            enabled = bool(body.get("updateEnabled", current.get("updateEnabled", False)))
            updated = {
                "status": "ok",
                "latestVersionName": str(body.get("latestVersionName", current["latestVersionName"])).strip() or "2.0",
                "latestVersionCode": int(body.get("latestVersionCode", current["latestVersionCode"])),
                "minSupportedVersionCode": int(body.get("minSupportedVersionCode", current["minSupportedVersionCode"])),
                "isMandatory": bool(body.get("isMandatory", False)),
                "updateEnabled": enabled,
                "hasPublishedUpdate": bool(body.get("hasPublishedUpdate", enabled)),
                "releaseNotes": str(body.get("releaseNotes", current["releaseNotes"])).strip(),
                "downloadUrl": str(body.get("downloadUrl", current["downloadUrl"])).strip(),
                "publishedBy": owner_id,
                "publishedAtMs": self.now_ms(),
            }
            self._save_json(self.app_version_file, updated)
            return updated
