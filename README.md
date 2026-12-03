# PlaceVerify — Verified Campus Placement Intelligence System

[![Android minSdk](https://img.shields.io/badge/minSdk-24-brightgreen.svg)](https://developer.android.com)
[![Android targetSdk](https://img.shields.io/badge/targetSdk-35-blue.svg)](https://developer.android.com)
[![Python](https://img.shields.io/badge/python-3.12-blue.svg)](https://www.python.org/)
[![Django](https://img.shields.io/badge/django-5.0-success.svg)](https://www.djangoproject.com/)
[![Next.js](https://img.shields.io/badge/next.js-14-black.svg)](https://nextjs.org/)
[![CSE226 Project](https://img.shields.io/badge/College%20Project-CSE226-orange.svg)]()

PlaceVerify is an end-to-end, production-ready campus placement intelligence platform designed to protect university students from fake job notices, phishing offers, unverified recruiters, and registration fee scams circulated across WhatsApp and Telegram.

Students can submit forwards or screenshots; PlaceVerify runs on-device OCR, scrubs personal data, extracts structured job criteria via LLM, and scores credibility using a hybrid explainable engine (10 deterministic rules + LLM evaluation).

---

## Architecture Overview

```
                      ┌────────────────────────────────────────┐
                      │            Student Android App          │
                      │  (Compose Material 3, Hilt, Room, OCR) │
                      └───────────────────┬────────────────────┘
                                          │ HTTPS / JWT
                                          ▼
                      ┌────────────────────────────────────────┐
                      │          Django 5 + DRF Backend        │
                      │ ┌────────────────────────────────────┐ │
                      │ │  PII Scrubber & Simhash Near-Dup   │ │
                      │ ├────────────────────────────────────┤ │
                      │ │  LLM Client (Anthropic / Gemini)   │ │
                      │ ├────────────────────────────────────┤ │
                      │ │  Hybrid 10-Rule Credibility Scorer │ │
                      │ └────────────────────────────────────┘ │
                      └───────┬────────────────────────┬───────┘
                              │                        │
                              ▼                        ▼
                   ┌───────────────────┐    ┌─────────────────────┐
                   │ PostgreSQL Database│    │ Placement Cell Admin│
                   │ (Posts, Votes, Co)│    │ (Next.js App Router)│
                   └───────────────────┘    └─────────────────────┘
```

---

## Tech Stack

| Layer | Technologies |
|---|---|
| **Android** | Kotlin, Jetpack Compose (Material 3), MVVM, Hilt DI, Retrofit + OkHttp, Room (offline cache), DataStore, WorkManager (reminders), ML Kit OCR (Latin), Firebase Auth (Google Sign-In), FCM push notifications. `minSdk 24`, `targetSdk 35`. |
| **Backend** | Python 3.12, Django 5 + Django REST Framework, PostgreSQL (SQLite for local dev), Gunicorn, Pydantic v2 schemas, drf-spectacular (OpenAPI 3 / Swagger). |
| **AI / Scorer** | Provider-agnostic `LLMClient` supporting Anthropic Claude and Google Gemini; 10 deterministic rule evaluators with edit-distance typosquatting checks against 40 Indian recruiters (`known_companies.json`). |
| **Moderator Admin** | Next.js 14 (App Router), Tailwind CSS, Firebase Client SDK, TypeScript. |
| **Infrastructure** | Docker, Docker Compose, Nginx, Systemd, Hetzner VPS deploy scripts. |

---

## Directory Structure

```
PlaceVerify/
├── android/               # Complete Android Studio project (Compose Material 3)
│   ├── app/
│   │   ├── build.gradle.kts
│   │   └── src/
│   │       ├── main/java/com/placeverify/
│   │       │   ├── common/         # Resource wrapper (Success/Error/Loading/Offline)
│   │       │   ├── data/           # Remote ApiService, Room DB (v2 + MIGRATION_1_2), Repositories, DTOs
│   │       │   ├── di/             # Hilt Network, Database, Repository modules
│   │       │   ├── domain/         # Domain models (Post, Verdict, RuleSignal, ApplicationTracker)
│   │       │   ├── notifications/  # Firebase Cloud Messaging Service (verified drives + deep links)
│   │       │   ├── ocr/            # Google ML Kit Text Recognition helper
│   │       │   ├── ui/             # Compose Screens (Feed, Tracker, ScamTips, Analyze, Detail, Profile)
│   │       │   └── workers/        # WorkManager reminders & offline tracker sync worker
│   │       ├── test/               # Unit tests (TrackerViewModelTest)
│   │       ├── androidTest/        # Compose UI tests (AnalyzeScreenTest, ScamTipsScreenTest, TrackerScreenTest)
│   │       └── res/                # Vector drawables, themes, strings, file provider paths
├── backend/               # Django 5 REST Framework service
│   ├── apps/
│   │   ├── analyzer/       # LLMClient, Simhash, PII Scrubber, Rule Engine, Scorer
│   │   ├── core/           # Firebase Auth, JSON error handler, Rate throttling
│   │   ├── data/           # known_companies.json (40 recruiters), seed_posts.json
│   │   ├── moderation/     # Mod queue, verify + FCM push dispatch, scam, audit logs
│   │   ├── posts/          # Post, Vote, Bookmark, ApplicationTracker models, serializers, views
│   │   └── users/          # Custom User profile model (notify_new_drives) & FCM token endpoint
│   ├── tests/              # 57 Unit & API integration tests (rules, schemas, scorer, API, tracker, FCM)
│   ├── Dockerfile
│   └── docker-compose.yml
├── admin/                 # Next.js 14 placement cell dashboard
│   ├── src/
│   │   ├── app/            # App Router: /dashboard, /queue, /feed, /companies, /audit
│   │   ├── components/     # VerdictBadge, ScoreBadge, SignalList, PostDetailCard
│   │   └── lib/            # api.ts client, firebase.ts auth context
└── docs/                  # Play Store Pack
    ├── privacy-policy.html
    ├── data-safety-checklist.md
    ├── play-store-listing.md
    └── release-checklist.md
```

---

## Quickstart (Local Development)

### 1. Backend Setup

```bash
cd backend
python -m venv venv
# Windows:
.\venv\Scripts\activate
# Linux/macOS:
source venv/bin/activate

pip install -r requirements.txt
python manage.py migrate
python manage.py seed_data      # Seeds 40 recruiters and 30 sample placement drives
python manage.py runserver 0.0.0.0:8000
```

- Swagger UI: `http://localhost:8000/api/docs/`
- API Base: `http://localhost:8000/api/v1/`

### 2. Run with Docker Compose

```bash
cd backend
docker compose up --build
```
PostgreSQL (port 5432) and the Django backend (port 8000) will automatically boot and run migrations.

### 3. Next.js Admin Dashboard

```bash
cd admin
cp .env.local.example .env.local
npm install
npm run dev
```
Open `http://localhost:3000` to review flagged posts and audit logs.

### 4. Android Build

Open the `android/` directory in Android Studio (Ladybug or newer).
Ensure Android SDK 35 is installed. Run on emulator or physical device.

---

## Testing

Run all 57 automated tests for rules, schemas, scoring clamp, tracker, notifications, and API views:

```bash
cd backend
pytest tests/
```

Run Android local unit tests & Compose UI tests:
```bash
cd android
./gradlew testDebugUnitTest
./gradlew connectedAndroidTest
```

---

## Android Screens, Data Models & API Endpoints

### Android Screens
- `SplashScreen` · `LoginScreen` · `OnboardingScreen`
- `HomeScreen` (Feed tab with `Verified` / `All Drives` / `Saved`, overflow Report action, bottom navigation)
- `TrackerScreen` (Tracker bottom-nav tab with `All` / `Saved` / `Applied` / `Interview` / `Offer` / `Rejected` filters, offline queue indicator)
- `ScamTipsScreen` (7 interactive Spot-a-Scam guide cards, reachable from Feed top bar & Analyze screen)
- `AnalyzeScreen` · `PostDetailScreen` (Report as scam / Confirm genuine with confirmation dialog, Application Tracker status/note editor) · `ProfileScreen` (New verified drive alerts toggle)

### Data Models (Django)
- `User(firebase_uid, email, branch, batch, cgpa, skills, is_moderator, notify_new_drives, fcm_token)`
- `Post(id, submitter, raw_text, source_type, image_hash, extracted, rule_signals, score, verdict, reasons, advice, status, simhash, deadline, is_ai_fallback, created_at)`
- `Vote(user, post, type [confirm|report])` · `Bookmark(user, post)`
- `ApplicationTracker(id, user, post, status [saved|applied|interview|offer|rejected], note, updated_at, created_at)`
- `KnownCompany(name, official_domains, aliases)` · `ModerationLog(moderator, post, action, note, created_at)`

### Core REST Endpoints (`/api/v1/`)
- `POST /analyze` · `GET /posts` · `GET /posts/{id}` · `POST /posts/{id}/vote`
- `POST|DELETE /posts/{id}/bookmark` · `GET /me/applications?status=` · `PUT|DELETE /posts/{id}/application`
- `GET|PUT /me` · `POST /me/fcm-token`
- Moderator: `GET /mod/queue` · `GET /mod/stats` · `POST /mod/posts/{id}/verify` (dispatches matching FCM push alerts) · `POST /mod/posts/{id}/scam` · `PATCH /mod/posts/{id}` · `GET|POST /mod/companies` · `GET /mod/audit-logs`

---

## Production Deployment on Hetzner VPS (Ubuntu 24.04 LTS)

Follow these steps to deploy on a clean Hetzner Cloud server (e.g. CX22 or CPX21).

### Step 1: Server Provisioning & Packages

```bash
sudo apt update && sudo apt upgrade -y
sudo apt install -y python3-pip python3-venv postgresql postgresql-contrib nginx certbot python3-certbot-nginx git curl
curl -fsSL https://deb.nodesource.com/setup_20.x | sudo -E bash -
sudo apt install -y nodejs
```

### Step 2: Configure PostgreSQL

```bash
sudo -u postgres psql
CREATE DATABASE placeverify;
CREATE USER placeverify_user WITH PASSWORD 'strong_password_here';
ALTER ROLE placeverify_user SET client_encoding TO 'utf8';
ALTER ROLE placeverify_user SET default_transaction_isolation TO 'read committed';
ALTER ROLE placeverify_user SET timezone TO 'UTC';
GRANT ALL PRIVILEGES ON DATABASE placeverify TO placeverify_user;
\q
```

### Step 3: Deploy Backend with Gunicorn & Systemd

```bash
sudo mkdir -p /var/www/placeverify
sudo chown -R $USER:$USER /var/www/placeverify
git clone <your-repo-url> /var/www/placeverify

cd /var/www/placeverify/backend
python3 -m venv venv
source venv/bin/activate
pip install -r requirements.txt

# Create production .env
cat <<EOF > .env
DEBUG=False
SECRET_KEY=$(openssl rand -hex 32)
ALLOWED_HOSTS=api.yourdomain.com,your-server-ip
DATABASE_URL=postgres://placeverify_user:strong_password_here@127.0.0.1:5432/placeverify
LLM_PROVIDER=anthropic
ANTHROPIC_API_KEY=your_key_here
FIREBASE_AUTH_MOCK=False
EOF

python manage.py migrate
python manage.py seed_data
python manage.py collectstatic --noinput
```

Create Systemd Service (`/etc/systemd/system/placeverify-backend.service`):

```ini
[Unit]
Description=PlaceVerify Gunicorn Daemon
After=network.target

[Service]
User=ubuntu
Group=www-data
WorkingDirectory=/var/www/placeverify/backend
ExecStart=/var/www/placeverify/backend/venv/bin/gunicorn \
          --workers 3 \
          --bind 127.0.0.1:8000 \
          --access-logfile /var/log/gunicorn-access.log \
          --error-logfile /var/log/gunicorn-error.log \
          placeverify.wsgi:application

[Install]
WantedBy=multi-user.target
```

Enable and start:
```bash
sudo systemctl daemon-reload
sudo systemctl enable placeverify-backend
sudo systemctl start placeverify-backend
```

### Step 4: Build & Serve Next.js Admin with PM2

```bash
cd /var/www/placeverify/admin
npm install
npm run build
sudo npm install -g pm2
pm2 start npm --name "placeverify-admin" -- start -- -p 3000
pm2 startup
pm2 save
```

### Step 5: Configure Nginx & SSL Certbot

Create `/etc/nginx/sites-available/placeverify`:

```nginx
server {
    server_name api.yourdomain.com;

    location /static/ {
        alias /var/www/placeverify/backend/staticfiles/;
    }

    location / {
        proxy_pass http://127.0.0.1:8000;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
    }
}

server {
    server_name admin.yourdomain.com;

    location / {
        proxy_pass http://127.0.0.1:3000;
        proxy_http_version 1.1;
        proxy_set_header Upgrade $http_upgrade;
        proxy_set_header Connection 'upgrade';
        proxy_set_header Host $host;
        proxy_cache_bypass $http_upgrade;
    }
}
```

Enable and acquire SSL certificates:
```bash
sudo ln -s /etc/nginx/sites-available/placeverify /etc/nginx/sites-enabled/
sudo nginx -t
sudo systemctl restart nginx
sudo certbot --nginx -d api.yourdomain.com -d admin.yourdomain.com
```

---

## Play Store Readiness

The project is fully prepared for Google Play Store publication:
- **Release Signing**: Configured in `android/app/build.gradle.kts` via `PLACEVERIFY_RELEASE_*` gradle properties.
- **R8 / ProGuard Optimization**: Enabled in `android/app/proguard-rules.pro`.
- **Privacy Policy**: Hosted at [docs/privacy-policy.html](file:///f:/Projects/PlaceVerify/docs/privacy-policy.html).
- **Data Safety**: Complete responses detailed in [docs/data-safety-checklist.md](file:///f:/Projects/PlaceVerify/docs/data-safety-checklist.md).
- **Store Listing**: Metadata, short & full descriptions in [docs/play-store-listing.md](file:///f:/Projects/PlaceVerify/docs/play-store-listing.md).
- **Release Checklist**: Step-by-step instructions in [docs/release-checklist.md](file:///f:/Projects/PlaceVerify/docs/release-checklist.md).

---

## License & University Attribution

Developed for **CSE226 College Android Project**, University Placement Cell.  
Distributed under the MIT License.

