# Finsight — Project Requirements (v1)

| | |
|---|---|
| **Status** | Draft |
| **Version** | 1.0 |
| **Date** | 26/12/2026 |
| **Release** | v1 (first release) |

---

## 1. Overview

Finsight is a self-hosted personal finance manager for tracking income, spending and savings across bank accounts and cash. It is a web app installed with Docker, either on the user's own computer (Windows, macOS or Linux) or on a server they control (for example a VPS). On a computer it is used from that computer; on a server with HTTPS it can be used from any device. It runs in the browser or as an installed Progressive Web App (PWA).

v1 is built for India: all amounts are in Indian Rupees (₹, INR) and follow Indian formatting conventions.

### 1.1 Goals
- Show at a glance where money comes from, where it goes, and how much is being saved.
- Track balances across multiple accounts (for example SBI, Bank of Baroda, cash) in one place.
- Keep financial data entirely under the user's control: no third-party cloud services and no bank credentials.
- Make day-to-day entry quick on both phone and desktop.
- Be easy for technical users to self-host with Docker.

### 1.2 Non-goals for v1
- Automatic bank syncing or connecting to bank accounts.
- Investment tracking.
- Multiple currencies.
- Non-technical installation (native installers, one-click setup).

---

## 2. Target users

| User | Description |
|---|---|
| **Primary** | A technically comfortable individual in India who self-hosts the app with Docker, on their own computer for use there or on a VPS or home server for use from laptop and phone. |
| **Secondary** | Friends and family with similar technical skills who run their own separate copy. |

Each install serves **one user** with one login. Users do not share data between installs.

---

## 3. Scope

### 3.1 In scope (v1)
1. Username and password authentication
2. Accounts
3. Transactions (income, expense, transfer)
4. Categories
5. Dashboard
6. Backup, restore and export
7. India localisation (INR, number grouping, dates)
8. Installable PWA with a responsive UI
9. Google Pay statement import (PDF)
10. Docker-based deployment on a computer (HTTP on localhost) or a server (optional reverse proxy with automatic HTTPS)

