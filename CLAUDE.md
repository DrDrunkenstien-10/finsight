# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What this is

Finsight is a self-hosted, single-user personal finance manager for India (INR only), to be deployed with Docker and used as a PWA.

**Current state:** `finsight-backend/` has the foundation (web server, SQLite with Flyway migrations, global exception handler), the authentication API (`auth` package), the categories API (`category` package, with default categories from `V2`), the accounts API (`account` package), the transactions API with CSV export (`transaction` package), the Google Pay statement import API (`gpay` package), the dashboard API (`dashboard` package), the backup and restore API (`backup` package) and serving of the built frontend (`common/web`), but no other features. `finsight-frontend/` has the app shell (navigation, theming, money/date helpers, API client, PWA support), the setup, sign-in and change-password screens (`src/auth`), the categories page (`src/categories`), the accounts page (`src/accounts`), the transactions pages with CSV export (`src/transactions`), the Google Pay import page (`src/import`), the dashboard (`src/dashboard`) and backup and restore on the settings page (`src/backup`). Budgets and goals have no pages until v1.1. The root has the `Dockerfile`, `docker-compose.yml` and `Caddyfile`. GitHub Actions (`.github/workflows/ci.yml`) tests, builds and scans every pull request. Some dependencies described in the docs don't exist yet. Check `pom.xml` or `package.json` before assuming a library is available.

The design is specified in two documents under `docs/`. Read the relevant section before implementing a feature:

- `docs/requirements/REQUIREMENTS.md`: requirements with IDs (`TXN-3`, `IMP-7`, ...), v1 scope and exclusions (§3), tech stack (§6), architecture (§7), API conventions (§8)
- `docs/schema/SCHEMA.md`: full SQL for the `V1` to `V3` Flyway migrations (§5–7), key queries (§4), required SQLite/JPA configuration (§8), design rationale (§9)

Before writing or changing backend code, also read `docs/coding-guidelines/BACKEND_CODING_GUIDELINES.md`. In short: a modular monolith with packages by feature (`transaction`, `dashboard`, ...), each with only the subpackages it needs (`controller`, `service`, `dto`, ...); thin controllers; one global exception handler; Javadoc on public classes and methods; unit and integration tests.

## Commands

Run from `finsight-backend/` (needs JDK 17+):

```bash
./mvnw test                                   # all tests
./mvnw test -Dtest=ClassName                  # one test class
./mvnw test -Dtest=ClassName#methodName       # one test method
./mvnw spring-boot:run                        # run the app
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev   # also publish the OpenAPI spec at /v3/api-docs
./mvnw clean package                          # build the JAR
```

To include the UI in the JAR, build the frontend and copy it into the backend's static resources (ignored by Git) before packaging:

```bash
rm -rf src/main/resources/static && cp -r ../finsight-frontend/dist src/main/resources/static
```

No linter or formatter is configured for the backend.

Run from `finsight-frontend/` (needs Node 24: `nvm use`):

```bash
npm ci                                        # install dependencies
npm run dev                                   # dev server on :5173
npm test                                      # all tests
npm test -- src/lib/money.test.ts             # one test file
npm run typecheck && npm run lint && npm run format:check
npm run format                                # apply Prettier
npm run build                                 # production build in dist/
npm run generate:api                          # API types; needs the backend running with the dev profile
```

Keep TypeScript on 5.9: `openapi-typescript` and `typescript-eslint` don't support 7 yet.

Run from the root (needs Docker):

```bash
docker compose up -d --build                  # the whole app on http://localhost:8080
docker compose logs app                       # includes the setup code
```

## Git workflow

- `main` must always build and pass tests. Don't commit to it directly; create a short-lived branch from an up-to-date `main`.
- Name branches `<type>/<short-description>` in kebab-case, with type `feature`, `fix`, `docs`, `refactor`, `test` or `chore`, for example `feature/csv-import`.
- Keep each branch to one feature or fix, and each commit to one logical change. Use imperative commit subjects ("Add account API") and mention requirement IDs (`ACC-5`) in the commit body where they apply.
- Before merging, bring the branch up to date with `main` and run the checks for each part you changed: `./mvnw test` for the backend; typecheck, lint, format check, tests and build for the frontend.
- Changes reach `main` only through a pull request whose checks pass (`backend`, `frontend`, `image` and CodeQL).
- Pin GitHub Actions to a full commit SHA, with the version in a comment.
- Commit, push and merge only when the user asks. Never force-push `main`.
- Delete the branch after it is merged.
- Never edit a Flyway migration that has been merged to `main`; add a new one. Check that its version number isn't already used on `main` before merging.

## Architecture

Optional Caddy (HTTPS, Compose profile `https`) → one Spring Boot JAR serving both the REST API (`/api/v1`) and the built React app as static files (unknown non-API paths return `index.html`) → a SQLite file on a Docker volume. Everything is same-origin, so there is no CORS setup. In development, Vite on `:5173` proxies `/api/*` to the backend on `:8080`. Frontend API types are generated from the backend's OpenAPI spec.

The folders are `finsight-backend/` and `finsight-frontend/` (REQUIREMENTS §7.2).

## Design rules that span the codebase

**Data formats**
- Money is integer paise (`long`) in the database, Java and the API. Convert to rupees only for display.
- Dates are ISO `YYYY-MM-DD` strings in storage and the API, and budget months are `YYYY-MM`. JPA needs `AttributeConverter`s for `LocalDate` and `YearMonth`: `sqlite-jdbc` otherwise writes epoch milliseconds, which the `CHECK` constraints reject.
- Timestamps are UTC. The app time zone defaults to `Asia/Kolkata`, and the financial year runs April–March.
- API errors use RFC 9457 Problem Details.

**Domain model**
- A transfer is a single `txn` row (`account_id` → `to_account_id`, no category), never two. Transfers don't count as income or spending.
- `amount` is always positive; `type` gives the direction. Account balances can be negative.
- v1 account types are only `BANK` and `CASH`. The `CHECK` in `V1` also allows `CREDIT_CARD` and `SAVINGS`; the application must reject them.
- Balances, goal progress and budget spending are calculated by queries, never stored.
- `budget` is a history: a month's limit is the latest row with `effective_from` on or before that month. A NULL limit means the budget was removed from that month on. Never rewrite earlier rows to change a current limit.
- Goal contributions don't affect account balances.
- There are no `user_id` columns, by design.
- Some rules can't be expressed in SQLite and must be enforced in the application: the category kind must match the transaction type, budgets are only for `EXPENSE` categories, and new transactions can't use archived accounts.

**SQLite and persistence**
- Flyway owns the schema (`ddl-auto=none`). All tables are `STRICT`.
- `foreign_keys=true` must be set on every connection, with WAL mode and a Hikari pool size of 1. With a single connection, anything that needs a second one while a transaction is open (such as `REQUIRES_NEW`) will block.

**Security and privacy**
- Session-cookie authentication with CSRF protection, not JWT. Cookies are `Secure` only when the request came over HTTPS (AUTH-5).
- The app sends its own security headers (`SecurityConfig`). The Content-Security-Policy allows only same-origin resources and no inline scripts.
- The app makes no outbound network calls, and financial data must not appear in logs.
- The service worker must never cache `/api/**`, and no financial data goes in browser storage.
