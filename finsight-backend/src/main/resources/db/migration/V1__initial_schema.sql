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
