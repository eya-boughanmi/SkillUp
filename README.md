# SkillUp — intelligent recruitment platform

React 19 (Vite) · Spring Boot 4.1 (Java 17) · MySQL / MariaDB · REST + JWT

SkillUp connects candidates and recruiters with:

- an **explainable ATS** that reads PDF CVs and scores candidates against a job's requirements;
- the **SkillUp Digital Skill Passport**, built from public GitHub repositories;
- an optional, non-clinical **working-styles self-assessment**.

Scores support human decisions. Nothing in SkillUp rejects or ranks a candidate automatically.

**Production deployment** (Railway backend + MySQL, Render frontend): see [DEPLOYMENT.md](DEPLOYMENT.md).

---

## 1. Start the application

### Prerequisites
- Java 17+ (Maven wrapper included, no Maven install needed)
- Node.js 20+
- MySQL 8 or MariaDB 10.6+ (XAMPP works), running on `localhost:3306`

### Backend (port 8081)
```bash
cd backend
# Windows PowerShell
$env:SKILLUP_ADMIN_EMAIL="admin@skillup.local"; $env:SKILLUP_ADMIN_PASSWORD="ChangeMe123"; $env:SKILLUP_JWT_SECRET="<32+ random characters>"
./mvnw spring-boot:run
# Git Bash / macOS / Linux
SKILLUP_ADMIN_EMAIL=admin@skillup.local SKILLUP_ADMIN_PASSWORD=ChangeMe123 SKILLUP_JWT_SECRET=<32+ chars> ./mvnw spring-boot:run
```
On startup the backend:
1. creates the `skillup` database if it does not exist;
2. applies the SQL migrations in `backend/src/main/resources/db/migration` once each, tracked in `schema_migrations`. See §4.
3. creates the first administrator from `SKILLUP_ADMIN_EMAIL` / `SKILLUP_ADMIN_PASSWORD`, but only if no admin exists yet.

### Frontend (port 5173)
```bash
cd frontend
npm install
npm run dev
```
Open http://localhost:5173. If the backend is not on `http://localhost:8081`, create `frontend/.env.local` containing `VITE_API_URL=http://host:port`.

### Optional demo data
`database/sample_data.sql` (from the team's `feature/database-ats` branch) adds companies, published jobs and two demo accounts (`candidate.demo@skillup.test` and `recruiter.demo@novalabs.test`, password `Demo@12345`):
```bash
mysql -u root skillup < database/sample_data.sql
```

---

## 2. Environment variables

All variables are optional. See `backend/.env.example` for the full list.

| Variable | Default | Purpose |
|---|---|---|
| `DB_URL` / `DB_USERNAME` / `DB_PASSWORD` | `jdbc:mysql://localhost:3306/skillup`, `root`, empty | Database connection |
| `SKILLUP_JWT_SECRET` | random at each start | JWT signing key (≥ 32 chars). **Set it**, otherwise every restart logs users out |
| `SKILLUP_JWT_EXPIRATION_HOURS` | `12` | Session length |
| `SKILLUP_ADMIN_EMAIL` / `SKILLUP_ADMIN_PASSWORD` | — | First admin account (created once) |
| `GITHUB_TOKEN` | — | GitHub API token (raises the limit from 60 to 5,000 requests/hour) |
| `GITHUB_MAX_DEEP_REPOS` | `12` | Repositories analysed in depth per sync |
| `SKILLUP_CORS_ORIGINS` | `http://localhost:5173,…` | Allowed frontend origins |
| `SKILLUP_UPLOAD_DIR` | `uploads` | Where PDFs are stored (never served publicly) |
| `SKILLUP_DB_AUTO_MIGRATE` | `true` | Set `false` to apply the SQL scripts manually |
| `VITE_API_URL` (frontend) | `http://localhost:8081` | Backend URL |

No secret is hard-coded in the source.

---

### Account approval (no email)
SkillUp does not send any email and needs no SMTP configuration.
- **Candidates** can use their space immediately after registering (they are signed in automatically).
- **Recruiters** start as **PENDING** and cannot sign in until an administrator reviews their authorisation document in *Admin → Verifications*. **Approve** makes the account **ACTIVE**; **Reject** (with a reason) makes it **REJECTED**, and the recruiter sees that reason when they try to sign in. *Admin → Users* shows each recruiter's status and keeps the existing activate/deactivate actions (deactivating an approved recruiter shows as DEACTIVATED).

## 3. GitHub API configuration (Digital Skill Passport)

The passport works **without any configuration**, but GitHub allows only 60 unauthenticated requests per hour per server IP. One sync uses about 4 requests per repository analysed in depth. Without a token the backend therefore analyses the most recent repositories in depth and reads the others from metadata only, and it tells the candidate when the quota is low.

For real use, create a token:
1. GitHub → *Settings → Developer settings → Personal access tokens → Fine-grained tokens → Generate new token*.
2. Repository access: **Public repositories (read-only)**. No other permission is needed.
3. Start the backend with `GITHUB_TOKEN=<token>`.

The token stays on the server and is never sent to the browser. SkillUp only reads public data.

---

## 4. Database & migrations

- `V001__base_schema.sql` is the team's schema. It **only runs on an empty database**; on an existing database it is just marked as applied.
- `V002__skillup_platform.sql` is **additive only**: `CREATE TABLE IF NOT EXISTS`, conditional `ADD COLUMN`, `INSERT IGNORE`, plus one `MODIFY` that makes `psychometric_results.completed_at` nullable and keeps its values. It never drops a table and never deletes a row.
- New tables: candidate experiences, educations and languages; notifications; application status history; GitHub profiles and repositories; skill passports and passport skills; sharing permissions; assessment dimensions and answer options.
- It also seeds a 66-skill dictionary with ATS aliases and the default 30-statement assessment.

To apply the scripts by hand, set `SKILLUP_DB_AUTO_MIGRATE=false` and run them in order with the `mysql` client.

---

## 5. Demo script

1. **Admin**: log in with the bootstrap admin (*Admin* tab on the login page).
2. **Recruiter**: register as a recruiter with a PDF authorisation document. Login shows "Account awaiting approval".
3. **Admin** → *Verifications*: open the PDF and approve. The recruiter is notified.
4. **Recruiter**: complete *Company & Profile*, then *My Jobs* → *New job offer* with required skills, minimum years and education → *Save & publish*.
5. **Candidate**: register, then fill *My Profile & CV* (skills, experience, education, languages) and upload a PDF CV. The ATS analysis appears with recommendations.
6. **Candidate** → *Skill Passport*: enter a GitHub username to generate the passport, then turn on sharing.
7. **Candidate** → *Working Styles*: give consent, answer, review and submit to get descriptive results.
8. **Candidate** → *Find Jobs* → open the offer to see the explainable match preview → *Apply*, ticking "share passport" and "share self-assessment".
9. **Recruiter** → *Applications* → open the application. It shows the ATS breakdown (criteria, weights, matched and missing skills), the separate GitHub evidence score, the shared passport and assessment, the CV and internal notes. Move it through the pipeline; the candidate is notified at each step.
10. **Candidate** → *My Applications*: the timeline updates. Revoking sharing immediately removes the recruiter's access.

More detail is in `IMPLEMENTATION_STATUS.md`.
