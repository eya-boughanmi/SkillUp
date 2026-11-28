# SkillUp — Production deployment (Railway + Render)

This guide deploys the `main` branch:

| Part | Host | What runs there |
|---|---|---|
| Backend (Spring Boot 4.1, Java 17) | **Railway** | Docker image built from `backend/Dockerfile` |
| Database (MySQL 8) | **Railway** | Railway's MySQL service, in the same project |
| Frontend (React 19 + Vite 8) | **Render** | Static site described by `render.yaml` |

```
Browser ──HTTPS──> Render static site (index.html + JS)
   │
   └──HTTPS (fetch + JWT)──> Railway backend ──private network──> Railway MySQL
                                   │
                                   └── /data volume (uploaded PDFs: CVs, company documents)
```

The frontend calls the backend directly (CORS). The backend accepts only the origins listed in `SKILLUP_CORS_ORIGINS`.

---

## 1. Costs (checked 27 Nov 2026 on the official pricing pages; confirm before you subscribe)

**Railway**
- **Trial:** a one-time $5 credit for 30 days, no card needed. Services stop when the 30 days end or the $5 runs out.
- **Free plan:** $1 of usage per month. Each service is limited to 0.5 GB RAM and sleeps after a few idle minutes. The plan allows 1 project, 3 services and **1 volume of 0.5 GB**.
- **Hobby:** $5 per month, which includes $5 of usage. Services are always on. You get volumes up to 5 GB each.
- **Usage prices:** RAM $10 per GB-month, CPU $20 per vCPU-month, volumes $0.15 per GB-month, egress $0.05 per GB. Builds are free.

**Render**
- A static site is free on the Hobby workspace plan.
- Included each month: 5 GB of bandwidth (then $0.15 per GB) and 500 build minutes.
- Without a payment method, Render does not bill. Exceeding the bandwidth suspends the free services. Exceeding the build minutes blocks new builds, but the site stays online.
- One SkillUp visit downloads about 170 KB of compressed JavaScript. 5 GB is enough for tens of thousands of first visits.

**What to expect for SkillUp:** the Java backend uses about 300–400 MB of RAM and MySQL about 350–450 MB. Kept always on, that is roughly **$7–9 of Railway usage per month**.
- **Trial:** enough for about 2–3 weeks of a demo.
- **Free plan ($1):** not enough for a JVM plus MySQL. It also allows only one volume, which MySQL needs. Uploaded PDFs would therefore sit on the container's temporary disk and be **lost at every redeploy**.
- **Hobby ($5 + about $2–4 of overage):** the reliable option. Choosing it is your decision. Nothing in this guide subscribes you to anything.

Optional safeguard on Hobby: Workspace → Usage → set a **usage limit** (hard cap) so the bill can never exceed the amount you choose.

---

## 2. What the repository provides

| File | Role |
|---|---|
| `backend/Dockerfile` | Two-stage build (Maven → JRE 17). Sets `SPRING_PROFILES_ACTIVE=prod`, `TZ=Africa/Tunis` and a JVM capped for a 512 MB container. |
| `backend/.dockerignore` | Keeps `target/`, `uploads/` and `.env*` out of the image. |
| `backend/railway.json` | Railway config as code: Dockerfile builder, health check `/api/public/health`, restart on failure. |
| `backend/src/main/resources/application-prod.properties` | Production profile: MySQL dialect, required DB variables (no localhost fallback), small connection pool, no SQL logs, graceful shutdown, proxy headers. |
| `ProductionGuard.java` | Under the `prod` profile, **refuses to start** in three cases: the JWT secret is missing or under 32 characters; `SKILLUP_CORS_ORIGINS` is empty, not `https://` or `*`; `DB_URL` is empty or localhost. Only variable names are logged, never values. |
| `HealthController.java` | `GET /api/public/health` returns `{"status":"UP","database":"UP"}`. It returns HTTP 503 while migrations run or when the DB is unreachable. |
| `render.yaml` | Render Blueprint: static site, `rootDir: frontend`, SPA rewrite `/* → /index.html`, security headers, `VITE_API_URL` prompted (not committed). |
| `frontend/src/services/api.js` | Reads `VITE_API_URL` at build time. The `localhost:8081` fallback exists **only in `npm run dev`**. |

Local development is unchanged: `mvnw spring-boot:run` (MariaDB, port 8081) and `npm run dev` (port 5173) work as before.

---

## 3. Environment variables

### Backend (Railway service variables)

