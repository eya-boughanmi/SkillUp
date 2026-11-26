# SkillUp — Implementation status

_Last updated: 2026-11-26 · branch `develop` · nothing committed or pushed yet (waiting for approval)_

## 1. Initial audit (before this work)

| Area | Finding |
|---|---|
| Backend | Only `register/candidate`, `register/recruiter` and `login`. No session/JWT, so every endpoint was public. No jobs, applications, CV, ATS, admin, GitHub or assessment API. |
| Security | Login returned the user, and the frontend trusted `localStorage`. CORS was set per controller. Login checked the role *before* the password (account enumeration). DB credentials were hard-coded. |
| Database | Good team schema (`feature/database-ats`), but no Java entity used jobs, applications, CVs, ATS or psychometric tables. Nothing for experience, education, languages, notifications, GitHub, passports or sharing. The schema lived only in the untracked `SkillUp-Eya-Test/` clone. |
| Frontend | Every dashboard, job list and application page used hard-coded arrays. Admin login was blocked ("not configured yet"). No route guards. Several 0-byte placeholder files. "Forgot password" linked to a route that didn't exist. |
| Misc | Stray empty file `backend/profile.getCompany().getName())` (accidental shell redirect). Left untouched; safe to delete. |

## 2. Completed features (all connected to the database)

**Architecture and security**
- Stateless JWT (HS256, secret from env). Spring Security role rules: `/api/candidate/**`, `/api/recruiter/**`, `/api/admin/**`.
- Every request re-checks that the account is still active, so deactivation takes effect immediately.
- BCrypt passwords; generic auth errors; global CORS; JSON error handler that never leaks stack traces.
- PDF uploads are checked by magic bytes (`%PDF`), limited to 5 MB, protected against path traversal, and served only through authorised endpoints.
- Ownership checks everywhere: candidates own their data; recruiters see only their company's jobs and applications; admin-only actions.
- `DatabaseMigrator` applies additive SQL migrations once each (`schema_migrations`). `AdminBootstrap` creates the first admin from env vars.

**Candidate**
- Dashboard with real stats, a profile-completion checklist, and recommendations ranked by skill overlap.
- Profile CRUD: personal info, skills, experiences, education, languages.
- Up to 5 CVs: upload, replace, set primary, delete. A CV used in an application is archived, never lost.
- Job search with filters, sorting and pagination; job details with an explainable ATS preview; save jobs.
- Apply with optional consent checkboxes; applications list with timeline and withdraw.
- Notifications panel; settings (change password).

**Recruiter**
- Dashboard: KPIs, weekly chart, pipeline, top matches.
- Company and profile editing.
- Job CRUD with lifecycle DRAFT → PUBLISHED → CLOSED → ARCHIVED. Hard delete only for drafts without applications.
- Applications with filters (job, status, minimum score, text).
- Application detail: ATS breakdown, separate GitHub evidence score, shared passport and assessment (only with consent), CV, controlled status transitions with history and candidate notification, internal notes, ATS re-run.
- Candidate search, limited to the company's own applicants.

**Admin**
- Global dashboard with 6-month activity, statuses and top skills.
- Users: search, activate/deactivate as a soft delete, guarded against removing the last admin.
- Recruiter verification: view PDF, approve, or reject with a reason; the recruiter is notified.
- Companies; jobs moderation; applications list; categories CRUD; skills dictionary CRUD with ATS aliases (deletion blocked while a skill is in use).
- Assessment management: dimensions, questions, answer options, activation, results metadata and deletion.

**ATS (Java, PDFBox, no paid API)**
- Text extraction, then: contacts, sections (EN/FR), skills from the DB dictionary (ambiguous words count only inside the Skills section), dated experience ranges (merged, education excluded), and highest degree (including "Bac+N").
- CV quality score with recommendations.
- Job match = skills 50% + keywords 20% + experience 20% + education 10%. Non-applicable criteria are re-weighted. Every criterion comes with an explanation and the matched/missing items; results are stored in `job_matches` and `cv_analyses`.

**Digital Skill Passport (GitHub REST API)**
- Username validation; handles non-existent profiles, organisations and empty accounts.
- Paginated repositories (up to 300); deep analysis of recent repositories: language bytes, README, root files, and dependency files (package.json, pom.xml, composer.json, requirements.txt, pubspec.yaml, …).
- Rate-limit aware: reads the `X-RateLimit-*` headers and degrades to a partial analysis with a clear message.
- Evidence levels DETECTED / MULTIPLE_PROJECTS / STRONG_EVIDENCE, plus a confidence score with its sources. Stars are never used as proof of expertise.
- Activity indicators, separate GitHub-vs-job score, master sharing switch, revocable public link, per-company grants, field-level sharing toggles.

