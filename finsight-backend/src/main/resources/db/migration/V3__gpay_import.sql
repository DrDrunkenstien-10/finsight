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
