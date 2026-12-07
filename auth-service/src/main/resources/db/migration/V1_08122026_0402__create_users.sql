-- V1_08122026_0402__create_users.sql : skema standar JdbcUserDetailsManager
CREATE TABLE users (
    username  VARCHAR(50)  PRIMARY KEY,
    password  VARCHAR(100) NOT NULL,                -- hash BCrypt
    enabled   BOOLEAN      NOT NULL
);

CREATE TABLE authorities (
    username  VARCHAR(50) NOT NULL REFERENCES users(username),
    authority VARCHAR(50) NOT NULL,
    CONSTRAINT uq_authority UNIQUE (username, authority)
);
