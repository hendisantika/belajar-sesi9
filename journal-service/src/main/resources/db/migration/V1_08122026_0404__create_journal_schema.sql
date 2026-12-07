-- V1_08122026_0404__create_journal_schema.sql : data milik journal-service (journal_db)
-- Service lain TIDAK boleh query tabel ini langsung; akses hanya lewat API.

CREATE TABLE account (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    code           VARCHAR(20)  NOT NULL UNIQUE,
    name           VARCHAR(100) NOT NULL,
    type           VARCHAR(20)  NOT NULL CHECK (type IN ('ASSET', 'LIABILITY', 'EQUITY', 'REVENUE', 'EXPENSE')),
    normal_balance VARCHAR(10)  NOT NULL CHECK (normal_balance IN ('DEBIT', 'CREDIT')),
    active         BOOLEAN      NOT NULL DEFAULT TRUE
);

CREATE TABLE period (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    code       VARCHAR(7)  NOT NULL UNIQUE,                  -- YYYY-MM
    start_date DATE        NOT NULL,
    end_date   DATE        NOT NULL,
    status     VARCHAR(10) NOT NULL CHECK (status IN ('OPEN', 'CLOSED')),
    CHECK (end_date >= start_date)
);

CREATE SEQUENCE journal_entry_no_seq;

CREATE TABLE journal_entry (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    entry_no    VARCHAR(30)  NOT NULL UNIQUE,
    entry_date  DATE         NOT NULL,
    description VARCHAR(255) NOT NULL,
    status      VARCHAR(10)  NOT NULL CHECK (status IN ('DRAFT', 'POSTED')),
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    posted_at   TIMESTAMPTZ
);

CREATE TABLE journal_line (
    id               BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    journal_entry_id BIGINT         NOT NULL REFERENCES journal_entry (id) ON DELETE CASCADE,
    line_no          INT            NOT NULL,
    account_id       BIGINT         NOT NULL REFERENCES account (id),
    debit            NUMERIC(19, 2) NOT NULL DEFAULT 0 CHECK (debit >= 0),
    credit           NUMERIC(19, 2) NOT NULL DEFAULT 0 CHECK (credit >= 0),
    memo             VARCHAR(255),
    CHECK ((debit > 0 AND credit = 0) OR (credit > 0 AND debit = 0)),
    UNIQUE (journal_entry_id, line_no)
);

-- General ledger: hanya berisi baris dari jurnal yang sudah POSTED (immutable)
CREATE TABLE ledger_entry (
    id               BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    account_id       BIGINT         NOT NULL REFERENCES account (id),
    journal_entry_id BIGINT         NOT NULL REFERENCES journal_entry (id),
    journal_line_id  BIGINT         NOT NULL UNIQUE REFERENCES journal_line (id),
    entry_date       DATE           NOT NULL,
    debit            NUMERIC(19, 2) NOT NULL,
    credit           NUMERIC(19, 2) NOT NULL
);

CREATE INDEX idx_ledger_entry_account_date ON ledger_entry (account_id, entry_date);
CREATE INDEX idx_journal_entry_date ON journal_entry (entry_date);