| Variable | Required | Value / description |
|---|---|---|
| `DB_URL` | yes | `jdbc:mysql://${{MySQL.MYSQLHOST}}:${{MySQL.MYSQLPORT}}/${{MySQL.MYSQLDATABASE}}?useUnicode=true&characterEncoding=UTF-8&connectionTimeZone=%2B01:00&forceConnectionTimeZoneToSession=true` |
| `DB_USERNAME` | yes | `${{MySQL.MYSQLUSER}}` |
| `DB_PASSWORD` | yes | `${{MySQL.MYSQLPASSWORD}}` |
| `SKILLUP_JWT_SECRET` | yes | 32+ random characters (generate it, §4.3). Changing it signs everyone out. |
| `SKILLUP_CORS_ORIGINS` | yes | Your Render URL, e.g. `https://skillup-frontend.onrender.com` (comma-separated if several; https only). |
| `SKILLUP_ADMIN_EMAIL` | first boot | Email of the first administrator (created only if no ADMIN exists). |
| `SKILLUP_ADMIN_PASSWORD` | first boot | 8+ characters, chosen by you. You can delete this variable after the first successful start. |
| `SKILLUP_UPLOAD_DIR` | recommended | `/data/uploads`, with a volume mounted at `/data` (§4.4). |
| `GITHUB_TOKEN` | optional | Fine-grained token with **no permissions** (raises the GitHub limit from 60 to 5000 requests per hour). |
| `SKILLUP_JWT_EXPIRATION_HOURS` | optional | Default 12. |
| `DB_POOL_SIZE` | optional | Default 5. |
| `SKILLUP_DB_AUTO_MIGRATE` | optional | Default `true` (additive migrations at startup, see §6). |

`PORT` is injected by Railway (the app listens on it). `SPRING_PROFILES_ACTIVE=prod` is already set in the Dockerfile. The `${{MySQL.…}}` values are Railway *reference variables*. Type them exactly like that, and Railway substitutes them (if your database service has another name than `MySQL`, use that name).

`%2B01:00` is the URL-encoded `+01:00`. Tunisia is UTC+1 all year, so stored dates match local time, as they do in development.

### Frontend (Render environment)

| Variable | Value |
|---|---|
| `VITE_API_URL` | Your Railway backend URL, e.g. `https://skillup-backend-production.up.railway.app` (no trailing slash). Read **at build time**: after changing it, redeploy. |
| `NODE_VERSION` | `22` (set by `render.yaml`; Vite 8 needs Node ≥ 20.19). |

Never put a secret in a `VITE_` variable: it ends up in the public JavaScript.

---

## 4. Railway: database + backend

### 4.1 Create the project and MySQL
1. Open <https://railway.com> → **Login with GitHub** (a GitHub-connected account gets the *full* trial).
2. **New Project** → **Deploy a template** → search **MySQL** → **Deploy**. A service named `MySQL` appears, with its own volume.
3. Do not import any SQL into it. The backend creates the schema on its first start (§6).

### 4.2 Create the backend service
1. In the same project: **+ Create** → **GitHub Repo** → `eya-boughanmi/SkillUp` (authorize Railway on the repo if asked).
2. Open the new service → **Settings**:
   - **Source → Branch:** `main`
   - **Source → Root Directory:** `/backend`
   - **Config-as-code → Railway Config File:** `/backend/railway.json` (the path is from the repository root)
   - Builder: *Dockerfile* (taken from `railway.json`)
3. **Settings → Networking → Generate Domain**. Copy the URL (e.g. `https://skillup-backend-production.up.railway.app`); this is the value for `VITE_API_URL`.

### 4.3 Variables
Service → **Variables** → **Raw Editor**, paste and fill in the values in angle brackets:
```
DB_URL=jdbc:mysql://${{MySQL.MYSQLHOST}}:${{MySQL.MYSQLPORT}}/${{MySQL.MYSQLDATABASE}}?useUnicode=true&characterEncoding=UTF-8&connectionTimeZone=%2B01:00&forceConnectionTimeZoneToSession=true
DB_USERNAME=${{MySQL.MYSQLUSER}}
DB_PASSWORD=${{MySQL.MYSQLPASSWORD}}
SKILLUP_JWT_SECRET=<paste the generated secret>
SKILLUP_CORS_ORIGINS=https://<your-render-site>.onrender.com
SKILLUP_ADMIN_EMAIL=<your admin email>
SKILLUP_ADMIN_PASSWORD=<a strong password you choose>
SKILLUP_UPLOAD_DIR=/data/uploads
```
Generate the JWT secret **on your PC** (PowerShell). Copy the output straight into Railway; do not save it anywhere else:
```powershell
$b = New-Object byte[] 48; [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b); [Convert]::ToBase64String($b)
```
If you do not know the Render URL yet, use the name you will give the site (`https://skillup-frontend.onrender.com`). Correct it after §5 if Render assigns a different one.