### 3.2 Out of scope (planned for later releases)
- Importing PDF statements other than Google Pay's
- CSV statement import, monthly budgets and savings goals (planned for v1.1, see [§11.1](#111-v11-requirements))
- `Credit card` and `Savings` account types (a savings account at a bank is recorded as `Bank`)
- Investments (stocks, mutual funds/SIPs, FDs, PPF, gold), dividends, returns
- Recurring transactions and bill reminders
- Offline entry with later sync
- Multiple users per install
- Two-factor authentication and single sign-on (OIDC)
- Automatic bank sync
- Multiple currencies
- Receipt scanning, attachments
- Tax reports
- Native mobile or desktop apps

---

## 4. Functional requirements

Requirement priorities: **Must** = required for v1 release, **Should** = expected in v1 but can slip.

### 4.1 Authentication (AUTH)

| ID | Requirement | Priority |
|---|---|---|
| AUTH-1 | On first run, when no user exists, the app shows a **setup screen** to create a username and password. All other screens are unavailable until setup is complete. | Must |
| AUTH-2 | Passwords must be at least 12 characters. | Must |
| AUTH-3 | Users sign in with username and password. All `/api/**` endpoints except login, setup status and setup require an authenticated session. | Must |
| AUTH-4 | Passwords are stored only as BCrypt hashes. | Must |
| AUTH-5 | Sessions use an `HttpOnly`, `SameSite=Strict` cookie. All cookies are also marked `Secure` when the request came over HTTPS, directly or through a reverse proxy. Write requests are protected against CSRF. | Must |
| AUTH-6 | Sessions expire after 30 minutes of inactivity unless **Remember me** is selected, which keeps the user signed in for 30 days. | Must |
| AUTH-7 | Users can sign out from any screen. | Must |
| AUTH-8 | Failed sign-ins are rate-limited per client IP (for example, after 5 failures in 15 minutes, further attempts are delayed). The account is never permanently locked. | Must |
| AUTH-9 | Users can change their password while signed in (current password required). | Should |
| AUTH-10 | A forgotten password can be reset by the server administrator with a documented command (for example `docker exec <container> reset-password`). There is no email reset. | Must |
| AUTH-11 | When the session expires, the UI redirects to the sign-in screen and returns the user to the page they were on after signing in. | Should |
| AUTH-12 | The setup screen also asks for a **setup code**, which the app writes to its log on startup while no user exists. This stops a stranger from claiming a new install. | Must |

### 4.2 Accounts (ACC)

| ID | Requirement | Priority |
|---|---|---|
| ACC-1 | Users can create accounts with a **name**, **type** and **opening balance** (which may be zero or negative). Types: `Bank`, `Cash`. | Must |
| ACC-2 | An account's current balance is calculated as: opening balance + income − expenses ± transfers. | Must |
| ACC-4 | Users can edit an account's name, type and opening balance. | Must |
| ACC-5 | An account with no transactions can be deleted. An account with transactions can only be **archived**: it is hidden from entry forms and left out of the accounts list total (ACC-6), but its history stays in reports and its balance in net worth (DASH-3). An archived account can be restored. | Must |
| ACC-6 | The accounts list shows each account's current balance and the total across all active accounts. | Must |
| ACC-7 | Account names must be unique. | Must |

### 4.3 Transactions (TXN)

| ID | Requirement | Priority |
|---|---|---|
| TXN-1 | Users can add a transaction of type **Income**, **Expense** or **Transfer**. | Must |
| TXN-2 | Income and expense transactions have: date, amount (greater than zero), account, category, and optional description and note. | Must |
| TXN-3 | Transfer transactions have: date, amount, source account, destination account (different from the source), and optional description and note. Transfers have no category and are **not** counted as income or spending. | Must |
| TXN-4 | Users can edit and delete any transaction. Deleting asks for confirmation. | Must |
| TXN-5 | The transaction list is sorted by date (newest first) and paginated. | Must |
| TXN-6 | The list can be filtered by date range, account, category and type, and searched by description or note. | Must |
| TXN-7 | Each transaction in the list shows date, description, category, account, and amount (income in green, expenses in red, transfers neutral). | Must |
| TXN-8 | A quick **Add transaction** action is available from every screen, as a floating button on small screens. | Must |
| TXN-9 | The add form remembers the last account used and defaults the date to today. Only the account's ID is kept on the device. | Should |
| TXN-10 | Transactions imported from a statement are marked as imported. | Should |

### 4.4 Categories (CAT)

| ID | Requirement | Priority |
|---|---|---|
| CAT-1 | Each category has a name and a kind: `Income` or `Expense`. | Must |
| CAT-2 | On first run the app creates a default set suited to India. **Income:** Salary, Business, Interest, Refunds, Gifts, Other income. **Expense:** Rent, Groceries, Dining out, Fuel, Transport, Utilities (electricity, water, gas), Mobile & internet, DTH, EMI, Insurance, Medical, Education, Shopping, Entertainment, Travel, Personal care, Household help, Donations, Fees & charges, Other. | Must |
| CAT-3 | Users can add, rename and delete categories. | Must |
| CAT-4 | A category in use cannot be deleted until its transactions are moved to another category of the same kind; the delete dialog offers this. | Must |
| CAT-5 | An **Uncategorised** category of each kind always exists and cannot be deleted. | Must |
| CAT-6 | Category names are unique within each kind. | Must |
| CAT-7 | Users can create a category while adding or editing a transaction, or reviewing a Google Pay import. It is selected at once, and what they have already entered is kept. | Should |

### 4.5 Dashboard (DASH)

| ID | Requirement | Priority |
|---|---|---|
| DASH-1 | The dashboard is the home screen after sign-in. | Must |
| DASH-2 | A period selector offers: this month (default), last month, a chosen month, this financial year (April–March) and a custom range. | Must |
| DASH-3 | Summary cards: **net worth** (sum of all account balances), **income**, **expenses** and **savings rate** for the selected period. | Must |
| DASH-4 | Savings rate = (income − expenses) ÷ income × 100. It shows "—" when income is zero. Transfers are excluded from income and expenses. | Must |
| DASH-5 | A chart shows spending by category for the selected period. Each category links to its transactions in that period. | Must |
| DASH-6 | A chart shows monthly income vs. expenses for the last 12 months. | Must |
| DASH-8 | A list shows the 5–10 most recent transactions. | Should |
| DASH-10 | Until the user has an account, the dashboard shows a welcome instead, with actions to add the first account or restore a backup. After that, and until there is a transaction, it also suggests adding one or importing a Google Pay statement. | Should |

### 4.6 Backup, restore and export (DATA)

| ID | Requirement | Priority |
|---|---|---|
| DATA-1 | Users can download a full **JSON backup** of all their data (accounts, transactions with their UPI transaction IDs, categories, remembered Google Pay account matches). The backup includes a format version. | Must |
| DATA-2 | Users can **restore** from a JSON backup. Restoring replaces all existing data, requires explicit confirmation, and is all-or-nothing. | Must |
| DATA-3 | Users can export transactions to **CSV**, using the current list filters. | Must |

### 4.7 Localisation (L10N)

| ID | Requirement | Priority |
|---|---|---|
| L10N-1 | All amounts are in INR and shown with the ₹ symbol and Indian digit grouping (for example ₹1,15,500.00). | Must |
| L10N-2 | Dates are shown as `DD/MM/YYYY`. | Must |
| L10N-3 | The financial year runs from 1 April to 31 March. | Must |
| L10N-4 | The app's time zone is `Asia/Kolkata`; it is configurable through an environment variable. | Must |
| L10N-5 | The UI language is English. | Must |

### 4.8 PWA and responsive UI (PWA)

| ID | Requirement | Priority |
|---|---|---|
| PWA-1 | The app has a web app manifest (name, icons, theme colour, standalone display) and can be installed on Android, iOS and desktop Chrome/Edge. | Must |
| PWA-2 | A service worker caches the app shell (HTML, JS, CSS, fonts, icons) so the app starts quickly. | Must |
| PWA-3 | The service worker **never caches `/api/**` responses**. No financial data is stored in browser storage. | Must |
| PWA-4 | When offline, the app shows a clear "You're offline" message instead of data. | Must |
| PWA-5 | When a new version is deployed, the app shows "A new version is available" with a **Reload** button. | Must |
| PWA-6 | All screens work on widths from 360 px (phones) to large desktop monitors. On phones, navigation uses a bottom bar or menu, and adding a transaction takes at most two taps from any screen. | Must |

### 4.9 Google Pay statement import (GPAY)

The layout was checked against a real statement from November 2026, which had only payments made. Its rows give the date, the time, `Paid to <name>`, `UPI reference number: <12 digits>` (the UPI transaction ID), `Paid by <bank> <last 4 digits>` and the amount. The wording of received payments and self transfers is still assumed. Rows with any other wording are listed as unreadable.

| ID | Requirement | Priority |
|---|---|---|
| GPAY-1 | Users can upload a monthly transaction statement PDF from Google Pay (India), up to 5 MB. | Must |
| GPAY-2 | The app reads each transaction's date, amount, direction (paid or received), payee or payer name, UPI transaction ID and bank account. | Must |
| GPAY-3 | The user matches each bank account named in the statement to an active Finsight account. The match is remembered for later imports and can be changed. | Must |
| GPAY-4 | Before importing, the app shows a review table with each row's date, description, category, account, amount and type, and any rows that could not be read with the reason. Nothing is saved until the user confirms. | Must |
| GPAY-5 | Money paid becomes an expense and money received becomes income. The payee or payer name becomes the description. A self transfer becomes a transfer if both its bank accounts are matched to different Finsight accounts; otherwise it is left out, with the reason. Converting any other imported row to a transfer is done afterwards by editing the transaction. | Must |
| GPAY-6 | Imported rows get the **Uncategorised** category. In the review table the user can set a category per row and leave out any row. | Must |
| GPAY-7 | The UPI transaction ID is stored with the transaction and kept when it is edited. A row whose ID is already stored is marked **already imported** and cannot be imported again. | Must |
| GPAY-8 | A row that matches a transaction without a UPI transaction ID (for example one entered by hand) on account, date, amount and type is flagged as a **possible duplicate** and skipped by default. The user can include it. | Must |
| GPAY-9 | After import, a summary shows how many rows were imported, skipped and could not be read. | Must |
| GPAY-10 | An import is all-or-nothing: if saving fails, no rows from that file are saved. | Must |
| GPAY-11 | A file that is not a Google Pay statement, is password-protected or has no readable text is rejected with a clear message. | Must |
| GPAY-12 | The PDF is processed on the server and is never stored, logged or sent anywhere else. | Must |
| GPAY-13 | If the statement shows total amounts paid and received, the app compares them with the rows it read, without self transfers, and warns about any difference. | Should |

---

## 5. Non-functional requirements

### 5.1 Security
| ID | Requirement |
|---|---|
| SEC-1 | By default the app is served over plain HTTP to the computer it runs on only. Access from any other device goes through an HTTPS reverse proxy: the optional bundled Caddy, which obtains and renews Let's Encrypt certificates automatically, or the user's own. |
| SEC-2 | The app's port is published only on `127.0.0.1`, never on all network interfaces. With the bundled Caddy, only ports 80 and 443 are reachable from outside. |
| SEC-3 | The app itself sends security headers, so they apply with any proxy or none: HSTS (over HTTPS only), Content-Security-Policy, X-Content-Type-Options, X-Frame-Options (or `frame-ancestors`), Referrer-Policy. |
| SEC-4 | Every API endpoint validates its input on the server. Error responses never include stack traces. |
| SEC-5 | No passwords, session IDs or financial data are written to logs. |
| SEC-6 | No data is sent to any third-party service. The app makes no outbound network calls. |
| SEC-7 | The README includes a VPS hardening checklist: firewall allowing only 22/80/443, SSH key login only, automatic security updates, off-server backups. |

### 5.2 Performance
| ID | Requirement |
|---|---|
| PERF-1 | The app stays responsive with at least 50,000 transactions. |
| PERF-2 | API responses for lists and dashboard data take under 500 ms on a 1 vCPU / 1 GB RAM VPS with 50,000 transactions. |
| PERF-3 | The installed PWA's first screen appears in under 2 seconds on a typical 4G connection. |
| PERF-5 | The whole stack runs within 1 GB of RAM. |
| PERF-6 | A Google Pay statement with 500 transactions is ready for review in under 10 seconds on a 1 vCPU / 1 GB RAM VPS. |

### 5.3 Reliability and data integrity
| ID | Requirement |
|---|---|
| REL-1 | Amounts are stored as whole paise (integers), never floating-point numbers. |
| REL-2 | Operations that change several records (transfers, imports, restores, category reassignment) are atomic. |
| REL-3 | Database schema changes are applied automatically on startup through versioned migrations. Upgrading never loses data. |
| REL-4 | Data is stored in a Docker volume and survives container restarts, image updates and re-creation. |
| REL-5 | The app is restarted automatically by Docker if it crashes (`restart: unless-stopped`). |
| REL-6 | A health-check endpoint is available for Docker. |

### 5.4 Usability and accessibility
| ID | Requirement |
|---|---|
| UX-1 | Supported browsers: current versions of Chrome, Edge, Firefox and Safari (iOS 16.4 or later). |
| UX-2 | The UI aims for WCAG 2.1 AA: keyboard navigation, visible focus, sufficient contrast, labelled form fields. Information is never conveyed by colour alone. |
| UX-3 | Forms show clear inline validation messages. |
| UX-4 | Destructive actions (delete, restore) always ask for confirmation. |
| UX-5 | The UI supports light and dark themes, following the device setting by default. |

### 5.5 Maintainability
| ID | Requirement |
|---|---|
| MNT-1 | The backend publishes an OpenAPI specification. Frontend TypeScript API types are generated from it. |
| MNT-2 | Backend business logic (balances, savings rate, Google Pay statement parsing, duplicate detection) has unit tests. API endpoints have integration tests. |
| MNT-3 | Code is in one repository with separate `finsight-backend/` and `finsight-frontend/` folders. |
| MNT-4 | The project builds and runs with a single `docker compose up` command. |
| MNT-5 | Every change is tested, built and scanned for vulnerabilities automatically before it is merged. |

---

## 6. Technology stack

### 6.1 Backend
| Area | Technology |
|---|---|
| Language | Java 17 (LTS) |
| Build | Maven |
| Framework | Spring Boot, Spring Web (REST) |
| Security | Spring Security (session-based authentication) |
| Database | SQLite via `sqlite-jdbc` |
| Data access | Spring Data JPA, Hibernate with the community SQLite dialect |
| Migrations | Flyway |
| CSV export | Apache Commons CSV |
| PDF text extraction | Apache PDFBox |
| Validation | Jakarta Bean Validation (`spring-boot-starter-validation`) |
| API documentation | springdoc-openapi |
| Testing | JUnit 5, Spring Boot Test, MockMvc |

### 6.2 Frontend
| Area | Technology |
|---|---|
| Build | Vite |
| Language | TypeScript |
| UI library | React |
| Styling | Tailwind CSS |
| Components | shadcn/ui |
| Routing | React Router |
| Server data | TanStack Query |
| Forms and validation | React Hook Form, Zod |
| Tables | TanStack Table |
| Charts | Recharts |
| Dates | date-fns |
| Money formatting | `Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR' })` |
| PWA | `vite-plugin-pwa` |
| API types | `openapi-typescript` |
| Testing | Vitest, React Testing Library |

### 6.3 Infrastructure
| Area | Technology |
|---|---|
| Containers | Docker, Docker Compose |
| Reverse proxy and HTTPS (optional) | Caddy (automatic Let's Encrypt certificates) |
| Continuous integration | GitHub Actions, Trivy, CodeQL, Dependabot |

---

## 7. Architecture and deployment

### 7.1 Architecture
```
 On a computer                On a server
 Browser / PWA                Browser / PWA on any device
       │                            │  HTTPS (443)
       │                            ▼
       │                  ┌────────────────────┐
       │                  │ Caddy (optional)   │  TLS
       │                  │ or your own proxy  │
       │                  └─────────┬──────────┘
       │  HTTP (127.0.0.1:8080)     │  HTTP (same machine)
       ▼                            ▼
 ┌────────────────────────────────────────────┐
 │   Spring Boot app (one JAR)                │
 │   • /api/**  → REST API                    │
 │   • /**      → React app (static)          │
 └─────────────────────┬──────────────────────┘
                       │
                       ▼
     SQLite file: /data/finsight.db (Docker volume)
```

- The React app and the API are served from the same origin, so no CORS configuration is needed.
- Unknown non-API paths return `index.html` so client-side routing works.
- SQLite runs in WAL mode with a connection pool of size 1 to avoid write-lock errors.

### 7.2 Repository layout
```
finsight/
├── .github/             CI workflow and Dependabot
├── docs/
├── finsight-backend/             Spring Boot (Maven)
├── finsight-frontend/            React + Vite
├── Dockerfile           multi-stage build
├── docker-compose.yml   app + optional Caddy
├── Caddyfile
└── README.md
```

### 7.3 Build
A multi-stage `Dockerfile`:
1. **Node stage:** installs frontend dependencies and runs `npm run build`.
2. **Maven stage:** copies the built frontend into Spring Boot's static resources and builds the JAR.
3. **Runtime stage:** a slim Eclipse Temurin JRE 17 image that runs the JAR as a non-root user.

### 7.4 Deployment
- `docker-compose.yml` defines two services, `app` and `caddy`, plus volumes for the app data and Caddy's certificates. `caddy` belongs to the Compose profile `https`, so it runs only when that profile is turned on.
- Configuration through environment variables (in a `.env` file):

| Variable | Purpose | Default |
|---|---|---|
| `PORT` | Port on `127.0.0.1` where the app is reachable | `8080` |
| `COMPOSE_PROFILES` | Set to `https` to run the bundled Caddy | Not set |
| `DOMAIN` | Public domain name for Caddy; required with the `https` profile | Not set |
| `TZ` | App time zone | `Asia/Kolkata` |
| `SESSION_TIMEOUT` | Idle session timeout | `30m` |
| `DATA_DIR` | Existing folder for the database and the remember-me key | `./data` (`/data` in Docker) |

- **Install on a computer:** install Docker (Docker Desktop on Windows and macOS), clone the repository, run `docker compose up -d`, open `http://localhost:8080` and complete the setup screen with the setup code from `docker compose logs app`. The app can be used only from that computer.
- **Install on a server:** as above, but first set `COMPOSE_PROFILES=https` and `DOMAIN` in `.env` and point the domain's DNS at the server. Then open `https://<DOMAIN>`.
- **Use your own reverse proxy:** leave the `https` profile off and forward HTTPS traffic to `127.0.0.1:8080`. The proxy must run on the same machine and set the `X-Forwarded-For` and `X-Forwarded-Proto` headers itself, replacing any sent by the client.
- **Phone access without a public server:** the README mentions a private VPN with HTTPS, such as Tailscale, as an alternative.
- **Update:** `git pull && docker compose up -d --build`. Migrations run automatically.
- **Images:** the app image is built on the user's machine from the `Dockerfile`; v1 publishes no ready-made images. The README explains how to add swap space on a 1 GB server, where the build could otherwise run out of memory.

### 7.5 Development
- Backend runs on `http://localhost:8080`; frontend dev server on `http://localhost:5173`.
- The Vite dev server proxies `/api/*` to the backend.

---

## 8. Data and API conventions

| Topic | Convention |
|---|---|
| Money | Stored and sent as integer **paise** (`long`), for example ₹1,250.50 = `125050`. Converted to rupees for display only. |
| Dates | Stored and sent as ISO `YYYY-MM-DD`. Shown as `DD/MM/YYYY`. |
| Timestamps | Stored in UTC; shown in the configured time zone. |
| API base path | `/api/v1` |
| Format | JSON |
| Errors | RFC 9457 Problem Details (`application/problem+json`) with field-level validation errors |
| Pagination | `page` and `size` query parameters; responses include total count |
| IDs | Numeric, generated by the database |

### 8.1 Database schema
The tables, constraints, indexes and initial migrations are defined in [SCHEMA.md](../schema/SCHEMA.md). The initial migration already creates the tables for budgets, savings goals and import profiles; they stay unused until v1.1. `V3` adds the UPI transaction ID and the remembered account matches for Google Pay import.

---

## 9. Assumptions

1. **One user per install.** Each install has exactly one login. Multiple users with separate data are out of scope for v1.
2. Self-hosters can use Docker. Those who use a server can also edit a `.env` file and configure DNS for a domain.
3. Google Pay statements are downloaded by the user as PDFs with selectable text. A change to Google's layout may require an app update.

---

## 10. Acceptance criteria for the v1 release

v1 is ready when:
1. All **Must** requirements in section 4 are implemented and pass their tests.
2. Fresh installs work by following only the README: on a 1 vCPU / 1 GB VPS (setup, HTTPS, sign-in) and on Windows, macOS and Linux computers (setup and sign-in over `http://localhost:8080`, including in Safari on macOS).
3. The app can be installed as a PWA from a server on an Android phone, an iPhone and a desktop browser, and from `localhost` on a desktop browser.
4. A backup taken on one install restores correctly on a fresh install.
5. Upgrading from one build to a newer one keeps all data.
6. A real Google Pay monthly statement imports correctly, and importing it again adds nothing.
7. The non-functional requirements in section 5 are met, including the performance targets with 50,000 transactions.

---

## 11. Future roadmap (after v1)

| Release | Candidate features |
|---|---|
| v1.1 | CSV statement import, monthly budgets and savings goals (specified in §11.1); recurring transactions and reminders; auto-categorisation rules for imports; ready-made import profiles for common Indian banks |
| v1.2 | Investments: holdings, manual prices, gain/loss, allocation; investments included in net worth |
| Later | Credit card and savings account types; two-factor authentication (TOTP); multiple users; offline entry with sync; bank PDF and Excel statement import; attachments; tax summaries |

### 11.1 v1.1 requirements

These features were moved out of v1. Their requirement IDs are unchanged. Here, **Must** and **Should** refer to the v1.1 release.

#### CSV import (IMP)

| ID | Requirement | Priority |
|---|---|---|
| IMP-1 | Users can upload a CSV statement (up to 5 MB) and choose the account it belongs to. | Must |
| IMP-2 | After upload, the app shows a preview of the first rows and lets the user map columns to: **date**, **description**, and either a single signed **amount** column or separate **debit** and **credit** columns. | Must |
| IMP-3 | The user picks the date format used in the file (for example `DD/MM/YYYY`, `DD-MM-YYYY`, `DD MMM YYYY`, `YYYY-MM-DD`). | Must |
| IMP-4 | The user can skip header rows and footer rows. Amounts containing commas, ₹ symbols or `Dr`/`Cr` suffixes are parsed correctly. | Must |
| IMP-5 | A column mapping can be saved as a named **import profile** (for example "SBI savings") and reused for later imports. | Must |
| IMP-6 | Before importing, the app shows a review table: each row's parsed date, description, amount and type, and any rows that failed to parse with the reason. | Must |
| IMP-7 | Rows that match an existing transaction in the same account with the same date, amount and description are flagged as **possible duplicates** and skipped by default. The user can include them. | Must |
| IMP-8 | Imported rows get the **Uncategorised** category. In the review table the user can set a category per row. | Must |
| IMP-9 | Credits become income and debits become expenses. Converting an imported row to a transfer is done afterwards by editing the transaction. | Must |
| IMP-10 | After import, a summary shows how many rows were imported, skipped as duplicates, and failed. | Must |
| IMP-11 | An import is all-or-nothing: if saving fails, no rows from that file are saved. | Must |

#### Budgets (BUD)

| ID | Requirement | Priority |
|---|---|---|
| BUD-1 | Users can set a monthly spending limit for any expense category. | Must |
| BUD-2 | A limit applies to every month from the month it is set until it is changed or removed. Changing a limit does not alter past months. | Must |
| BUD-3 | The budgets screen shows, for the selected month, each budgeted category's limit, amount spent, amount remaining and a progress bar. | Must |
| BUD-4 | Progress bars are coloured: normal below 80%, warning from 80% to 100%, over budget above 100%. | Must |
| BUD-5 | The screen shows totals: total budgeted, total spent, total remaining. | Must |
| BUD-6 | Unspent amounts do not carry over to the next month. | Must |

#### Savings goals (GOAL)

| ID | Requirement | Priority |
|---|---|---|
| GOAL-1 | Users can create a goal with a name, target amount and optional target date. | Must |
| GOAL-2 | Users record **contributions** to a goal (amount and date; negative for withdrawals). Progress is the sum of contributions. | Must |
| GOAL-3 | Each goal shows saved amount, target, percentage complete and a progress bar. If it has a target date, it also shows the monthly amount needed to reach the target in time. | Must |
| GOAL-4 | A goal reaching its target is marked **Completed**. Users can archive goals. | Must |
| GOAL-5 | Users can edit and delete goals and contributions. | Must |
| GOAL-6 | Goals are independent of accounts: contributions are records of intent, not money movements, and do not change account balances. | Must |

#### Additions to v1 features

| ID | Requirement | Priority |
|---|---|---|
| DASH-7 | A budget overview shows the current month's budgets that are at warning level or over budget. | Should |
| DASH-9 | A savings goals summary shows active goals and their progress. | Should |
| DATA-4 | The README documents how to back up the SQLite database file directly and how to schedule off-server backups. | Must |
| DATA-5 | Backups made by an older v1.x version can be restored into a newer version. | Must |
| DATA-6 | The JSON backup and restore also cover budgets, goals, contributions and import profiles. | Must |
| PERF-4 | A 5 MB CSV file imports in under 10 seconds. | Must |

MNT-2 also applies to the budget and CSV parsing logic.

#### Assumptions

- Bank statements can be exported as CSV from the bank's net-banking site. Bank statements in PDF or Excel format are not supported in v1.1.

#### Acceptance criteria

- A real SBI and a real Bank of Baroda CSV statement import correctly using saved profiles.
