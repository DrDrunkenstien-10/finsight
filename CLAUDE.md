# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What this is

Finsight is a self-hosted, single-user personal finance manager for India (INR only), to be deployed with Docker and used as a PWA.

**Current state:** `finsight-backend/` is a bare Spring Boot skeleton (only `spring-boot-starter`, so it starts and exits; no web server yet). The frontend, Docker files, migrations and most dependencies described in the docs don't exist yet. Check `pom.xml` before assuming a library is available.

The design is specified in two documents under `docs/`. Read the relevant section before implementing a feature:

- `docs/requirements/REQUIREMENTS.md`: requirements with IDs (`TXN-3`, `IMP-7`, ...), v1 scope and exclusions (§3), tech stack (§6), architecture (§7), API conventions (§8)
- `docs/schema/SCHEMA.md`: full SQL for the `V1` and `V2` Flyway migrations (§5–6), key queries (§4), required SQLite/JPA configuration (§7), design rationale (§8)

Before writing or changing backend code, also read `docs/coding-guidelines/BACKEND_CODING_GUIDELINES.md`. In short: a modular monolith with packages by feature (`transaction`, `dashboard`, ...), each with only the subpackages it needs (`controller`, `service`, `dto`, ...); thin controllers; one global exception handler; Javadoc on public classes and methods; unit and integration tests.

## Commands

Run from `finsight-backend/` (needs JDK 17+):

```bash
./mvnw test                                   # all tests
./mvnw test -Dtest=ClassName                  # one test class
./mvnw test -Dtest=ClassName#methodName       # one test method
./mvnw spring-boot:run                        # run the app
./mvnw clean package                          # build the JAR
```

No linter or formatter is configured.

## Planned architecture

Caddy (HTTPS) → one Spring Boot JAR serving both the REST API (`/api/v1`) and the built React app as static files (unknown non-API paths return `index.html`) → a SQLite file on a Docker volume. Everything is same-origin, so there is no CORS setup. In development, Vite on `:5173` proxies `/api/*` to the backend on `:8080`. Frontend API types are generated from the backend's OpenAPI spec.

The folders are `finsight-backend/` and `finsight-frontend/` (REQUIREMENTS §7.2).

## Design rules that span the codebase

**Data formats**
- Money is integer paise (`long`) in the database, Java and the API. Convert to rupees only for display.
- Dates are ISO `YYYY-MM-DD` strings in storage and the API, and budget months are `YYYY-MM`. JPA needs `AttributeConverter`s for `LocalDate` and `YearMonth`: `sqlite-jdbc` otherwise writes epoch milliseconds, which the `CHECK` constraints reject.
- Timestamps are UTC. The app time zone defaults to `Asia/Kolkata`, and the financial year runs April–March.
- API errors use RFC 9457 Problem Details.

**Domain model**
- A transfer is a single `txn` row (`account_id` → `to_account_id`, no category), never two. Transfers don't count as income or spending. Credit card payments are transfers.
- `amount` is always positive; `type` gives the direction. Credit card balances are negative (money owed).
- Balances, goal progress and budget spending are calculated by queries, never stored.
- `budget` is a history: a month's limit is the latest row with `effective_from` on or before that month. A NULL limit means the budget was removed from that month on. Never rewrite earlier rows to change a current limit.
- Goal contributions don't affect account balances.
- There are no `user_id` columns, by design.
- Some rules can't be expressed in SQLite and must be enforced in the application: the category kind must match the transaction type, budgets are only for `EXPENSE` categories, and new transactions can't use archived accounts.

**SQLite and persistence**
- Flyway owns the schema (`ddl-auto=none`). All tables are `STRICT`.
- `foreign_keys=true` must be set on every connection, with WAL mode and a Hikari pool size of 1. With a single connection, anything that needs a second one while a transaction is open (such as `REQUIRES_NEW`) will block.

**Security and privacy**
- Session-cookie authentication with CSRF protection, not JWT.
- The app makes no outbound network calls, and financial data must not appear in logs.
- The service worker must never cache `/api/**`, and no financial data goes in browser storage.