**Behavioural self-assessment**
- Questions are stored in the DB (10 dimensions, 30 statements, Likert options).
- Consent is required before starting; auto-saved progress and resume; validation; review screen before submit.
- Results are descriptive spectra (no global score, no label, no ranking): strengths, environments, suggestions.
- Sharing is opt-in per company and revocable; candidates can delete results.

**Design**
- Original palette kept exactly (navy `#17152F`, violet `#8065DF`, lavender, peach, coral).
- Shared UI kit (`components/ui`, prefix `sk-`): animated hero blobs, counters, score rings, progress bars, scroll reveals, page transitions, spring modals, toasts, playful loader, ATS scan animation, passport generation animation, assessment card transitions.
- `prefers-reduced-motion` is respected (`MotionConfig reducedMotion="user"` plus CSS). Role areas are lazy-loaded.

## 3. Tests actually executed (2026-11-26)

Environment: a scratch MariaDB 10.6 on port 3307 loaded with the team's `schema.sql` and `sample_data.sql`; backend on port 8091; Vite on port 5174. Your own XAMPP database was never touched.

| Suite | Result |
|---|---|
| `./mvnw test` (CvParser 4, JWT 3, status workflow 3, Spring context 2) | **12/12 passed** |
| Migration on the existing team schema (V001 skipped, V002 applied; records preserved) | passed |
| Migration on an empty DB (34 tables, 66 skills, 6 categories) | passed |
| End-to-end API script, 101 checks across the three role journeys: auth, 401/403, validation, CV upload and ATS, fake PDF rejection, GitHub valid/invalid/non-existent, assessment consent/resume/validation/submit, apply/duplicate, transitions, notes, sharing grant/revoke, recruiter isolation, admin verification/deactivation/taxonomy/questions, public passport link, withdraw, password change | **97/97** on the last run (101/101 on the run before; the last run hit GitHub's 60 requests/hour limit, which was handled with a clean 429, so the 4 passport-dependent checks were skipped) |
| Headless Chrome rendering of 29 pages across 3 roles, plus 2 route-guard checks (no JS errors, no failing API calls) | **31/31 passed** |
| Headless Chrome interactive flows: login through the form, job creation modal + publish, full assessment through the UI | **7/7 passed** |
| `npm run build`, ESLint on all new/changed files | passed, 0 errors |

Bugs found and fixed during testing: duplicate stopwords crashed startup; passport sharing ignored the consent given at apply time; `/auth/me` wiped the stored JWT on reload; CSS class collisions with `Home.css`; React hook-rule violations.

## 4. Remaining / known limitations
- **Password reset by email** is not implemented (it needs an SMTP service). The login page says to contact an admin.
- **GitHub without a token** is limited to 60 requests/hour per server; set `GITHUB_TOKEN` for demos.
- **Scanned (image-only) PDFs** have no text; the ATS flags them and recommends a text PDF. OCR is not included.
- The assessment questionnaire is an **unvalidated, non-clinical** instrument, and the UI says so.
- ESLint still reports pre-existing warnings in teammates' files (`components/common/*`, `candidate/Settings.jsx`, `Home.jsx:336`). They were not modified.
- Old static pages are no longer routed but were **kept** (teammates' work): `candidate/CandidateLayout.jsx`, `candidate/Settings.jsx`, `CandidatePlaceholder.jsx`, the 0-byte `Candidate*.jsx` files, and the old `*.css` of the replaced pages. Delete them only with the team's agreement.
- A full copy of `frontend/src` before this work is in `backup/frontend-src-before-integration-2026-11-26/` (git-ignored).

## 5. Exact next actions
1. Restart the backend that is running on port 8081 (it still runs the old code) with the env vars from `README.md` §1.
2. Set `SKILLUP_JWT_SECRET` and `GITHUB_TOKEN` for the demo.
3. Review the diff, then commit on a feature branch (not done: waiting for approval).
4. Optional: decide whether to delete the orphaned old pages, `SkillUp-Eya-Test/` and the stray backend file.

---

## 6. Functional audit of forms, validation and email confirmation (2026-11-26, second pass)

### Rules now enforced on both frontend and backend
Shared rules live in `frontend/src/utils/validation.js` and `backend/.../validation/Validators.java`.

| Rule | Where |
|---|---|
| **Tunisian phone**: `+216` + exactly 8 digits. Spaces, dots and dashes are tolerated while typing; `00216` is accepted. Stored as `+216XXXXXXXX` | candidate & recruiter registration, candidate profile, recruiter profile |
| **Email**: strict format, max 254, lower-cased, no `..`; duplicates refused case-insensitively | registration, admin search |
| **Password**: 8–72 chars (BCrypt limit), upper + lower + digit + special, no leading/trailing space, must not contain the email name, confirmation must match; on change it must differ from the current one | registration, account settings |
| **Names**: letters, spaces, apostrophes, hyphens (2–200) | registration, profiles |
| **URLs**: `http(s)://…` for website/logo; LinkedIn must point to linkedin.com | registration, company (recruiter & admin), candidate profile |
| **Experience**: end date required unless "current"; no future dates | candidate profile |
| **Languages**: letters only, capitalised, unique per candidate | candidate profile |
| **Skills**: no markup or special characters; case-insensitive duplicates merged | profile, jobs, admin dictionary |
| **Jobs**: 3-letter currency, required when a salary is given; no past deadline when set or changed; max ≥ min; location or remote | recruiter job form |
| **Admin**: skill category from a fixed list; assessment answer options validated (label required, score 1–5, ≤ 7 options) | admin |

### Email confirmation
- New accounts are created with `email_verified = 0`, and a single-use link valid for 24 h is sent.
- Only the token's SHA-256 hash is stored, and sending a new link invalidates the old ones.
- Login returns `403 EMAIL_NOT_VERIFIED`; the login page offers "Resend the confirmation link".
- Resend gives the same answer whether or not the account exists, and is throttled to 1 per minute.
- Recruiters must confirm their email **and** be approved by an admin.
- Admins can see the status, resend the link, or confirm an email manually (support case).
- Migration `V003__email_verification.sql` is additive. Existing accounts default to **confirmed**, so nobody is locked out.

### Other fixes
- Login no longer runs the strict email format check (an existing account with an unusual address can still sign in).
- Home "featured jobs" used the job title as React key, so two offers with the same title produced a duplicate-key error. It now uses the id.
- Errors carry an optional `code` so the UI can react (e.g. `EMAIL_NOT_VERIFIED`).

### Tests executed (second pass)
| Suite | Result |
|---|---|
| Backend unit tests (Validators 15, CvParser 4, JWT 3, status workflow 3) | **25/25** |
| Form/validation API suite (phones, emails, passwords, names, duplicates, email confirmation, profiles, recruiter flow, jobs, admin forms, permissions, DB persistence checks) | **99/99** |
| Previous end-to-end regression suite (adapted to valid `+216` phones and email confirmation) | **103/103** |
| Browser form tests (live errors, phone input filtering, success message, unverified login + resend, invalid/valid link, profile phone) | **12/12** |
| Browser page rendering 29 pages + 2 guards; interactive flows | **31/31**, **7/7** |
| `npm run build`, ESLint on changed files | pass |

### Remaining / notes
- See section 7 for email delivery.
- **Existing stored phone numbers are not rewritten** (no destructive update). 8-digit legacy numbers are pre-filled with `+216` in the forms. Other formats (e.g. a `+33` number in the sample data) must be corrected by the user at their next profile save.
- **Recruiters can still register under an existing company name** and join it. Admin verification of the authorisation document is the control for this.
- **Password reset by email** is still not implemented. The email infrastructure now exists, so it is the natural next step.
- No login rate limiting (brute force) yet.


---

## 7. Email delivery fix (2026-11-26, third pass)

**Root cause.** No SMTP server was configured: no `MAIL_*` variable existed, and Spring Boot does not read `.env` files. In that case the previous code wrote the link to the backend console and **still reported success**, so the UI said "link sent" although no email was ever sent.

**Fixes**
- `MailService` performs real SMTP sending only and returns the actual result. There is no simulated success any more.
  - STARTTLS (587) or SSL (465), with connection, read and write timeouts.
  - The sender defaults to the SMTP account.
  - Connection and authentication are checked at startup.
  - Failures are classified and logged with hints: credentials refused (app password), host not found, connection impossible, TLS required.
- Logs mask recipients (`a***@domain`) and never contain the SMTP password, the link or the token.
- The confirmation email is sent **after** the registration is committed. If sending fails, the account is kept, the link is invalidated, and the API returns `emailSent=false` with the reason.
- Resend now answers honestly:
  - **503** SMTP not configured (checked before any account lookup);
  - **502** provider failure;
  - **429** an email was already sent less than a minute ago (a *failed* attempt no longer blocks a retry; this bug was found during testing);
  - **200** otherwise (the same neutral answer for unknown or already-confirmed addresses).
- The admin "resend" action fails visibly when the email cannot be sent.
- Frontend: the registration success screen only says "we sent a link" when it was really sent; resend errors are displayed as errors (red, `role="alert"`).

**Tests (actually executed)**
- Local SMTP server **with authentication** (aiosmtpd), so SkillUp's real JavaMail client was exercised end to end:

| Scenario | Result |
|---|---|
| SMTP not configured | 7/7: honest error, no fake success, account kept and blocked |
| Wrong password | 8/8: the server log shows `AUTH … REJECTED`; startup check reports refused credentials; 502 |
| Server down | 7/7 |
| Correct configuration | 16/16: emails accepted by the server (`AUTH … accepted`); headers and link checked in the received `.eml`; the link from the received email confirms the account; login works; old link invalidated; no token or password in logs |

- Browser: unconfigured mode 3/3 (no false success, red resend error); working mode 4/4 (success message, email received, link clicked, login).
- Validation suite through the real SMTP path: 99/99. Unit tests: 25/25.
- **Not tested:** delivery to a real mailbox through Gmail/Outlook/Brevo, because it needs your credentials. The TLS paths (587/465) use standard JavaMail settings but were not exercised against a real provider.


---

## 8. Email verification removed — admin approval only (2026-11-26, fourth pass)

**Removed** (sections 6–7 about email confirmation and SMTP are obsolete):
- Backend: `MailService`, `EmailVerificationService`, `EmailVerificationToken`, `EmailVerificationTokenRepository`.
- Endpoints `POST /api/auth/verify-email`, `POST /api/auth/resend-verification`, `PUT /api/admin/users/{id}/email-verified`, `POST /api/admin/users/{id}/resend-verification`.
- The `EMAIL_NOT_VERIFIED` login check; `emailSent` / `emailError` response fields; the `spring-boot-starter-mail` dependency; all `MAIL_*` / `SKILLUP_FRONTEND_URL` settings.
- Migration script `V003__email_verification.sql` (removed from the migrator list).
- Frontend: the `/verify-email` page, the "Resend the confirmation link" button, the email-confirmation wording, and the admin email badges and actions.

**Approval workflow** (single source of truth: `RecruiterStatus` + `RecruiterStatusService`, computed from existing data with no new column):

| Latest authorisation document | users.is_active | Status | Access |
|---|---|---|---|
| PENDING | false | **PENDING** (every new registration) | blocked, `403 RECRUITER_PENDING` |
| APPROVED | true | **ACTIVE** | recruiter space |
| REJECTED | any | **REJECTED** | blocked, `403 RECRUITER_REJECTED` + reason |
| APPROVED | false | DEACTIVATED (existing admin deactivation) | blocked, `403 ACCOUNT_DISABLED` |
| PENDING | true | ACTIVE: legacy account activated before the approval screen existed (e.g. the demo recruiter). Kept so no existing recruiter is locked out | recruiter space |

- Enforced at **login** and on **every request** in the JWT filter, so a later rejection revokes an open session immediately.
- The admin UI cannot activate a pending or rejected recruiter: "Review request" points to *Verifications*, and the backend refuses with 409.
- Candidates receive a token at registration and land directly on their dashboard.

**Database**: no change, no deletion. On databases where the old V003 had already run, the column `users.email_verified` / `email_verified_at` and the table `email_verification_tokens` remain but are **unused**. The column has `DEFAULT 1`, so inserts are unaffected, and candidates left unconfirmed by the old feature can log in again.

**Tests executed**

| Suite | Result |
|---|---|
| Backend unit + context tests (incl. `RecruiterStatusTest` 5) | 33/33 |
| Approval scenarios API: candidate immediate access; legacy unconfirmed candidate; pending recruiter blocked; admin activation guard; approve → ACTIVE + job creation; reject (reason required) → REJECTED; approved-then-rejected session revoked; re-approval; deactivate/reactivate; admin access; role isolation; removed endpoints | 41/41 |
| End-to-end regression | 101/101 |
| Browser approval scenarios | 17/17 |
| Page rendering | 31/31 |
| Interactive flows | 7/7 |
| `npm run build`, ESLint on changed files | pass |
