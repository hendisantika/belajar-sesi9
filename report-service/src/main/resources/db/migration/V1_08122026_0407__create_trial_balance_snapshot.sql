-- V1_08122026_0407__create_trial_balance_snapshot.sql : read model milik report-service (report_db)
-- SALINAN untuk dibaca. Sumber kebenaran tetap ledger di journal-service.
-- Disinkronkan via API saat ini; Sesi 13: transactional outbox + event.

CREATE TABLE trial_balance_snapshot (
    as_of               DATE           PRIMARY KEY,
    source_generated_at TIMESTAMPTZ    NOT NULL,   -- kapan journal-service menghitung
    fetched_at          TIMESTAMPTZ    NOT NULL,   -- kapan report-service menyalin
    total_debit         NUMERIC(19, 2) NOT NULL,
    total_credit        NUMERIC(19, 2) NOT NULL,
    balanced            BOOLEAN        NOT NULL
);

CREATE TABLE trial_balance_snapshot_line (
    as_of        DATE           NOT NULL REFERENCES trial_balance_snapshot (as_of) ON DELETE CASCADE,
    account_code VARCHAR(20)    NOT NULL,
    account_name VARCHAR(100)   NOT NULL,
    account_type VARCHAR(20)    NOT NULL,
    debit        NUMERIC(19, 2) NOT NULL,
    credit       NUMERIC(19, 2) NOT NULL,
    PRIMARY KEY (as_of, account_code)
);
