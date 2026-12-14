# AKASH SOCIAL — Cloud Backend Deployment Guide

AKASH SOCIAL includes a complete, self-contained Python backend server (`app/signaling_server.py`) plus two modular engines (`app/social_platform_engine.py` and `app/sponsored_ads_engine.py`) with zero required third-party database drivers.

## 1. Required & Optional Environment Variables

| Variable | Required? | Purpose |
| :--- | :---: | :--- |
| `PORT` (or `SIGNALING_PORT`) | Auto on Render/Cloud Run | HTTP + WebSocket listening port (defaults to `8085` locally). |
| `AKASH_DATA_DIR` (or `DATA_DIR`) | Recommended in production | Directory where JSON databases (`users_db.json`, `posts_db.json`, `messages_db.json`, etc.) and `media_uploads/` are stored. Point this to a persistent disk mount so data survives container restarts/deploys. |
| `GEMINI_API_KEY` | Needed for AI features | Enables AKASH AI Chat, Google Search grounding (`/api/ai/discover`, `/api/ai/creator-assist`), Lyrics, Feedback AI Assistant, and AI Image generation. |

## 2. Option A: Deploy on Render (`render.yaml` included)

1. Push this repository to GitHub/GitLab.
2. Create a new **Blueprint** or **Web Service** in Render using the included `render.yaml` (or `Dockerfile`).
3. Set `GEMINI_API_KEY` in Render Dashboard -> **Environment**.
4. (Recommended) Attach a Render Persistent Disk and set `AKASH_DATA_DIR` to the mount path (for example `/var/data`) so registered users, posts, stories, DMs, and uploaded media persist across restarts.
5. Copy your public HTTPS service URL (for example `https://akash-social-api.onrender.com`).

## 3. Option B: Deploy on Google Cloud Run (`Dockerfile` included)

```bash
gcloud run deploy akash-social-backend \
  --source . \
  --region asia-southeast1 \
  --allow-unauthenticated \
  --set-env-vars GEMINI_API_KEY="YOUR_KEY_HERE"
```

Note: Standard Cloud Run containers have ephemeral filesystems; mount Cloud Storage FUSE (or run a VM/Render persistent disk) at `AKASH_DATA_DIR` if you want JSON files and `media_uploads/` retained across cold starts, or integrate Firebase Firestore (`google-services.json`).

## 4. Connect the Android App to Your Live Backend

### During Release Build (`.env` or AI Studio Secrets)
Set in **AI Studio Secrets** or `.env`:
```env
SIGNALING_SERVER_URL=https://your-live-backend-domain.com
GEMINI_API_KEY=your_gemini_api_key_if_direct_fallback_desired
```
Then build a release APK.

### Without Rebuilding the APK (In-App Server Configuration)
1. Open **AKASH SOCIAL** on any Android device.
2. Tap **Settings (gear icon)** on Profile/Home or **Server Settings** on Login.
3. Enter your live backend URL (for example `https://your-live-backend-domain.com`) and tap **Save Server URL**.
4. Tap **Sync Now** or sign in/register — the app immediately switches REST API calls, media streaming, AI endpoints, and WebSockets (`wss://...`) to that backend across devices!