### 4.4 Persistent uploads (volume)
Service → right-click / **+ Create → Volume** → attach to the backend service, mount path **`/data`**.
- On **Hobby**, that is a second volume (MySQL has its own).
- On **Trial/Free**, only one volume is allowed. Without it, uploaded PDFs are lost at each redeploy, while database records survive. Applications then show "file missing" for older CVs.

The container runs as root, so it can write to the volume without extra settings.

### 4.5 Deploy and check
Railway builds automatically. The first build takes about 3–5 minutes; the first start about 30 s plus migrations.
- **Deployments → View logs**. You should see, in order:
  - `The following 1 profile is active: "prod"`
  - `Configuration de production vérifiée`
  - `Application de la migration V001…` and `V002…`
  - `Compte administrateur initial créé`
- Open `https://<backend-url>/api/public/health`. It should return `{"status":"UP","database":"UP"}`.
- If the logs show `Configuration de production invalide : …`, the message names the variable to fix.

---

## 5. Render: frontend

1. Open <https://dashboard.render.com> → sign in with GitHub.
2. **New + → Blueprint** → select `eya-boughanmi/SkillUp`, branch `main`. Render reads `render.yaml` and proposes the static site `skillup-frontend`.
3. When asked for **`VITE_API_URL`**, paste the Railway backend URL from §4.2 (no trailing slash) → **Apply**.
4. After the build (`npm ci && npm run build`, published folder `frontend/dist`), copy the site URL shown at the top (`https://skillup-frontend.onrender.com` or with a suffix).
5. If that URL differs from what you put in `SKILLUP_CORS_ORIGINS`, update the variable in Railway. Railway redeploys automatically.

*Manual alternative (without Blueprint):* **New + → Static Site**, with these settings:
- Root Directory `frontend`
- Build Command `npm ci && npm run build`
- Publish Directory `dist`
- Environment `VITE_API_URL` = backend URL
- **Redirects/Rewrites:** Source `/*`, Destination `/index.html`, Action **Rewrite**

---

## 6. Database schema and migrations

- The schema is managed by `DatabaseMigrator`, which runs at every start:
  - `V001__base_schema.sql` runs only if the `users` table does not exist.
  - `V002__skillup_platform.sql` is additive: `CREATE TABLE IF NOT EXISTS`, conditional `ADD COLUMN`, `INSERT IGNORE`.
  - Each script is recorded in `schema_migrations` and never runs twice.
  - **No `DROP`, `TRUNCATE` or `DELETE`.** Hibernate never alters tables (`ddl-auto=none`).
- On an empty Railway database, the first start creates the tables, the job categories, the skills dictionary and the behavioural questionnaire. It creates **no demo users**.
- `database/sample_data.sql` contains demo accounts with a public password. It is **for local development only: never import it into production.**
- Production starts as a **new, empty database**: it is *not* a copy of your local XAMPP data. To move existing local data, ask first. The procedure is a `mysqldump` from MariaDB, a review, then an import into a backup-protected database; it is a separate, deliberate operation.
- To apply future scripts manually instead of at startup: set `SKILLUP_DB_AUTO_MIGRATE=false`, back up (§7), run the script, insert its name into `schema_migrations`, then redeploy.

Validated locally on **MySQL 8.0.35** (the engine Railway runs) with the `prod` profile:
- Both migrations applied on an empty database, with utf8mb4 tables.
- A restart re-ran nothing and created no second admin.

---

## 7. Backups

**Before any risky operation** (manual migration, data import), and regularly:
1. Railway → MySQL service → **Settings → Networking → TCP Proxy** (enable if needed). Note the public host and port. The password is in the **Variables** tab (`MYSQLPASSWORD`); copy it from there and never paste it into chat or files that are committed.
2. On your PC, with a MySQL 8 client:
   ```powershell
   mysqldump --single-transaction --no-tablespaces --routines -h <proxy-host> -P <proxy-port> -u root -p railway > skillup-backup-YYYY-MM-DD.sql
   ```
   (`-p` with no value prompts for the password, so it does not stay in the history.)
3. Keep the file **outside the Git repository** (backups contain personal data and password hashes).
4. Disable the TCP proxy afterwards if you do not need it (it exposes the DB to the internet, protected by its password).

