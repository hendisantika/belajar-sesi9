-- V3_08122026_0406__create_idempotency_key.sql : penyimpanan Idempotency-Key (Sesi 9)
-- Request POST yang sama (Idempotency-Key sama) hanya dieksekusi SEKALI; request berikutnya
-- menerima respons yang tersimpan. Klaim key, mutasi (posting + ledger) dan penyimpanan respons
-- terjadi dalam SATU transaksi lokal: tidak ada keadaan "key tercatat tapi mutasi gagal".

CREATE TABLE idempotency_key (
    idempotency_key VARCHAR(100) PRIMARY KEY,                -- nilai header Idempotency-Key dari client
    request_scope   VARCHAR(200) NOT NULL,                   -- mis. POST /api/v1/journals/77/post
    request_hash    CHAR(64)     NOT NULL,                   -- SHA-256 scope + body: key sama, request beda -> 409
    response_status INT,                                     -- diisi di transaksi yang sama dengan klaim
    response_body   JSONB,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    completed_at    TIMESTAMPTZ
);

-- untuk job pembersihan key lama (mis. > 24 jam), di luar cakupan sesi ini
CREATE INDEX idx_idempotency_key_created_at ON idempotency_key (created_at);
