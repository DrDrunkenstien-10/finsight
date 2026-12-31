# Finsight — Initial Database Schema (v1)

| | |
|---|---|
| **Status** | Draft |
| **Database** | SQLite 3.37 or later (bundled with `sqlite-jdbc`) |
| **Migrations** | Flyway: `V1__initial_schema.sql`, `V2__seed_categories.sql`, `V3__gpay_import.sql` |
| **Related** | [REQUIREMENTS.md](../requirements/REQUIREMENTS.md) |

---

## 1. Conventions

| Topic | Convention |
|---|---|
| Table type | All tables are `STRICT`, so SQLite enforces column types. |
| Primary keys | `id INTEGER PRIMARY KEY` (SQLite row ID). |
| Money | `INTEGER` paise. ₹1,250.50 is stored as `125050`. |
| Dates | `TEXT` in `YYYY-MM-DD`, enforced with a `CHECK`. |
| Months | `TEXT` in `YYYY-MM` (budgets). |
| Timestamps | `TEXT` ISO-8601 UTC, for example `2026-12-26T10:15:30.000Z`. |
| Booleans | `INTEGER` 0 or 1, enforced with a `CHECK`. |
| Enums | `TEXT` with a `CHECK (... IN (...))`, upper-case values matching the Java enum names. |
| Names | Compared case-insensitively (`COLLATE NOCASE`), so "Groceries" and "groceries" count as duplicates. |
| Naming | `snake_case`, singular table names, foreign keys named `<table>_id`. `transaction` is an SQL keyword, so that table is `txn`. |
| Ownership | No `user_id` columns: each install has one user (see [REQUIREMENTS.md §9](../requirements/REQUIREMENTS.md)). |

---

## 2. Entity relationships

```
 app_user            (single row, no relations)

 account ──────────────< txn >────────────── category
    │   (account_id)    │  (to_account_id,          │
    │                   │   transfers only)         │
    └───────────────────┘                           │
    │                                               │
    │ (default_account_id, optional)                └──< budget
    ▼
 import_profile

 account ──< gpay_account_match

 savings_goal ──< goal_contribution
```

- An **account** has many transactions as its source (`account_id`) and many transfers as their destination (`to_account_id`).
- A **category** has many transactions and many budget rows.
- A **savings goal** has many contributions; contributions are deleted with their goal.
- An **import profile** may name a default account.
- An **account** may be matched to several bank accounts in Google Pay statements; the matches are deleted with the account.

---

## 3. Tables

### 3.1 `app_user`
The single login for this install. The application allows creating it only when the table is empty (setup screen).

| Column | Type | Rules |
|---|---|---|
| id | INTEGER | Primary key |
| username | TEXT | Required, unique (case-insensitive) |
| password_hash | TEXT | Required, BCrypt hash |
| created_at | TEXT | Required |
| updated_at | TEXT | Required |

### 3.2 `account`
| Column | Type | Rules |
|---|---|---|
| id | INTEGER | Primary key |
| name | TEXT | Required, unique (case-insensitive), 1–100 characters |
| type | TEXT | `BANK` or `CASH` in v1 (enforced in the application). The `CHECK` also allows `CREDIT_CARD` and `SAVINGS`, which are reserved for a later release. |
| opening_balance | INTEGER | Paise, may be negative, default 0 |
| archived | INTEGER | 0 or 1, default 0 |
| created_at, updated_at | TEXT | Required |

The current balance is **calculated, not stored** (see §4).

### 3.3 `category`
| Column | Type | Rules |
|---|---|---|
| id | INTEGER | Primary key |
| name | TEXT | Required, 1–100 characters |
| kind | TEXT | `INCOME` or `EXPENSE` |
| is_system | INTEGER | 0 or 1. System categories (Uncategorised) cannot be renamed or deleted. |
| created_at, updated_at | TEXT | Required |

Unique on `(name, kind)`. Exactly one system category per kind, enforced by a partial unique index.

### 3.4 `txn`
One row per transaction. A transfer is **one row** with a source and a destination account, so it can never be half-saved.