Also check whether your plan offers Railway **volume backups** (MySQL service → *Backups*) and schedule them if so. Uploaded PDFs live in the backend volume. To back them up, use the volume backups or download them through the application.

---

## 8. Post-deployment checks

| # | Check | How |
|---|---|---|
| 1 | Frontend loads | Open the Render URL |
| 2 | Backend + DB | `<backend>/api/public/health` returns `UP/UP` |
| 3 | Front ↔ back, CORS | Browser DevTools → Network: calls go to the Railway URL, no CORS error |
| 4 | Admin | Log in with role *Admin* using `SKILLUP_ADMIN_EMAIL` |
| 5 | Candidate | Register (Tunisian phone `+216` + 8 digits). You land on the dashboard immediately. |
| 6 | Recruiter | Register with a PDF. Login says *awaiting approval*. Admin → Verifications → Approve. The recruiter can now log in. |
| 7 | Jobs | Recruiter creates and publishes a job; it appears on `/jobs` |
| 8 | CV + ATS | Candidate uploads a PDF CV. The analysis shows a score; the candidate applies. |
| 9 | Recruiter ATS | The recruiter sees the application, downloads the CV and changes its status |
| 10 | Roles | A candidate opening `/admin/dashboard` is redirected; the API answers 403 |
| 11 | Refresh | Press F5 on `/candidate/dashboard` and open a direct link such as `/jobs`; both work |
| 12 | Secrets | Railway logs and the JS bundle contain no password or secret |

An automated version of these checks was run before deployment against a local production-profile backend on MySQL 8:
- **33/33** API checks: health, CORS allowed/refused, no demo accounts, full candidate, recruiter and admin flow, ATS, file storage, 401/403 rules, no stack traces.
- **14/14** browser checks on the production build: SPA direct URLs, refresh, three role logins, no JavaScript errors.

---

## 9. Troubleshooting

| Symptom | Cause / fix |
|---|---|
| Railway logs: `Configuration de production invalide : …` | The message names the variable: JWT secret too short, CORS not `https://`, or `DB_URL` missing or localhost. |
| `Communications link failure` | `DB_URL` reference variables are misspelled, or the MySQL service has another name: use `${{<ServiceName>.MYSQLHOST}}`. |
| Health check fails during the first deploy | Migrations are still running (health returns 503 meanwhile); `railway.json` allows 180 s. Look for SQL errors in the logs. |
| Browser: *Cannot reach the SkillUp server* | `VITE_API_URL` is missing or wrong in Render. Fix it, then **Manual Deploy → Clear build cache & deploy**. |
| Browser console: CORS error | `SKILLUP_CORS_ORIGINS` must equal the Render URL exactly: `https://`, no trailing slash. |
| 404 when refreshing a page on Render | The rewrite rule `/* → /index.html` is missing (§5 manual alternative). |
| Everyone is logged out after a redeploy | `SKILLUP_JWT_SECRET` changed or is missing. |
| Uploaded CVs gone after redeploy | No volume at `/data`, or `SKILLUP_UPLOAD_DIR` is not `/data/uploads` (§4.4). |
| Backend killed / restarts (OOM) | Raise the service memory, or lower `JAVA_OPTS` `MaxRAMPercentage`. |
| Admin not created | `SKILLUP_ADMIN_*` missing at the first start, the password is under 8 characters, or an ADMIN already exists. |

---

## 10. Redeploying

- Merge or push to `main` and both platforms redeploy automatically (Railway: backend; Render: frontend).
- Railway: **Deployments → ⋮ → Redeploy**, or **Rollback** to a previous successful deployment.
- Render: **Manual Deploy → Deploy latest commit**, or **Rollback** in *Events*.
- Changing a Railway variable redeploys the backend. Changing `VITE_API_URL` needs a Render rebuild.

---

## 11. Security checklist

- [ ] `SKILLUP_JWT_SECRET`: 32+ random characters, only in Railway variables.
- [ ] `SKILLUP_CORS_ORIGINS` contains only the Render URL (https).
- [ ] Admin password is strong. `SKILLUP_ADMIN_PASSWORD` is deleted from Railway after the first start.
- [ ] `database/sample_data.sql` is **not** imported (it contains demo accounts with a known password).
- [ ] No `.env` file committed (`.gitignore` covers `.env` and `.env.*`, except `.env.example`).
- [ ] MySQL TCP proxy disabled when not in use. The backend talks to MySQL over Railway's private network.
- [ ] `GITHUB_TOKEN`, if any, has **no** permissions.
- [ ] Backups (§7) taken before any manual database operation.
- [ ] Railway usage limit set if you are on a paid plan.
