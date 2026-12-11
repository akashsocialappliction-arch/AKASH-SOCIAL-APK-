#!/usr/bin/env python3
"""
AKASH SOCIAL — Sponsored Ads, Multi-Campaign Rotation, Reward Verification & Analytics Engine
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
from urllib.parse import urlparse

IST_TZ = timezone(timedelta(hours=5, minutes=30))
TIMEZONE_NAME = "Asia/Kolkata"

VALID_CATEGORIES = [
    "Food & Dining",
    "Apparel & Fashion",
    "Technology",
    "Education",
    "Fitness & Wellness",
    "Entertainment",
    "Local Business",
    "Lifestyle",
    "Home & Living",
    "Travel & Hospitality",
]

PROHIBITED_CATEGORY_KEYWORDS = {
    "gambling",
    "betting",
    "casino",
    "poker",
    "lottery",
    "adult",
    "18+",
    "nsfw",
    "porn",
    "phishing",
    "scam",
    "fraud",
    "crypto_scam",
    "weapons",
    "firearms",
    "drugs",
    "narcotics",
    "tobacco",
    "vape",
    "malware",
    "deceptive",
}

OFFICIAL_OWNER_ID = "user_akash_dev"
TOKEN_TTL_MS = 12 * 3600 * 1000  # 12 hours


class AdsEngineError(Exception):
    def __init__(self, message, status=400, code="BAD_REQUEST"):
        super().__init__(message)
        self.message = message
        self.status = status
        self.code = code


class SponsoredAdsEngine:
    def __init__(self, db_dir, now_ms_fn=None):
        self.db_dir = db_dir
        os.makedirs(self.db_dir, exist_ok=True)
        self._now_ms_fn = now_ms_fn or (lambda: int(time.time() * 1000))
        self._lock = threading.RLock()

        self.campaigns_file = os.path.join(self.db_dir, "ad_campaigns_db.json")
        self.sessions_file = os.path.join(self.db_dir, "ad_sessions_db.json")
        self.transactions_file = os.path.join(self.db_dir, "ad_transactions_db.json")
        self.wallets_file = os.path.join(self.db_dir, "ad_wallets_db.json")
        self.analytics_file = os.path.join(self.db_dir, "ad_analytics_events_db.json")
        self.rotation_file = os.path.join(self.db_dir, "ad_rotation_state_db.json")
        self.admin_auth_file = os.path.join(self.db_dir, "admin_auth_db.json")

    def now_ms(self):
        return int(self._now_ms_fn())

    def _ist_date_str(self, ts_ms=None):
        ms = self.now_ms() if ts_ms is None else int(ts_ms)
        dt = datetime.fromtimestamp(ms / 1000.0, tz=IST_TZ)
        return dt.strftime("%Y-%m-%d")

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

    # ----------------- OWNER AUTH & RBAC -----------------

    def _get_or_init_token_secret(self):
        env_secret = os.environ.get("OWNER_TOKEN_KEY", "").strip()
        if env_secret:
            return env_secret
        auth_db = self._load_json(self.admin_auth_file, {})
        token_secret = auth_db.get("tokenSecret", "")
        if not token_secret:
            token_secret = secrets.token_hex(32)
            auth_db["tokenSecret"] = token_secret
            if "ownerUserId" not in auth_db:
                auth_db["ownerUserId"] = OFFICIAL_OWNER_ID
            self._save_json(self.admin_auth_file, auth_db)
        return token_secret

    def _hash_passkey(self, passkey, salt_hex):
        derived = hashlib.pbkdf2_hmac(
            "sha256",
            passkey.encode("utf-8"),
            bytes.fromhex(salt_hex),
            120_000,
        )
        return derived.hex()

    def _is_user_owner(self, user_id, users_list):
        if not user_id or user_id != OFFICIAL_OWNER_ID:
            return False
        user_rec = next((u for u in (users_list or []) if u.get("id") == user_id), None)
        if user_rec is None:
            return False
        role = str(user_rec.get("role", "")).upper()
        # Default built-in owner record may not have explicit "role" field unless saved; check isOwner or id == OFFICIAL_OWNER_ID
        if role and role != "OWNER":
            return False
        if "isOwner" in user_rec and not bool(user_rec.get("isOwner")):
            return False
        return True

    def get_owner_auth_status(self):
        with self._lock:
            env_secret = os.environ.get("OWNER_ADMIN_SECRET", "").strip()
            env_recovery = os.environ.get("OWNER_RECOVERY_SECRET", "").strip()
            auth_db = self._load_json(self.admin_auth_file, {})
            has_hash = bool(auth_db.get("passwordHash")) and bool(auth_db.get("passwordSalt"))
            configured = bool(env_secret) or has_hash
            return {
                "ownerUserId": OFFICIAL_OWNER_ID,
                "isConfigured": configured,
                "requiresSetup": not configured,
                "hasPasswordHash": has_hash,
                "hasEnvAdminSecret": bool(env_secret),
                "hasRecoverySecret": bool(env_recovery),
                "recoveryMethod": "ENV_RECOVERY_SECRET" if env_recovery else "SERVER_CLI_OR_AUTHENTICATED_SESSION",
                "updatedAtMs": int(auth_db.get("updatedAtMs") or auth_db.get("createdAtMs") or 0),
            }

    def setup_owner_passkey(self, user_id, passkey, users_list, confirm_passkey=None):
        with self._lock:
            if not self._is_user_owner(user_id, users_list):
                raise AdsEngineError("Only the verified Owner account can initialize Owner security.", status=403, code="FORBIDDEN")
            status = self.get_owner_auth_status()
            if status["isConfigured"]:
                raise AdsEngineError("Owner password is already configured.", status=403, code="ALREADY_CONFIGURED")
            clean = (passkey or "").strip()
            if len(clean) < 6:
                raise AdsEngineError("Owner password must be at least 6 characters.", status=400, code="INVALID_PASSKEY")
            if confirm_passkey is not None and clean != str(confirm_passkey).strip():
                raise AdsEngineError("Passwords do not match.", status=400, code="PASSKEY_MISMATCH")

            now = self.now_ms()
            salt_hex = secrets.token_hex(16)
            pw_hash = self._hash_passkey(clean, salt_hex)
            token_secret = self._get_or_init_token_secret()
            auth_db = self._load_json(self.admin_auth_file, {})
            auth_db.update({
                "ownerUserId": OFFICIAL_OWNER_ID,
                "passwordSalt": salt_hex,
                "passwordHash": pw_hash,
                "tokenSecret": token_secret,
                "createdAtMs": now,
                "updatedAtMs": now,
            })
            self._save_json(self.admin_auth_file, auth_db)
            token, expires_at = self._issue_owner_token(user_id, token_secret)
            return {
                "status": "ok",
                "token": token,
                "expiresAtMs": expires_at,
                "ownerUserId": user_id,
            }

    def login_owner(self, user_id, passkey, users_list):
        with self._lock:
            if not self._is_user_owner(user_id, users_list):
                raise AdsEngineError("Forbidden: Owner role required.", status=403, code="FORBIDDEN")

            clean = (passkey or "").strip()
            if not clean:
                raise AdsEngineError("Owner password is required.", status=400, code="INVALID_PASSKEY")

            env_secret = os.environ.get("OWNER_ADMIN_SECRET", "").strip()
            auth_db = self._load_json(self.admin_auth_file, {})
            pw_hash = auth_db.get("passwordHash", "")
            pw_salt = auth_db.get("passwordSalt", "")

            verified = False
            if env_secret:
                verified = hmac.compare_digest(clean, env_secret)
            elif pw_hash and pw_salt:
                candidate = self._hash_passkey(clean, pw_salt)
                verified = hmac.compare_digest(candidate, pw_hash)
            else:
                raise AdsEngineError("Owner password is not configured yet. Complete manual Owner setup.", status=428, code="SETUP_REQUIRED")

            if not verified:
                raise AdsEngineError("Incorrect Owner password.", status=401, code="UNAUTHORIZED")

            token_secret = self._get_or_init_token_secret()
            token, expires_at = self._issue_owner_token(user_id, token_secret)
            return {
                "status": "ok",
                "token": token,
                "expiresAtMs": expires_at,
                "ownerUserId": user_id,
            }

    def reset_owner_passkey(self, user_id, recovery_secret, users_list, headers=None):
        """
        Authorized-only Owner password removal so the Owner can manually choose a new password.
        Requires either:
          1) Deployment-level OWNER_RECOVERY_SECRET verified in constant time on the server, OR
          2) A valid active Owner Bearer session token verified via require_owner_auth.
        Never generates or assigns a replacement password; never creates a public bypass.
        """
        with self._lock:
            if not self._is_user_owner(user_id, users_list):
                raise AdsEngineError("Forbidden: Only the verified Owner account can reset Owner security.", status=403, code="FORBIDDEN")

            env_admin = os.environ.get("OWNER_ADMIN_SECRET", "").strip()
            if env_admin:
                raise AdsEngineError(
                    "OWNER_ADMIN_SECRET is currently enforced via server environment variables. Update or unset OWNER_ADMIN_SECRET in your deployment environment.",
                    status=409,
                    code="ENV_SECRET_ACTIVE",
                )

            env_recovery = os.environ.get("OWNER_RECOVERY_SECRET", "").strip()
            provided_recovery = str(recovery_secret or "").strip()

            authorized = False
            if env_recovery and provided_recovery:
                if hmac.compare_digest(provided_recovery, env_recovery):
                    authorized = True
                else:
                    raise AdsEngineError("Invalid Owner recovery key.", status=401, code="INVALID_RECOVERY_SECRET")

            if not authorized and headers:
                try:
                    authed_sub = self.require_owner_auth(headers, users_list)
                    if authed_sub == OFFICIAL_OWNER_ID:
                        authorized = True
                except AdsEngineError:
                    authorized = False

            if not authorized:
                if not env_recovery:
                    raise AdsEngineError(
                        "Server recovery key (OWNER_RECOVERY_SECRET) is not configured. Set OWNER_RECOVERY_SECRET in server environment variables or run 'python3 app/sponsored_ads_engine.py --reset-owner-password --db-dir app' on the deployment host.",
                        status=403,
                        code="RECOVERY_SECRET_NOT_CONFIGURED",
                    )
                raise AdsEngineError("Valid Owner recovery key or authenticated Owner session is required.", status=401, code="UNAUTHORIZED")

            auth_db = self._load_json(self.admin_auth_file, {})
            new_token_secret = secrets.token_hex(32)
            cleaned_db = {
                "ownerUserId": OFFICIAL_OWNER_ID,
                "tokenSecret": new_token_secret,
                "lastResetAtMs": self.now_ms(),
            }
            self._save_json(self.admin_auth_file, cleaned_db)
            return {
                "status": "ok",
                "ownerUserId": OFFICIAL_OWNER_ID,
                "isConfigured": False,
                "requiresSetup": True,
                "message": "Existing Owner password cleared. Complete manual password setup.",
            }

    def change_owner_passkey(self, user_id, headers, current_passkey, new_passkey, confirm_passkey, users_list):
        """
        Authenticated Owner password change inside the unlocked Owner Control Panel.
        """
        with self._lock:
            authed_sub = self.require_owner_auth(headers, users_list)
            if authed_sub != user_id or not self._is_user_owner(user_id, users_list):
                raise AdsEngineError("Forbidden: Verified Owner session required.", status=403, code="FORBIDDEN")

            env_admin = os.environ.get("OWNER_ADMIN_SECRET", "").strip()
            if env_admin:
                raise AdsEngineError(
                    "OWNER_ADMIN_SECRET is managed by server environment variables.",
                    status=409,
                    code="ENV_SECRET_ACTIVE",
                )

            auth_db = self._load_json(self.admin_auth_file, {})
            pw_hash = auth_db.get("passwordHash", "")
            pw_salt = auth_db.get("passwordSalt", "")
            if not pw_hash or not pw_salt:
                raise AdsEngineError("Owner password is not set yet. Use manual setup.", status=428, code="SETUP_REQUIRED")

            clean_cur = str(current_passkey or "").strip()
            if not clean_cur or not hmac.compare_digest(self._hash_passkey(clean_cur, pw_salt), pw_hash):
                raise AdsEngineError("Current Owner password is incorrect.", status=401, code="UNAUTHORIZED")

            clean_new = str(new_passkey or "").strip()
            clean_confirm = str(confirm_passkey or "").strip()
            if len(clean_new) < 6:
                raise AdsEngineError("New Owner password must be at least 6 characters.", status=400, code="INVALID_PASSKEY")
            if clean_new != clean_confirm:
                raise AdsEngineError("New passwords do not match.", status=400, code="PASSKEY_MISMATCH")
            if clean_new == clean_cur:
                raise AdsEngineError("New password must differ from current password.", status=400, code="SAME_PASSWORD")

            now = self.now_ms()
            new_salt = secrets.token_hex(16)
            new_hash = self._hash_passkey(clean_new, new_salt)
            new_token_secret = secrets.token_hex(32)
            updated_db = {
                "ownerUserId": OFFICIAL_OWNER_ID,
                "passwordSalt": new_salt,
                "passwordHash": new_hash,
                "tokenSecret": new_token_secret,
                "createdAtMs": int(auth_db.get("createdAtMs") or now),
                "updatedAtMs": now,
            }
            self._save_json(self.admin_auth_file, updated_db)
            token, expires_at = self._issue_owner_token(user_id, new_token_secret)
            return {
                "status": "ok",
                "token": token,
                "expiresAtMs": expires_at,
                "ownerUserId": user_id,
                "message": "Owner password updated securely.",
            }

    def clear_owner_password_cli(self):
        """
        Deployment host administrative reset CLI helper. Removes stored passwordHash/salt and rotates
        tokenSecret so the verified Owner can manually choose a new password via Setup UI.
        Preserves all users, posts, ads, wallets, and messages.
        """
        with self._lock:
            new_token_secret = secrets.token_hex(32)
            cleaned_db = {
                "ownerUserId": OFFICIAL_OWNER_ID,
                "tokenSecret": new_token_secret,
                "lastResetAtMs": self.now_ms(),
            }
            self._save_json(self.admin_auth_file, cleaned_db)
            return cleaned_db

    def _issue_owner_token(self, user_id, token_secret):
        now = self.now_ms()
        exp = now + TOKEN_TTL_MS
        payload = {
            "sub": user_id,
            "role": "OWNER",
            "iat": now,
            "exp": exp,
            "jti": secrets.token_hex(8),
        }
        payload_b64 = base64.urlsafe_b64encode(json.dumps(payload, separators=(",", ":")).encode("utf-8")).decode("ascii").rstrip("=")
        sig = hmac.new(token_secret.encode("utf-8"), payload_b64.encode("ascii"), hashlib.sha256).hexdigest()
        return f"{payload_b64}.{sig}", exp

    def require_owner_auth(self, headers, users_list):
        auth_header = ""
        x_user_id = ""
        for k, v in (headers or {}).items():
            kl = k.lower()
            if kl == "authorization":
                auth_header = str(v).strip()
            elif kl == "x-user-id":
                x_user_id = str(v).strip()

        if not auth_header.startswith("Bearer "):
            raise AdsEngineError("Authentication required for Owner controls.", status=401, code="UNAUTHORIZED")

        token = auth_header[7:].strip()
        if "." not in token:
            raise AdsEngineError("Invalid Owner session token.", status=401, code="INVALID_TOKEN")

        payload_b64, sig = token.split(".", 1)
        token_secret = self._get_or_init_token_secret()
        expected_sig = hmac.new(token_secret.encode("utf-8"), payload_b64.encode("ascii"), hashlib.sha256).hexdigest()
        if not hmac.compare_digest(sig, expected_sig):
            raise AdsEngineError("Invalid or tampered Owner token.", status=403, code="FORBIDDEN")

        try:
            padded = payload_b64 + "=" * (-len(payload_b64) % 4)
            payload = json.loads(base64.urlsafe_b64decode(padded.encode("ascii")).decode("utf-8"))
        except Exception:
            raise AdsEngineError("Malformed Owner token.", status=401, code="INVALID_TOKEN")

        if int(payload.get("exp", 0)) < self.now_ms():
            raise AdsEngineError("Owner session expired. Please unlock again.", status=401, code="TOKEN_EXPIRED")

        sub = payload.get("sub", "")
        if payload.get("role") != "OWNER" or not self._is_user_owner(sub, users_list):
            raise AdsEngineError("Forbidden: Owner privileges required.", status=403, code="FORBIDDEN")

        if x_user_id and x_user_id != sub:
            raise AdsEngineError("User identity mismatch.", status=403, code="FORBIDDEN")

        return sub

    # ----------------- VALIDATION HELPERS -----------------

    def _validate_media_url(self, url, required=False, field_name="mediaUrl"):
        clean = (url or "").strip()
        if not clean:
            if required:
                raise AdsEngineError(f"{field_name} is required.", status=400, code="VALIDATION_ERROR")
            return ""
        lowered = clean.lower()
        if lowered.startswith(("javascript:", "data:", "vbscript:", "file://")):
            raise AdsEngineError(f"Unsafe {field_name} scheme rejected.", status=400, code="UNSAFE_MEDIA_URL")
        if clean.startswith("/api/media/stream/"):
            return clean
        parsed = urlparse(clean)
        if parsed.scheme in ("http", "https") and parsed.path.startswith("/api/media/stream/"):
            return parsed.path
        raise AdsEngineError(
            f"{field_name} must point to a verified uploaded backend media asset (/api/media/stream/...).",
            status=400,
            code="INVALID_MEDIA_URL",
        )

    def _validate_category(self, category):
        clean = (category or "").strip()
        if not clean:
            raise AdsEngineError("Campaign category is required.", status=400, code="VALIDATION_ERROR")
        lowered = clean.lower()
        for bad in PROHIBITED_CATEGORY_KEYWORDS:
            if bad in lowered:
                raise AdsEngineError(f"Category '{clean}' is prohibited under platform advertising safety policy.", status=400, code="PROHIBITED_CATEGORY")
        return clean

    def compute_effective_status(self, campaign, now_ms=None):
        now = self.now_ms() if now_ms is None else int(now_ms)
        raw_status = str(campaign.get("status", "DRAFT")).upper()
        if raw_status in ("DRAFT", "PAUSED", "ENDED"):
            return raw_status
        if raw_status == "PUBLISHED":
            end_at = int(campaign.get("endAtMs", 0))
            if end_at > 0 and now > end_at:
                return "EXPIRED"
            rem = int(campaign.get("remainingBudget", 0))
            reward = int(campaign.get("rewardAmount", 0))
            if rem < reward or int(campaign.get("verifiedCompletionsCount", 0)) >= int(campaign.get("maxEligibleCompletions", 0)):
                return "BUDGET_EXHAUSTED"
            start_at = int(campaign.get("startAtMs", 0))
            if start_at > now:
                return "SCHEDULED"
            return "PUBLISHED"
        return raw_status

    def _validate_campaign_payload(self, body, existing=None):
        sponsor_name = str(body.get("sponsorName", existing.get("sponsorName", "") if existing else "")).strip()
        if not sponsor_name or len(sponsor_name) > 80:
            raise AdsEngineError("Sponsor/brand name is required (1-80 characters).", status=400, code="VALIDATION_ERROR")

        title = str(body.get("title", existing.get("title", "") if existing else "")).strip()
        if not title or len(title) > 100:
            raise AdsEngineError("Campaign title is required (1-100 characters).", status=400, code="VALIDATION_ERROR")

        description = str(body.get("description", existing.get("description", "") if existing else "")).strip()
        if not description or len(description) > 600:
            raise AdsEngineError("Campaign description is required (1-600 characters).", status=400, code="VALIDATION_ERROR")

        category = self._validate_category(body.get("category", existing.get("category", "Local Business") if existing else "Local Business"))

        video_url = self._validate_media_url(
            body.get("videoUrl", existing.get("videoUrl", "") if existing else ""),
            required=False,
            field_name="videoUrl",
        )
        thumb_url = self._validate_media_url(
            body.get("thumbnailUrl", existing.get("thumbnailUrl", "") if existing else ""),
            required=False,
            field_name="thumbnailUrl",
        )
        logo_url = self._validate_media_url(
            body.get("sponsorLogoUrl", existing.get("sponsorLogoUrl", "") if existing else ""),
            required=False,
            field_name="sponsorLogoUrl",
        )

        try:
            duration_sec = int(body.get("videoDurationSeconds", existing.get("videoDurationSeconds", 15) if existing else 15))
            reward_amount = int(body.get("rewardAmount", existing.get("rewardAmount", 0) if existing else 0))
            completion_pct = int(body.get("completionPercentRequired", existing.get("completionPercentRequired", 90) if existing else 90))
            min_watch_sec = int(body.get("minWatchSecondsRequired", existing.get("minWatchSecondsRequired", 0) if existing else 0))
            max_completions = int(body.get("maxEligibleCompletions", existing.get("maxEligibleCompletions", 0) if existing else 0))
            total_budget = int(body.get("totalBudget", existing.get("totalBudget", 0) if existing else 0))
            per_user_limit = int(body.get("perUserLimit", existing.get("perUserLimit", 1) if existing else 1))
            daily_freq_cap = int(body.get("dailyFrequencyCap", existing.get("dailyFrequencyCap", 1) if existing else 1))
            start_at_ms = int(body.get("startAtMs", existing.get("startAtMs", self.now_ms()) if existing else self.now_ms()))
            end_at_ms = int(body.get("endAtMs", existing.get("endAtMs", start_at_ms + 7 * 86400 * 1000) if existing else start_at_ms + 7 * 86400 * 1000))
        except (TypeError, ValueError):
            raise AdsEngineError("Numeric campaign fields must be valid integers.", status=400, code="VALIDATION_ERROR")

        if duration_sec < 3 or duration_sec > 600:
            raise AdsEngineError("Video duration must be between 3 and 600 seconds.", status=400, code="VALIDATION_ERROR")
        if reward_amount <= 0:
            raise AdsEngineError("Reward amount must be greater than 0.", status=400, code="VALIDATION_ERROR")
        if completion_pct < 50 or completion_pct > 100:
            raise AdsEngineError("Completion percentage must be between 50% and 100%.", status=400, code="VALIDATION_ERROR")
        if min_watch_sec <= 0:
            min_watch_sec = max(3, int(round(duration_sec * (completion_pct / 100.0))))
        if min_watch_sec > duration_sec:
            min_watch_sec = duration_sec
        if max_completions <= 0:
            raise AdsEngineError("Maximum eligible completions must be at least 1.", status=400, code="VALIDATION_ERROR")
        if total_budget < reward_amount:
            raise AdsEngineError("Total campaign budget must be at least the single reward amount.", status=400, code="VALIDATION_ERROR")
        if per_user_limit <= 0:
            raise AdsEngineError("Per-user participation limit must be at least 1.", status=400, code="VALIDATION_ERROR")
        if daily_freq_cap <= 0:
            raise AdsEngineError("Daily frequency cap must be at least 1.", status=400, code="VALIDATION_ERROR")
        if end_at_ms <= start_at_ms:
            raise AdsEngineError("Campaign end date must be after start date.", status=400, code="VALIDATION_ERROR")

        if existing:
            distributed = int(existing.get("totalDistributedRewards", 0))
            if total_budget < distributed:
                raise AdsEngineError(f"Total budget cannot be lower than already distributed rewards ({distributed}).", status=400, code="VALIDATION_ERROR")
            remaining_budget = total_budget - distributed
        else:
            remaining_budget = total_budget

        return {
            "sponsorName": sponsor_name,
            "sponsorLogoUrl": logo_url,
            "category": category,
            "title": title,
            "description": description,
            "thumbnailUrl": thumb_url,
            "videoUrl": video_url,
            "videoDurationSeconds": duration_sec,
            "startAtMs": start_at_ms,
            "endAtMs": end_at_ms,
            "rewardAmount": reward_amount,
            "completionPercentRequired": completion_pct,
            "minWatchSecondsRequired": min_watch_sec,
            "maxEligibleCompletions": max_completions,
            "totalBudget": total_budget,
            "remainingBudget": remaining_budget,
            "perUserLimit": per_user_limit,
            "dailyFrequencyCap": daily_freq_cap,
        }

    # ----------------- OWNER CAMPAIGN MANAGEMENT -----------------

    def list_campaigns_admin(self):
        with self._lock:
            campaigns = self._load_json(self.campaigns_file, [])
            now = self.now_ms()
            enriched = []
            for c in campaigns:
                copy_c = dict(c)
                copy_c["effectiveStatus"] = self.compute_effective_status(copy_c, now)
                enriched.append(copy_c)
            enriched.sort(key=lambda x: int(x.get("updatedAtMs", 0)), reverse=True)
            return enriched

    def create_campaign(self, body, owner_id):
        with self._lock:
            fields = self._validate_campaign_payload(body)
            publish_immediately = bool(body.get("publishImmediately", False))
            desired_status = str(body.get("status", "PUBLISHED" if publish_immediately else "DRAFT")).upper()
            if desired_status not in ("DRAFT", "PUBLISHED"):
                desired_status = "DRAFT"
            if desired_status == "PUBLISHED" and not fields["videoUrl"]:
                raise AdsEngineError("Cannot publish campaign without an uploaded advertisement video.", status=400, code="MISSING_AD_VIDEO")

            now = self.now_ms()
            camp_id = f"camp_{now}_{secrets.token_hex(3)}"
            campaign = {
                "id": camp_id,
                **fields,
                "status": desired_status,
                "createdBy": owner_id,
                "verifiedCompletionsCount": 0,
                "totalStartsCount": 0,
                "totalDistributedRewards": 0,
                "createdAtMs": now,
                "updatedAtMs": now,
                "publishedAtMs": now if desired_status == "PUBLISHED" else 0,
                "endedAtMs": 0,
            }
            campaigns = self._load_json(self.campaigns_file, [])
            campaigns.insert(0, campaign)
            self._save_json(self.campaigns_file, campaigns)
            res = dict(campaign)
            res["effectiveStatus"] = self.compute_effective_status(res, now)
            return res

    def update_campaign(self, campaign_id, body):
        with self._lock:
            campaigns = self._load_json(self.campaigns_file, [])
            idx = next((i for i, c in enumerate(campaigns) if c.get("id") == campaign_id), -1)
            if idx < 0:
                raise AdsEngineError("Campaign not found.", status=404, code="NOT_FOUND")
            existing = campaigns[idx]
            if existing.get("status") == "ENDED":
                raise AdsEngineError("Ended campaigns cannot be edited.", status=400, code="CAMPAIGN_ENDED")

            fields = self._validate_campaign_payload(body, existing=existing)
            if existing.get("status") == "PUBLISHED" and not fields["videoUrl"]:
                raise AdsEngineError("Published campaign requires an uploaded advertisement video.", status=400, code="MISSING_AD_VIDEO")

            now = self.now_ms()
            updated = dict(existing)
            updated.update(fields)
            updated["updatedAtMs"] = now
            campaigns[idx] = updated
            self._save_json(self.campaigns_file, campaigns)
            res = dict(updated)
            res["effectiveStatus"] = self.compute_effective_status(res, now)
            return res

    def change_campaign_status(self, campaign_id, action_or_status):
        with self._lock:
            campaigns = self._load_json(self.campaigns_file, [])
            idx = next((i for i, c in enumerate(campaigns) if c.get("id") == campaign_id), -1)
            if idx < 0:
                raise AdsEngineError("Campaign not found.", status=404, code="NOT_FOUND")

            camp = dict(campaigns[idx])
            cmd = str(action_or_status or "").upper().strip()
            action_map = {
                "PUBLISH": "PUBLISHED",
                "PUBLISHED": "PUBLISHED",
                "RESUME": "PUBLISHED",
                "PAUSE": "PAUSED",
                "PAUSED": "PAUSED",
                "END": "ENDED",
                "ENDED": "ENDED",
                "DRAFT": "DRAFT",
            }
            new_status = action_map.get(cmd)
            if not new_status:
                raise AdsEngineError("Unsupported campaign status transition.", status=400, code="INVALID_STATUS")
            if camp.get("status") == "ENDED" and new_status != "ENDED":
                raise AdsEngineError("Ended campaigns cannot be reopened.", status=400, code="CAMPAIGN_ENDED")
            if new_status == "PUBLISHED" and not camp.get("videoUrl"):
                raise AdsEngineError("Upload an advertisement video before publishing this campaign.", status=400, code="MISSING_AD_VIDEO")

            now = self.now_ms()
            camp["status"] = new_status
            camp["updatedAtMs"] = now
            if new_status == "PUBLISHED" and not camp.get("publishedAtMs"):
                camp["publishedAtMs"] = now
            if new_status == "ENDED":
                camp["endedAtMs"] = now

            campaigns[idx] = camp
            self._save_json(self.campaigns_file, campaigns)
            res = dict(camp)
            res["effectiveStatus"] = self.compute_effective_status(res, now)
            return res

    # ----------------- MULTI-CAMPAIGN ROTATION -----------------

    def _user_campaign_completion_counts(self, user_id, campaign_id, now_ms):
        txns = self._load_json(self.transactions_file, [])
        today_ist = self._ist_date_str(now_ms)
        total_user_count = 0
        today_user_count = 0
        for t in txns:
            if t.get("userId") == user_id and t.get("campaignId") == campaign_id and t.get("status") == "CREDITED":
                total_user_count += 1
                if t.get("dateKeyIST") == today_ist:
                    today_user_count += 1
        return total_user_count, today_user_count

    def _check_campaign_eligibility_for_user(self, camp, user_id, now_ms):
        if camp.get("status") != "PUBLISHED":
            return False, "NOT_PUBLISHED", 0, 0
        if not camp.get("videoUrl"):
            return False, "NO_VIDEO", 0, 0
        start_at = int(camp.get("startAtMs", 0))
        end_at = int(camp.get("endAtMs", 0))
        if now_ms < start_at:
            return False, "NOT_STARTED", 0, 0
        if now_ms > end_at:
            return False, "CAMPAIGN_EXPIRED", 0, 0
        reward = int(camp.get("rewardAmount", 0))
        rem_budget = int(camp.get("remainingBudget", 0))
        if rem_budget < reward:
            return False, "BUDGET_EXHAUSTED", 0, 0
        if int(camp.get("verifiedCompletionsCount", 0)) >= int(camp.get("maxEligibleCompletions", 0)):
            return False, "MAX_COMPLETIONS_REACHED", 0, 0

        total_done, today_done = self._user_campaign_completion_counts(user_id, camp["id"], now_ms)
        if total_done >= int(camp.get("perUserLimit", 1)):
            return False, "USER_LIMIT_REACHED", total_done, today_done
        if today_done >= int(camp.get("dailyFrequencyCap", 1)):
            return False, "DAILY_CAP_REACHED", total_done, today_done
        return True, "ELIGIBLE", total_done, today_done

    def get_eligible_campaign_for_user(self, user_id, exclude_campaign_id=None, record_rotation=True):
        with self._lock:
            clean_uid = (user_id or "").strip()
            if not clean_uid or clean_uid.lower() == "guest":
                return {
                    "status": "ok",
                    "campaign": None,
                    "eligibleCount": 0,
                    "otherEligibleCount": 0,
                    "reason": "GUEST_RESTRICTED",
                }

            now = self.now_ms()
            campaigns = self._load_json(self.campaigns_file, [])
            eligible_entries = []

            for c in campaigns:
                ok, _, total_done, today_done = self._check_campaign_eligibility_for_user(c, clean_uid, now)
                if ok:
                    eligible_entries.append((c, total_done, today_done))

            if not eligible_entries:
                return {
                    "status": "ok",
                    "campaign": None,
                    "eligibleCount": 0,
                    "otherEligibleCount": 0,
                    "reason": "NO_ELIGIBLE_CAMPAIGNS",
                }

            rotation_db = self._load_json(self.rotation_file, {"perUserLastServed": {}})
            user_rot = rotation_db.setdefault("perUserLastServed", {}).setdefault(
                clean_uid, {"lastCampaignId": "", "servedAtByCampaign": {}}
            )
            last_served_map = user_rot.get("servedAtByCampaign", {})
            last_campaign_id = user_rot.get("lastCampaignId", "")

            # Sort deterministically for fairness:
            # 1) Avoid repeating immediately preceding campaign or excluded campaign when alternatives exist
            # 2) Fewer user completions first
            # 3) Least-recently served timestamp to this user
            # 4) Oldest createdAtMs as stable tie-breaker
            avoid_ids = set()
            if len(eligible_entries) > 1:
                if exclude_campaign_id:
                    avoid_ids.add(exclude_campaign_id)
                if last_campaign_id and last_campaign_id in {e[0]["id"] for e in eligible_entries}:
                    if len(eligible_entries) > len(avoid_ids):
                        avoid_ids.add(last_campaign_id)

            def sort_key(entry):
                camp, total_done, _ = entry
                cid = camp["id"]
                is_avoided = 1 if (cid in avoid_ids and len(eligible_entries) > len(avoid_ids)) else 0
                last_ts = int(last_served_map.get(cid, 0))
                return (is_avoided, total_done, last_ts, int(camp.get("createdAtMs", 0)))

            eligible_entries.sort(key=sort_key)
            chosen, total_done, today_done = eligible_entries[0]

            if record_rotation:
                user_rot["lastCampaignId"] = chosen["id"]
                last_served_map[chosen["id"]] = now
                user_rot["servedAtByCampaign"] = last_served_map
                self._save_json(self.rotation_file, rotation_db)

            # Build safe user-facing projection (exclude admin budget internals)
            user_limit = int(chosen.get("perUserLimit", 1))
            daily_cap = int(chosen.get("dailyFrequencyCap", 1))
            required_sec = int(chosen.get("minWatchSecondsRequired", 0))
            if required_sec <= 0:
                required_sec = max(3, int(round(int(chosen.get("videoDurationSeconds", 15)) * (int(chosen.get("completionPercentRequired", 90)) / 100.0))))

            user_campaign = {
                "id": chosen["id"],
                "sponsorName": chosen["sponsorName"],
                "sponsorLogoUrl": chosen.get("sponsorLogoUrl", ""),
                "category": chosen.get("category", ""),
                "title": chosen["title"],
                "description": chosen["description"],
                "thumbnailUrl": chosen.get("thumbnailUrl", ""),
                "videoUrl": chosen["videoUrl"],
                "videoDurationSeconds": int(chosen.get("videoDurationSeconds", 15)),
                "rewardAmount": int(chosen["rewardAmount"]),
                "completionPercentRequired": int(chosen.get("completionPercentRequired", 90)),
                "minWatchSecondsRequired": required_sec,
                "perUserLimit": user_limit,
                "dailyFrequencyCap": daily_cap,
                "userCompletionsCount": total_done,
                "userTodayCompletionsCount": today_done,
                "userRemainingParticipations": max(0, min(user_limit - total_done, daily_cap - today_done)),
                "startAtMs": chosen["startAtMs"],
                "endAtMs": chosen["endAtMs"],
            }

            return {
                "status": "ok",
                "campaign": user_campaign,
                "eligibleCount": len(eligible_entries),
                "otherEligibleCount": max(0, len(eligible_entries) - 1),
            }

    # ----------------- PLAYBACK SESSION & SERVER REWARD VERIFICATION -----------------

    def _compute_watch_token(self, session_id, user_id, campaign_id, started_at_ms):
        secret = self._get_or_init_token_secret()
        msg = f"{session_id}:{user_id}:{campaign_id}:{started_at_ms}"
        return hmac.new(secret.encode("utf-8"), msg.encode("ascii"), hashlib.sha256).hexdigest()

    def _record_analytics_event_locked(self, events_db, event_id, campaign_id, user_id, event_type, reward_amount=0, ts_ms=None):
        seen = events_db.setdefault("seenEventIds", {})
        if event_id in seen:
            return False
        ms = self.now_ms() if ts_ms is None else int(ts_ms)
        date_ist = self._ist_date_str(ms)
        evt = {
            "eventId": event_id,
            "campaignId": campaign_id,
            "userId": user_id,
            "eventType": event_type,
            "rewardAmount": int(reward_amount),
            "timestampMs": ms,
            "dateKeyIST": date_ist,
        }
        events_db.setdefault("events", []).append(evt)
        seen[event_id] = ms
        return True

    def start_watch_session(self, user_id, campaign_id, event_id=None):
        with self._lock:
            clean_uid = (user_id or "").strip()
            clean_cid = (campaign_id or "").strip()
            if not clean_uid or clean_uid.lower() == "guest":
                raise AdsEngineError("Signed-in user account required to watch Sponsored Ads.", status=403, code="GUEST_RESTRICTED")

            campaigns = self._load_json(self.campaigns_file, [])
            idx = next((i for i, c in enumerate(campaigns) if c.get("id") == clean_cid), -1)
            if idx < 0:
                raise AdsEngineError("Campaign not found.", status=404, code="NOT_FOUND")
            camp = campaigns[idx]
            now = self.now_ms()
            ok, reason, _, _ = self._check_campaign_eligibility_for_user(camp, clean_uid, now)
            if not ok:
                raise AdsEngineError(f"Campaign is not eligible ({reason}).", status=409, code=reason)

            sessions = self._load_json(self.sessions_file, {})
            # Idempotent start if caller retries exact eventId
            if event_id:
                existing = next((s for s in sessions.values() if s.get("startEventId") == event_id and s.get("userId") == clean_uid), None)
                if existing:
                    return {
                        "status": "ok",
                        "sessionId": existing["sessionId"],
                        "watchToken": existing["watchToken"],
                        "requiredWatchSeconds": existing["requiredWatchSeconds"],
                        "rewardAmount": existing["expectedRewardAmount"],
                        "startedAtMs": existing["startedAtMs"],
                    }

            session_id = f"sess_{now}_{secrets.token_hex(5)}"
            watch_token = self._compute_watch_token(session_id, clean_uid, clean_cid, now)
            required_sec = int(camp.get("minWatchSecondsRequired", 0))
            if required_sec <= 0:
                required_sec = max(3, int(round(int(camp.get("videoDurationSeconds", 15)) * (int(camp.get("completionPercentRequired", 90)) / 100.0))))

            session_rec = {
                "sessionId": session_id,
                "watchToken": watch_token,
                "userId": clean_uid,
                "campaignId": clean_cid,
                "expectedRewardAmount": int(camp["rewardAmount"]),
                "requiredWatchSeconds": required_sec,
                "startedAtMs": now,
                "lastHeartbeatMs": now,
                "verifiedWatchedSeconds": 0.0,
                "maxObservedPositionSec": 0.0,
                "status": "STARTED",
                "rewardTransactionId": None,
                "startEventId": event_id or f"start_{session_id}",
            }
            sessions[session_id] = session_rec
            self._save_json(self.sessions_file, sessions)

            # Increment campaign starts & record analytics start event
            camp["totalStartsCount"] = int(camp.get("totalStartsCount", 0)) + 1
            campaigns[idx] = camp
            self._save_json(self.campaigns_file, campaigns)

            events_db = self._load_json(self.analytics_file, {"seenEventIds": {}, "events": []})
            self._record_analytics_event_locked(
                events_db,
                event_id=f"start_{session_id}",
                campaign_id=clean_cid,
                user_id=clean_uid,
                event_type="VIDEO_START",
                reward_amount=0,
                ts_ms=now,
            )
            self._save_json(self.analytics_file, events_db)

            return {
                "status": "ok",
                "sessionId": session_id,
                "watchToken": watch_token,
                "requiredWatchSeconds": required_sec,
                "rewardAmount": int(camp["rewardAmount"]),
                "startedAtMs": now,
            }

    def record_watch_progress(self, user_id, session_id, watch_token, position_seconds=0.0, duration_seconds=0.0, is_playing=True, event_id=None):
        with self._lock:
            sessions = self._load_json(self.sessions_file, {})
            sess = sessions.get(session_id)
            if not sess or sess.get("userId") != user_id:
                raise AdsEngineError("Invalid ad watch session.", status=403, code="INVALID_SESSION")

            expected_token = self._compute_watch_token(session_id, user_id, sess["campaignId"], sess["startedAtMs"])
            if not hmac.compare_digest(str(watch_token or ""), expected_token):
                raise AdsEngineError("Invalid watch verification token.", status=403, code="INVALID_WATCH_TOKEN")

            now = self.now_ms()
            if sess.get("status") == "STARTED" and is_playing:
                elapsed_since_hb = max(0.0, (now - int(sess.get("lastHeartbeatMs", now))) / 1000.0)
                # Cap individual step increment by real elapsed server clock (max 10s window per heartbeat)
                credited_delta = min(elapsed_since_hb, 10.0)
                sess["verifiedWatchedSeconds"] = float(sess.get("verifiedWatchedSeconds", 0.0)) + credited_delta
                try:
                    pos_val = max(0.0, float(position_seconds))
                except (TypeError, ValueError):
                    pos_val = 0.0
                sess["maxObservedPositionSec"] = max(float(sess.get("maxObservedPositionSec", 0.0)), pos_val)
            sess["lastHeartbeatMs"] = now
            sessions[session_id] = sess
            self._save_json(self.sessions_file, sessions)

            if event_id:
                events_db = self._load_json(self.analytics_file, {"seenEventIds": {}, "events": []})
                self._record_analytics_event_locked(
                    events_db,
                    event_id=event_id,
                    campaign_id=sess["campaignId"],
                    user_id=user_id,
                    event_type="PROGRESS",
                    reward_amount=0,
                    ts_ms=now,
                )
                self._save_json(self.analytics_file, events_db)

            return {
                "status": "ok",
                "sessionId": session_id,
                "verifiedWatchedSeconds": round(sess["verifiedWatchedSeconds"], 2),
                "requiredWatchSeconds": sess["requiredWatchSeconds"],
            }

    def complete_watch_and_reward(self, user_id, campaign_id, session_id, watch_token, watched_seconds=0.0, duration_seconds=0.0, event_id=None):
        with self._lock:
            clean_uid = (user_id or "").strip()
            clean_cid = (campaign_id or "").strip()
            sessions = self._load_json(self.sessions_file, {})
            sess = sessions.get(session_id)
            if not sess or sess.get("userId") != clean_uid or sess.get("campaignId") != clean_cid:
                raise AdsEngineError("Watch session verification failed.", status=403, code="INVALID_SESSION")

            expected_token = self._compute_watch_token(session_id, clean_uid, clean_cid, sess["startedAtMs"])
            if not hmac.compare_digest(str(watch_token or ""), expected_token):
                raise AdsEngineError("Invalid watch verification signature.", status=403, code="INVALID_WATCH_TOKEN")

            # Idempotent replay protection: never credit twice for the same session
            if sess.get("status") == "COMPLETED" and sess.get("rewardTransactionId"):
                txns = self._load_json(self.transactions_file, [])
                existing_txn = next((t for t in txns if t.get("id") == sess["rewardTransactionId"]), None)
                wallet = self.get_user_wallet(clean_uid)["wallet"]
                return {
                    "status": "ok",
                    "rewardGranted": False,
                    "alreadyRewarded": True,
                    "duplicate": True,
                    "transaction": existing_txn,
                    "wallet": wallet,
                }

            if sess.get("status") == "REJECTED":
                raise AdsEngineError("Watch session was already rejected.", status=409, code="SESSION_REJECTED")

            now = self.now_ms()
            required_sec = float(sess.get("requiredWatchSeconds", 3))
            real_elapsed_sec = max(0.0, (now - int(sess.get("startedAtMs", now))) / 1000.0)
            try:
                client_watched = max(0.0, float(watched_seconds))
            except (TypeError, ValueError):
                client_watched = 0.0

            # Server-side time enforcement: cannot claim reward instantaneously before real watch duration elapses
            effective_watched = max(
                float(sess.get("verifiedWatchedSeconds", 0.0)),
                min(real_elapsed_sec, client_watched),
            )
            if real_elapsed_sec + 0.5 < required_sec or effective_watched + 0.5 < required_sec:
                raise AdsEngineError(
                    f"Watch completion requirement not satisfied ({round(effective_watched, 1)}s / {int(required_sec)}s required).",
                    status=400,
                    code="INCOMPLETE_WATCH",
                )

            # Re-verify campaign budget, expiry, and user participation limits atomically inside lock
            campaigns = self._load_json(self.campaigns_file, [])
            idx = next((i for i, c in enumerate(campaigns) if c.get("id") == clean_cid), -1)
            if idx < 0:
                raise AdsEngineError("Campaign no longer exists.", status=404, code="NOT_FOUND")
            camp = dict(campaigns[idx])

            ok, reason, _, _ = self._check_campaign_eligibility_for_user(camp, clean_uid, now)
            if not ok:
                sess["status"] = "REJECTED"
                sess["rejectedReason"] = reason
                sessions[session_id] = sess
                self._save_json(self.sessions_file, sessions)
                raise AdsEngineError(f"Reward denied: {reason}.", status=409, code=reason)

            reward_amount = int(camp["rewardAmount"])
            camp["remainingBudget"] = int(camp["remainingBudget"]) - reward_amount
            camp["verifiedCompletionsCount"] = int(camp.get("verifiedCompletionsCount", 0)) + 1
            camp["totalDistributedRewards"] = int(camp.get("totalDistributedRewards", 0)) + reward_amount
            camp["updatedAtMs"] = now
            campaigns[idx] = camp
            self._save_json(self.campaigns_file, campaigns)

            # Record immutable reward transaction
            date_ist = self._ist_date_str(now)
            txn_id = f"txn_{now}_{secrets.token_hex(4)}"
            txn = {
                "id": txn_id,
                "userId": clean_uid,
                "campaignId": clean_cid,
                "campaignTitle": camp["title"],
                "sponsorName": camp["sponsorName"],
                "amount": reward_amount,
                "status": "CREDITED",
                "sessionId": session_id,
                "createdAtMs": now,
                "dateKeyIST": date_ist,
            }
            txns = self._load_json(self.transactions_file, [])
            txns.insert(0, txn)
            self._save_json(self.transactions_file, txns)

            # Credit strictly separate Sponsored Ad Reward Wallet
            wallets = self._load_json(self.wallets_file, {})
            wallet = wallets.get(
                clean_uid,
                {
                    "userId": clean_uid,
                    "balance": 0,
                    "lifetimeEarned": 0,
                    "completedAdsCount": 0,
                    "lastRewardedAtMs": 0,
                },
            )
            wallet["balance"] = int(wallet.get("balance", 0)) + reward_amount
            wallet["lifetimeEarned"] = int(wallet.get("lifetimeEarned", 0)) + reward_amount
            wallet["completedAdsCount"] = int(wallet.get("completedAdsCount", 0)) + 1
            wallet["lastRewardedAtMs"] = now
            wallets[clean_uid] = wallet
            self._save_json(self.wallets_file, wallets)

            # Finalize session
            sess["status"] = "COMPLETED"
            sess["completedAtMs"] = now
            sess["rewardTransactionId"] = txn_id
            sess["verifiedWatchedSeconds"] = max(float(sess.get("verifiedWatchedSeconds", 0.0)), effective_watched)
            sessions[session_id] = sess
            self._save_json(self.sessions_file, sessions)

            # Log idempotent VERIFIED_COMPLETION event
            events_db = self._load_json(self.analytics_file, {"seenEventIds": {}, "events": []})
            self._record_analytics_event_locked(
                events_db,
                event_id=f"complete_{session_id}",
                campaign_id=clean_cid,
                user_id=clean_uid,
                event_type="VERIFIED_COMPLETION",
                reward_amount=reward_amount,
                ts_ms=now,
            )
            self._save_json(self.analytics_file, events_db)

            return {
                "status": "ok",
                "rewardGranted": True,
                "alreadyRewarded": False,
                "duplicate": False,
                "rewardAmount": reward_amount,
                "transaction": txn,
                "wallet": wallet,
            }

    def get_user_wallet(self, user_id):
        with self._lock:
            clean_uid = (user_id or "").strip()
            wallets = self._load_json(self.wallets_file, {})
            wallet = wallets.get(
                clean_uid,
                {
                    "userId": clean_uid,
                    "balance": 0,
                    "lifetimeEarned": 0,
                    "completedAdsCount": 0,
                    "lastRewardedAtMs": 0,
                },
            )
            txns = [t for t in self._load_json(self.transactions_file, []) if t.get("userId") == clean_uid]
            txns.sort(key=lambda t: int(t.get("createdAtMs", 0)), reverse=True)
            return {
                "status": "ok",
                "wallet": wallet,
                "transactions": txns[:50],
            }

    # ----------------- OWNER CAMPAIGN ANALYTICS -----------------

    def _resolve_date_bounds(self, range_key, start_date_str=None, end_date_str=None):
        now = self.now_ms()
        today_dt = datetime.fromtimestamp(now / 1000.0, tz=IST_TZ).date()
        rk = (range_key or "all").lower().strip()

        if rk == "today":
            return today_dt.strftime("%Y-%m-%d"), today_dt.strftime("%Y-%m-%d"), "today"
        if rk == "yesterday":
            y = today_dt - timedelta(days=1)
            return y.strftime("%Y-%m-%d"), y.strftime("%Y-%m-%d"), "yesterday"
        if rk == "7d":
            s = today_dt - timedelta(days=6)
            return s.strftime("%Y-%m-%d"), today_dt.strftime("%Y-%m-%d"), "7d"
        if rk == "30d":
            s = today_dt - timedelta(days=29)
            return s.strftime("%Y-%m-%d"), today_dt.strftime("%Y-%m-%d"), "30d"
        if rk == "custom":
            s_str = (start_date_str or "").strip()
            e_str = (end_date_str or "").strip()
            try:
                s_dt = datetime.strptime(s_str, "%Y-%m-%d").date()
                e_dt = datetime.strptime(e_str, "%Y-%m-%d").date()
            except ValueError:
                raise AdsEngineError("Custom range requires valid YYYY-MM-DD startDate and endDate.", status=400, code="INVALID_DATE_RANGE")
            if e_dt < s_dt:
                raise AdsEngineError("Custom endDate cannot be earlier than startDate.", status=400, code="INVALID_DATE_RANGE")
            return s_dt.strftime("%Y-%m-%d"), e_dt.strftime("%Y-%m-%d"), "custom"
        return None, None, "all"

    def get_campaign_analytics(self, campaign_id, range_key="all", start_date=None, end_date=None):
        with self._lock:
            campaigns = self._load_json(self.campaigns_file, [])
            camp = next((c for c in campaigns if c.get("id") == campaign_id), None)
            if not camp:
                raise AdsEngineError("Campaign not found.", status=404, code="NOT_FOUND")

            start_bound, end_bound, normalized_range = self._resolve_date_bounds(range_key, start_date, end_date)
            events_db = self._load_json(self.analytics_file, {"seenEventIds": {}, "events": []})
            all_events = [e for e in events_db.get("events", []) if e.get("campaignId") == campaign_id]

            filtered_events = []
            for e in all_events:
                d_str = e.get("dateKeyIST") or self._ist_date_str(e.get("timestampMs", 0))
                if start_bound and d_str < start_bound:
                    continue
                if end_bound and d_str > end_bound:
                    continue
                filtered_events.append(e)

            total_starts = 0
            total_completions = 0
            rewards_distributed = 0
            user_activity_counts = {}
            daily_buckets = {}

            for e in filtered_events:
                etype = e.get("eventType")
                if etype not in ("VIDEO_START", "VERIFIED_COMPLETION"):
                    continue  # Keep PROGRESS separate from Start and Completion counts
                uid = e.get("userId", "")
                d_str = e.get("dateKeyIST") or self._ist_date_str(e.get("timestampMs", 0))
                bucket = daily_buckets.setdefault(
                    d_str,
                    {
                        "date": d_str,
                        "starts": 0,
                        "completions": 0,
                        "rewardsDistributed": 0,
                        "_userCounts": {},
                    },
                )
                if uid:
                    u_tot = user_activity_counts.setdefault(uid, {"starts": 0, "completions": 0})
                    u_day = bucket["_userCounts"].setdefault(uid, {"starts": 0, "completions": 0})
                else:
                    u_tot = None
                    u_day = None

                if etype == "VIDEO_START":
                    total_starts += 1
                    bucket["starts"] += 1
                    if u_tot is not None:
                        u_tot["starts"] += 1
                        u_day["starts"] += 1
                elif etype == "VERIFIED_COMPLETION":
                    total_completions += 1
                    amt = int(e.get("rewardAmount", 0))
                    rewards_distributed += amt
                    bucket["completions"] += 1
                    bucket["rewardsDistributed"] += amt
                    if u_tot is not None:
                        u_tot["completions"] += 1
                        u_day["completions"] += 1

            unique_viewers = len(user_activity_counts)
            repeat_viewers = sum(
                1 for counts in user_activity_counts.values()
                if counts["starts"] >= 2 or counts["completions"] >= 2
            )
            completion_rate = round((total_completions / total_starts) * 100.0, 1) if total_starts > 0 else 0.0

            daily_rows = []
            for d_str in sorted(daily_buckets.keys(), reverse=True):
                b = daily_buckets[d_str]
                u_map = b["_userCounts"]
                day_unique = len(u_map)
                day_repeat = sum(1 for cnt in u_map.values() if cnt["starts"] >= 2 or cnt["completions"] >= 2)
                daily_rows.append({
                    "date": b["date"],
                    "starts": b["starts"],
                    "completions": b["completions"],
                    "uniqueViewers": day_unique,
                    "repeatViewers": day_repeat,
                    "rewardsDistributed": b["rewardsDistributed"],
                })

            now = self.now_ms()
            return {
                "status": "ok",
                "campaignId": camp["id"],
                "campaignTitle": camp["title"],
                "sponsorName": camp["sponsorName"],
                "campaignStatus": self.compute_effective_status(camp, now),
                "startAtMs": camp["startAtMs"],
                "endAtMs": camp["endAtMs"],
                "timezone": TIMEZONE_NAME,
                "filterRange": normalized_range,
                "filterStartDate": start_bound or "",
                "filterEndDate": end_bound or "",
                "totalStarts": total_starts,
                "totalCompletions": total_completions,
                "uniqueViewers": unique_viewers,
                "repeatViewers": repeat_viewers,
                "completionRatePercent": completion_rate,
                "totalRewardsDistributed": rewards_distributed,
                "lifetimeRewardsDistributed": int(camp.get("totalDistributedRewards", 0)),
                "remainingBudget": int(camp.get("remainingBudget", 0)),
                "totalBudget": int(camp.get("totalBudget", 0)),
                "dailyBreakdown": daily_rows,
            }


if __name__ == "__main__":
    import argparse
    parser = argparse.ArgumentParser(description="AKASH SOCIAL Owner Security Maintenance Tool")
    parser.add_argument("--reset-owner-password", action="store_true", help="Clear existing Owner password hash so the Owner can complete manual setup.")
    parser.add_argument("--db-dir", default=os.path.dirname(os.path.abspath(__file__)), help="Directory containing admin_auth_db.json")
    args = parser.parse_args()
    if args.reset_owner_password:
        eng = SponsoredAdsEngine(args.db_dir)
        eng.clear_owner_password_cli()
        print("Owner password hash cleared and session tokens rotated. Open Owner Control Panel in the app to manually set your new password.")
    else:
        parser.print_help()