| Column | Type | Rules |
|---|---|---|
| id | INTEGER | Primary key |
| type | TEXT | `INCOME`, `EXPENSE`, `TRANSFER` |
| txn_date | TEXT | Required, `YYYY-MM-DD` |
| amount | INTEGER | Paise, always greater than 0. The type gives the direction. |
| account_id | INTEGER | Required. For income/expense: the account. For transfers: the source. |
| to_account_id | INTEGER | Transfers only: the destination; must differ from `account_id`. |
| category_id | INTEGER | Required for income/expense; must be empty for transfers. |
| description | TEXT | Optional, up to 500 characters |
| note | TEXT | Optional, up to 2,000 characters |
| imported | INTEGER | 0 or 1. Set when created by a statement import. |
| upi_transaction_id | TEXT | Optional, 12 digits, unique. Set by Google Pay import and kept when the transaction is edited (GPAY-7). |
| created_at, updated_at | TEXT | Required |

Enforced in the database:
- Income/expense rows have a category and no destination account.
- Transfer rows have a destination account different from the source, and no category.
- Accounts and categories that are referenced cannot be deleted (`ON DELETE RESTRICT`); accounts are archived instead, and categories are reassigned first.

Enforced in the application (SQLite `CHECK` constraints can't look at other tables):
- The category's kind matches the type: an income transaction needs an `INCOME` category, an expense needs an `EXPENSE` category.
- New transactions can't use an archived account.

### 3.5 `budget`
A history of limit changes per category. The limit for a month is the row with the latest `effective_from` that is on or before that month. This keeps past months unchanged when a limit changes (BUD-2).

| Column | Type | Rules |
|---|---|---|
| id | INTEGER | Primary key |
| category_id | INTEGER | Required, an `EXPENSE` category (checked in the application). Deleted with the category. |
| effective_from | TEXT | Required, `YYYY-MM` |
| monthly_limit | INTEGER | Paise, greater than 0. **Empty means "no budget from this month"**, which is how a budget is removed without changing earlier months. |
| created_at, updated_at | TEXT | Required |

Unique on `(category_id, effective_from)`: setting a limit twice in the same month updates that month's row.

### 3.6 `savings_goal`
| Column | Type | Rules |
|---|---|---|
| id | INTEGER | Primary key |
| name | TEXT | Required, unique (case-insensitive), 1–100 characters |
| target_amount | INTEGER | Paise, greater than 0 |
| target_date | TEXT | Optional, `YYYY-MM-DD` |
| archived | INTEGER | 0 or 1, default 0 |
| created_at, updated_at | TEXT | Required |

Saved amount, percentage and **Completed** status are calculated from contributions, not stored, so they can't drift out of sync.

### 3.7 `goal_contribution`
| Column | Type | Rules |
|---|---|---|
| id | INTEGER | Primary key |
| goal_id | INTEGER | Required. Deleted with the goal. |
| amount | INTEGER | Paise, not 0. Negative means a withdrawal. |
| contribution_date | TEXT | Required, `YYYY-MM-DD` |
| note | TEXT | Optional, up to 500 characters |
| created_at, updated_at | TEXT | Required |

### 3.8 `import_profile`
A saved CSV column mapping for a bank's statement format. Column positions start at 0.

| Column | Type | Rules |
|---|---|---|
| id | INTEGER | Primary key |
| name | TEXT | Required, unique (case-insensitive), for example "SBI savings" |
| default_account_id | INTEGER | Optional. Set to empty if the account is deleted. |
| date_column | INTEGER | Required, ≥ 0 |
| description_column | INTEGER | Required, ≥ 0 |
| amount_column | INTEGER | Single signed amount column, **or** … |
| debit_column, credit_column | INTEGER | … separate debit and credit columns. Exactly one of the two layouts must be filled in. |
| date_format | TEXT | Required, a Java date pattern such as `dd/MM/yyyy` or `dd MMM yyyy` |
| header_rows | INTEGER | Rows to skip at the top, default 1 |
| footer_rows | INTEGER | Rows to skip at the bottom, default 0 |
| created_at, updated_at | TEXT | Required |

### 3.9 `gpay_account_match`
Remembers which account a bank account in Google Pay statements belongs to (GPAY-3).

| Column | Type | Rules |
|---|---|---|
| id | INTEGER | Primary key |
| bank_account | TEXT | Required, unique (case-insensitive), 1–200 characters, as written in the statement, for example "State Bank of India 1234" |
| account_id | INTEGER | Required. Deleted with the account. |
| created_at, updated_at | TEXT | Required |

### 3.10 Not stored in the database
| Item | Where it lives |
|---|---|
| Sessions | In memory (Spring Security). Lost on restart, which only means signing in again. |
| Remember me | Spring Security's token-based remember-me: a signed cookie, no table. Changing the password invalidates it. |
| Remember-me signing key | `remember-me.key` in the data folder, created on first start. Deleting it only means signing in again. |
| Setup code | In memory, written to the log on startup until setup is complete. |
| Login rate limiting | In memory. |
| Account balances, goal progress, budget spending | Calculated by queries. |
| Migration history | `flyway_schema_history`, created by Flyway. |

---

## 4. Key calculations

**Account balance**
```sql
SELECT a.opening_balance
     + COALESCE(SUM(CASE
         WHEN t.type = 'INCOME'   AND t.account_id    = a.id THEN  t.amount
         WHEN t.type = 'EXPENSE'  AND t.account_id    = a.id THEN -t.amount
         WHEN t.type = 'TRANSFER' AND t.account_id    = a.id THEN -t.amount
         WHEN t.type = 'TRANSFER' AND t.to_account_id = a.id THEN  t.amount
       END), 0) AS balance
FROM account a
LEFT JOIN txn t ON t.account_id = a.id OR t.to_account_id = a.id
WHERE a.id = :accountId
GROUP BY a.id;
```

**Budget limit for a month**
```sql
SELECT b.monthly_limit
FROM budget b
WHERE b.category_id = :categoryId
  AND b.effective_from <= :month          -- 'YYYY-MM'
ORDER BY b.effective_from DESC
LIMIT 1;                                  -- NULL or no row = no budget
```

**Spending in a month for a category**
```sql
SELECT COALESCE(SUM(amount), 0)
FROM txn
WHERE type = 'EXPENSE'
  AND category_id = :categoryId
  AND txn_date >= :monthStart AND txn_date < :nextMonthStart;
```

**Possible duplicate during import (IMP-7)**
```sql
SELECT 1 FROM txn
WHERE account_id = :accountId
  AND txn_date   = :date
  AND amount     = :amount
  AND type       = :type
  AND description IS :description COLLATE NOCASE   -- IS also matches two empty descriptions
LIMIT 1;
```

**Possible duplicates during Google Pay import (GPAY-8)**
```sql
-- For all dates of the statement at once; the amount, type and account are compared in the application.
SELECT account_id, txn_date, amount, type
FROM txn
WHERE upi_transaction_id IS NULL
  AND txn_date BETWEEN :from AND :to;
```

**Income and spending by category in a period (DASH-3, DASH-5)**
```sql
-- Transfers have no category, so the join leaves them out. Both dates are inclusive.
SELECT c.id, c.name, t.type, SUM(t.amount)
FROM txn t
JOIN category c ON c.id = t.category_id
WHERE t.txn_date BETWEEN :from AND :to
GROUP BY c.id, c.name, t.type
ORDER BY SUM(t.amount) DESC, c.name;
```

**Income and expenses by month (DASH-6)**
```sql
SELECT substr(txn_date, 1, 7) AS month,
       SUM(CASE WHEN type = 'INCOME'  THEN amount ELSE 0 END) AS income,
       SUM(CASE WHEN type = 'EXPENSE' THEN amount ELSE 0 END) AS expenses
FROM txn
WHERE type <> 'TRANSFER'
  AND txn_date BETWEEN :from AND :to
GROUP BY month;
```

---

## 5. Migration `V1__initial_schema.sql`

```sql
-- Finsight v1 initial schema (SQLite 3.37+)

CREATE TABLE app_user (
    id            INTEGER PRIMARY KEY,
    username      TEXT    NOT NULL COLLATE NOCASE UNIQUE
                          CHECK (length(username) BETWEEN 3 AND 50),
    password_hash TEXT    NOT NULL,
    created_at    TEXT    NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now')),
    updated_at    TEXT    NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now'))
) STRICT;

CREATE TABLE account (
    id              INTEGER PRIMARY KEY,
    name            TEXT    NOT NULL COLLATE NOCASE UNIQUE
                            CHECK (length(trim(name)) BETWEEN 1 AND 100),
    type            TEXT    NOT NULL
                            CHECK (type IN ('BANK', 'CASH', 'CREDIT_CARD', 'SAVINGS')),
    opening_balance INTEGER NOT NULL DEFAULT 0,
    archived        INTEGER NOT NULL DEFAULT 0 CHECK (archived IN (0, 1)),
    created_at      TEXT    NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now')),
    updated_at      TEXT    NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now'))
) STRICT;

CREATE TABLE category (
    id         INTEGER PRIMARY KEY,
    name       TEXT    NOT NULL COLLATE NOCASE
                       CHECK (length(trim(name)) BETWEEN 1 AND 100),
    kind       TEXT    NOT NULL CHECK (kind IN ('INCOME', 'EXPENSE')),
    is_system  INTEGER NOT NULL DEFAULT 0 CHECK (is_system IN (0, 1)),
    created_at TEXT    NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now')),
    updated_at TEXT    NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now')),
    UNIQUE (name, kind)
) STRICT;

-- At most one system ("Uncategorised") category per kind.
CREATE UNIQUE INDEX ux_category_system_kind ON category (kind) WHERE is_system = 1;

CREATE TABLE txn (
    id            INTEGER PRIMARY KEY,
    type          TEXT    NOT NULL CHECK (type IN ('INCOME', 'EXPENSE', 'TRANSFER')),
    txn_date      TEXT    NOT NULL
                          CHECK (txn_date GLOB '[0-9][0-9][0-9][0-9]-[0-1][0-9]-[0-3][0-9]'),
    amount        INTEGER NOT NULL CHECK (amount > 0),
    account_id    INTEGER NOT NULL REFERENCES account (id) ON DELETE RESTRICT,
    to_account_id INTEGER          REFERENCES account (id) ON DELETE RESTRICT,
    category_id   INTEGER          REFERENCES category (id) ON DELETE RESTRICT,
    description   TEXT    CHECK (description IS NULL OR length(description) <= 500),
    note          TEXT    CHECK (note IS NULL OR length(note) <= 2000),
    imported      INTEGER NOT NULL DEFAULT 0 CHECK (imported IN (0, 1)),
    created_at    TEXT    NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now')),
    updated_at    TEXT    NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now')),
    CHECK (
        (type IN ('INCOME', 'EXPENSE')
            AND category_id IS NOT NULL
            AND to_account_id IS NULL)
        OR
        (type = 'TRANSFER'
            AND category_id IS NULL
            AND to_account_id IS NOT NULL
            AND to_account_id <> account_id)
    )
) STRICT;

CREATE INDEX ix_txn_date             ON txn (txn_date DESC, id DESC);
CREATE INDEX ix_txn_account_date     ON txn (account_id, txn_date);
CREATE INDEX ix_txn_to_account       ON txn (to_account_id) WHERE to_account_id IS NOT NULL;
CREATE INDEX ix_txn_category_date    ON txn (category_id, txn_date) WHERE category_id IS NOT NULL;
CREATE INDEX ix_txn_duplicate_lookup ON txn (account_id, txn_date, amount);

CREATE TABLE budget (
    id             INTEGER PRIMARY KEY,
    category_id    INTEGER NOT NULL REFERENCES category (id) ON DELETE CASCADE,
    effective_from TEXT    NOT NULL
                           CHECK (effective_from GLOB '[0-9][0-9][0-9][0-9]-[0-1][0-9]'),
    monthly_limit  INTEGER CHECK (monthly_limit IS NULL OR monthly_limit > 0),
    created_at     TEXT    NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now')),
    updated_at     TEXT    NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now')),
    UNIQUE (category_id, effective_from)
) STRICT;

CREATE TABLE savings_goal (
    id            INTEGER PRIMARY KEY,
    name          TEXT    NOT NULL COLLATE NOCASE UNIQUE
                          CHECK (length(trim(name)) BETWEEN 1 AND 100),
    target_amount INTEGER NOT NULL CHECK (target_amount > 0),
    target_date   TEXT    CHECK (target_date IS NULL OR
                          target_date GLOB '[0-9][0-9][0-9][0-9]-[0-1][0-9]-[0-3][0-9]'),
    archived      INTEGER NOT NULL DEFAULT 0 CHECK (archived IN (0, 1)),
    created_at    TEXT    NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now')),
    updated_at    TEXT    NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now'))
) STRICT;

CREATE TABLE goal_contribution (
    id                INTEGER PRIMARY KEY,
    goal_id           INTEGER NOT NULL REFERENCES savings_goal (id) ON DELETE CASCADE,
    amount            INTEGER NOT NULL CHECK (amount <> 0),
    contribution_date TEXT    NOT NULL
                              CHECK (contribution_date GLOB '[0-9][0-9][0-9][0-9]-[0-1][0-9]-[0-3][0-9]'),
    note              TEXT    CHECK (note IS NULL OR length(note) <= 500),
    created_at        TEXT    NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now')),
    updated_at        TEXT    NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now'))
) STRICT;

CREATE INDEX ix_goal_contribution_goal ON goal_contribution (goal_id, contribution_date);

CREATE TABLE import_profile (
    id                 INTEGER PRIMARY KEY,
    name               TEXT    NOT NULL COLLATE NOCASE UNIQUE
                               CHECK (length(trim(name)) BETWEEN 1 AND 100),
    default_account_id INTEGER REFERENCES account (id) ON DELETE SET NULL,
    date_column        INTEGER NOT NULL CHECK (date_column >= 0),
    description_column INTEGER NOT NULL CHECK (description_column >= 0),
    amount_column      INTEGER CHECK (amount_column >= 0),
    debit_column       INTEGER CHECK (debit_column  >= 0),
    credit_column      INTEGER CHECK (credit_column >= 0),
    date_format        TEXT    NOT NULL CHECK (length(date_format) BETWEEN 1 AND 50),
    header_rows        INTEGER NOT NULL DEFAULT 1 CHECK (header_rows >= 0),
    footer_rows        INTEGER NOT NULL DEFAULT 0 CHECK (footer_rows >= 0),
    created_at         TEXT    NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now')),
    updated_at         TEXT    NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now')),
    CHECK (
        (amount_column IS NOT NULL AND debit_column IS NULL AND credit_column IS NULL)
        OR
        (amount_column IS NULL AND debit_column IS NOT NULL AND credit_column IS NOT NULL)
    )
) STRICT;
```

## 6. Migration `V2__seed_categories.sql`

```sql
-- Default categories for India (CAT-2) and the two system categories (CAT-5).

INSERT INTO category (name, kind, is_system) VALUES
    ('Uncategorised', 'INCOME',  1),
    ('Uncategorised', 'EXPENSE', 1);

INSERT INTO category (name, kind) VALUES
    ('Salary',       'INCOME'),
    ('Business',     'INCOME'),
    ('Interest',     'INCOME'),
    ('Refunds',      'INCOME'),
    ('Gifts',        'INCOME'),
    ('Other income', 'INCOME');

INSERT INTO category (name, kind) VALUES
    ('Rent',               'EXPENSE'),
    ('Groceries',          'EXPENSE'),
    ('Dining out',         'EXPENSE'),
    ('Fuel',               'EXPENSE'),
    ('Transport',          'EXPENSE'),
    ('Utilities',          'EXPENSE'),
    ('Mobile & internet',  'EXPENSE'),
    ('DTH',                'EXPENSE'),
    ('EMI',                'EXPENSE'),
    ('Insurance',          'EXPENSE'),
    ('Medical',            'EXPENSE'),
    ('Education',          'EXPENSE'),
    ('Shopping',           'EXPENSE'),
    ('Entertainment',      'EXPENSE'),
    ('Travel',             'EXPENSE'),
    ('Personal care',      'EXPENSE'),
    ('Household help',     'EXPENSE'),
    ('Donations',          'EXPENSE'),
    ('Fees & charges',     'EXPENSE'),
    ('Other',              'EXPENSE');
```

---

## 7. Migration `V3__gpay_import.sql`

```sql
-- Google Pay statement import (GPAY-3, GPAY-7).

ALTER TABLE txn ADD COLUMN upi_transaction_id TEXT
    CHECK (upi_transaction_id IS NULL
        OR (length(upi_transaction_id) = 12 AND upi_transaction_id NOT GLOB '*[^0-9]*'));

CREATE UNIQUE INDEX ux_txn_upi_transaction_id ON txn (upi_transaction_id) WHERE upi_transaction_id IS NOT NULL;

CREATE TABLE gpay_account_match (
    id           INTEGER PRIMARY KEY,
    bank_account TEXT    NOT NULL COLLATE NOCASE UNIQUE
                         CHECK (length(trim(bank_account)) BETWEEN 1 AND 200),
    account_id   INTEGER NOT NULL REFERENCES account (id) ON DELETE CASCADE,
    created_at   TEXT    NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now')),
    updated_at   TEXT    NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now'))
) STRICT;

CREATE INDEX ix_gpay_account_match_account ON gpay_account_match (account_id);
```

---

## 8. Application configuration this schema relies on

| Setting | Why |
|---|---|
| `foreign_keys=true` on every connection (sqlite-jdbc connection property) | SQLite ignores foreign keys unless this is on for each connection. |
| `journal_mode=WAL` | Readers don't block the writer. |
| `busy_timeout=5000` | Waits briefly instead of failing if the database is busy. |
| HikariCP `maximum-pool-size: 1` | SQLite allows only one writer. |
| `spring.jpa.hibernate.ddl-auto=none` | Flyway owns the schema; Hibernate never changes it. |
| JPA `AttributeConverter`s for `LocalDate` ↔ `TEXT` and `YearMonth` ↔ `TEXT` | By default `sqlite-jdbc` stores dates as epoch milliseconds. The `CHECK` constraints reject that, so a missing converter fails fast instead of silently storing the wrong format. |
| `Instant` timestamps set by the application (`@CreationTimestamp`, `@UpdateTimestamp`) in the same ISO format | The defaults in the SQL cover rows inserted by migrations. |

---

## 9. Decisions and trade-offs

1. **Transfers are one row, not two.** Simpler, atomic, and the balance query handles both sides. The cost is slightly more complex balance and list queries.
2. **Amounts are always positive; `type` gives the direction.** This avoids sign mistakes in forms and imports.
3. **Balances and goal progress are calculated, not stored,** so they can't go out of sync. With the indexes above this is fast at 50,000 transactions; a cached balance can be added later if needed.
4. **Budgets keep a history of limits** instead of one limit per category, so changing a limit doesn't rewrite past months.
5. **No `user_id` columns.** Adding multiple users later means a migration that adds `user_id` to every table and changes the unique constraints to include it.
6. **Description search uses `LIKE`**, which is fast enough at this size. SQLite full-text search (FTS5) can be added later.
7. **Import profiles use fixed columns rather than a JSON field,** so the database validates them. New mapping options will need a migration.

---

## 10. Backup file format

The JSON backup (DATA-1) has this shape. Money, dates and timestamps are written as in the API.

| Field | Contents |
|---|---|
| `formatVersion` | `1` |
| `createdAt` | When the backup was made |
| `accounts` | `id`, `name`, `type`, `openingBalance`, `archived` |
| `categories` | `id`, `name`, `kind`, `system` |
| `transactions` | `id`, `type`, `date`, `amount`, `accountId`, `toAccountId`, `categoryId`, `description`, `note`, `imported`, `upiTransactionId` |
| `gpayAccountMatches` | `bankAccount`, `accountId` |

Every entry also has its `createdAt` and `updatedAt`. IDs are kept, so that entries can refer to each other.

- The login is left out: the file would expose the password hash. Restoring keeps the login of the install.
- Budgets, savings goals and import profiles are left out until v1.1 (DATA-6).
- Any change that an older version of the app would misread raises `formatVersion`. The app refuses versions newer than its own, and must keep reading older ones (DATA-5).
