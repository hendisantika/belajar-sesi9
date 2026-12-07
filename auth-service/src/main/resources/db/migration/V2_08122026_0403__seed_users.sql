-- V2_08122026_0403__seed_users.sql : user lab (hash dibuat dengan BCryptPasswordEncoder, password: secret)
-- HANYA UNTUK LAB. Di production user dibuat lewat proses provisioning, bukan migrasi.
INSERT INTO users (username, password, enabled) VALUES
    ('budi', '{bcrypt}$2a$10$e5n8TaBKWdz3PwRB.3T9n.7ahYWSR8JW/fjHFAlh5oGw7Ub3sQ9Zm', true),
    ('sari', '{bcrypt}$2a$10$VXe86TFcWpVP.iwBunNCu.9Dbx4xoSaPD.kPVycnFfwODQ.pSnyTC', true);

INSERT INTO authorities (username, authority) VALUES
    ('budi', 'ROLE_ACCOUNTANT'),
    ('sari', 'ROLE_AUDITOR');
