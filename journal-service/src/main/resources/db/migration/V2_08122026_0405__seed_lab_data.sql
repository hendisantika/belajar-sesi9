-- V2_08122026_0405__seed_lab_data.sql : data contoh lab (COA, periode 2026, jurnal yang sudah diposting)

INSERT INTO account (code, name, type, normal_balance) VALUES
    ('1101', 'Kas',                   'ASSET',     'DEBIT'),
    ('1102', 'Bank',                  'ASSET',     'DEBIT'),
    ('1201', 'Piutang Usaha',         'ASSET',     'DEBIT'),
    ('1301', 'Persediaan',            'ASSET',     'DEBIT'),
    ('2101', 'Utang Usaha',           'LIABILITY', 'CREDIT'),
    ('3101', 'Modal Disetor',         'EQUITY',    'CREDIT'),
    ('4101', 'Penjualan',             'REVENUE',   'CREDIT'),
    ('5101', 'Harga Pokok Penjualan', 'EXPENSE',   'DEBIT'),
    ('6101', 'Beban Gaji',            'EXPENSE',   'DEBIT'),
    ('6201', 'Beban Sewa',            'EXPENSE',   'DEBIT');

-- Periode bulanan 2026-01 s.d. 2027-12, semuanya OPEN untuk lab
INSERT INTO period (code, start_date, end_date, status)
SELECT to_char(m, 'YYYY-MM'), m::date, (m + INTERVAL '1 month - 1 day')::date, 'OPEN'
FROM generate_series(DATE '2026-01-01', DATE '2027-12-01', INTERVAL '1 month') AS m;

INSERT INTO journal_entry (entry_no, entry_date, description, status, posted_at) VALUES
    ('JV-2026-0001', DATE '2026-11-02', 'Setoran modal awal ke rekening bank',     'POSTED', now()),
    ('JV-2026-0002', DATE '2026-11-05', 'Pembelian persediaan secara kredit',      'POSTED', now()),
    ('JV-2026-0003', DATE '2026-11-10', 'Penjualan kredit kepada pelanggan',       'POSTED', now()),
    ('JV-2026-0004', DATE '2026-11-10', 'Pengakuan harga pokok penjualan',         'POSTED', now()),
    ('JV-2026-0005', DATE '2026-11-25', 'Pembayaran gaji karyawan November 2026',  'POSTED', now());

SELECT setval('journal_entry_no_seq', 5);

INSERT INTO journal_line (journal_entry_id, line_no, account_id, debit, credit, memo)
SELECT j.id, v.line_no, a.id, v.debit, v.credit, v.memo
FROM (VALUES
    ('JV-2026-0001', 1, '1102', 500000000.00,         0.00, 'Setoran modal'),
    ('JV-2026-0001', 2, '3101',         0.00, 500000000.00, 'Setoran modal'),
    ('JV-2026-0002', 1, '1301', 120000000.00,         0.00, 'Bahan kimia'),
    ('JV-2026-0002', 2, '2101',         0.00, 120000000.00, 'PT Supplier Kimia'),
    ('JV-2026-0003', 1, '1201',  80000000.00,         0.00, 'Invoice INV-001'),
    ('JV-2026-0003', 2, '4101',         0.00,  80000000.00, 'Invoice INV-001'),
    ('JV-2026-0004', 1, '5101',  50000000.00,         0.00, 'HPP INV-001'),
    ('JV-2026-0004', 2, '1301',         0.00,  50000000.00, 'HPP INV-001'),
    ('JV-2026-0005', 1, '6101',  25000000.00,         0.00, 'Gaji November'),
    ('JV-2026-0005', 2, '1102',         0.00,  25000000.00, 'Gaji November')
) AS v (entry_no, line_no, account_code, debit, credit, memo)
JOIN journal_entry j ON j.entry_no = v.entry_no
JOIN account a ON a.code = v.account_code;

INSERT INTO ledger_entry (account_id, journal_entry_id, journal_line_id, entry_date, debit, credit)
SELECT l.account_id, l.journal_entry_id, l.id, j.entry_date, l.debit, l.credit
FROM journal_line l
JOIN journal_entry j ON j.id = l.journal_entry_id
WHERE j.status = 'POSTED';
