-- Satu user + satu database per service (database-per-service).
-- Password hanya untuk lab; di production gunakan secret manager.

CREATE USER auth WITH PASSWORD 'auth';
CREATE DATABASE auth_db OWNER auth;

CREATE USER journal WITH PASSWORD 'journal';
CREATE DATABASE journal_db OWNER journal;

CREATE USER report WITH PASSWORD 'report';
CREATE DATABASE report_db OWNER report;
