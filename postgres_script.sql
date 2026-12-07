-- =========================================================================
-- 1. ОЧИСТКА СТАРЫХ ТАБЛИЦ И ПОСЛЕДОВАТЕЛЬНОСТЕЙ
-- =========================================================================
DROP TABLE IF EXISTS import_history CASCADE;
DROP TABLE IF EXISTS workers CASCADE;
DROP TABLE IF EXISTS organizations CASCADE;
DROP TABLE IF EXISTS persons CASCADE;
DROP TABLE IF EXISTS addresses CASCADE;
DROP TABLE IF EXISTS locations CASCADE;
DROP TABLE IF EXISTS coordinates CASCADE;
DROP TABLE IF EXISTS users CASCADE;

DROP SEQUENCE IF EXISTS import_history_id_seq CASCADE;
DROP SEQUENCE IF EXISTS workers_id_seq CASCADE;
DROP SEQUENCE IF EXISTS organizations_id_seq CASCADE;
DROP SEQUENCE IF EXISTS persons_id_seq CASCADE;
DROP SEQUENCE IF EXISTS addresses_id_seq CASCADE;
DROP SEQUENCE IF EXISTS locations_id_seq CASCADE;
DROP SEQUENCE IF EXISTS coordinates_id_seq CASCADE;
DROP SEQUENCE IF EXISTS users_id_seq CASCADE;

-- =========================================================================
-- 2. СОЗДАНИЕ ПОСЛЕДОВАТЕЛЬНОСТЕЙ (INCREMENT BY 50 ДЛЯ BATCH INSERT)
-- =========================================================================
CREATE SEQUENCE users_id_seq START WITH 50 INCREMENT BY 50;
CREATE SEQUENCE import_history_id_seq START WITH 50 INCREMENT BY 50;
CREATE SEQUENCE coordinates_id_seq START WITH 50 INCREMENT BY 50;
CREATE SEQUENCE locations_id_seq START WITH 50 INCREMENT BY 50;
CREATE SEQUENCE addresses_id_seq START WITH 50 INCREMENT BY 50;
CREATE SEQUENCE organizations_id_seq START WITH 50 INCREMENT BY 50;
CREATE SEQUENCE persons_id_seq START WITH 50 INCREMENT BY 50;
CREATE SEQUENCE workers_id_seq START WITH 50 INCREMENT BY 50;

-- =========================================================================
-- 3. СОЗДАНИЕ ТАБЛИЦ
-- =========================================================================

-- Пользователи (User)
CREATE TABLE users (
                       id            INTEGER PRIMARY KEY DEFAULT nextval('users_id_seq'),
                       username      VARCHAR(255) NOT NULL UNIQUE CHECK (LENGTH(TRIM(username)) > 0),
                       password_hash VARCHAR(255) NOT NULL CHECK (LENGTH(TRIM(password_hash)) > 0),
                       role          VARCHAR(32)  NOT NULL DEFAULT 'USER' CHECK (role IN ('USER', 'ADMIN'))
);

-- История импорта (ImportHistory)
CREATE TABLE import_history (
                                id          INTEGER PRIMARY KEY DEFAULT nextval('import_history_id_seq'),
                                status      VARCHAR(32) NOT NULL CHECK (status IN ('SUCCESS', 'FAILED')),
                                user_id     INTEGER     NOT NULL REFERENCES users (id) ON DELETE CASCADE,
                                added_count INTEGER     NULL CHECK (added_count IS NULL OR added_count >= 0),
                                created_at  TIMESTAMP   NOT NULL
);

-- Координаты (Coordinates)
CREATE TABLE coordinates (
                             id INTEGER PRIMARY KEY DEFAULT nextval('coordinates_id_seq'),
                             x  DOUBLE PRECISION NOT NULL,
                             y  INTEGER          NOT NULL
);

-- Локации (Location)
CREATE TABLE locations (
                           id INTEGER PRIMARY KEY DEFAULT nextval('locations_id_seq'),
                           x  BIGINT  NOT NULL,
                           y  INTEGER NOT NULL,
                           z  INTEGER NOT NULL
);

-- Адреса (Address)
CREATE TABLE addresses (
                           id      INTEGER PRIMARY KEY DEFAULT nextval('addresses_id_seq'),
                           street  VARCHAR(255) NOT NULL,
                           town_id INTEGER      NULL REFERENCES locations (id) ON DELETE RESTRICT
);

-- Организации (Organization)
CREATE TABLE organizations (
                               id                  INTEGER PRIMARY KEY DEFAULT nextval('organizations_id_seq'),
                               official_address_id INTEGER      NULL REFERENCES addresses (id) ON DELETE RESTRICT,
                               annual_turnover     BIGINT       NOT NULL CHECK (annual_turnover >= 1),
                               employees_count     INTEGER      NULL CHECK (employees_count IS NULL OR employees_count >= 1),
                               rating              BIGINT       NOT NULL CHECK (rating >= 1),
                               type                VARCHAR(64)  NULL,
                               postal_address_id   INTEGER      NOT NULL REFERENCES addresses (id) ON DELETE RESTRICT
);

-- Персоны (Person)
CREATE TABLE persons (
                         id          INTEGER PRIMARY KEY DEFAULT nextval('persons_id_seq'),
                         eye_color   VARCHAR(64)  NOT NULL,
                         hair_color  VARCHAR(64)  NULL,
                         location_id INTEGER      NOT NULL REFERENCES locations (id) ON DELETE RESTRICT,
                         birthday    TIMESTAMP    NOT NULL,
                         height      INTEGER      NOT NULL CHECK (height >= 1),
                         passport_id VARCHAR(255) NOT NULL CHECK (LENGTH(passport_id) >= 8 AND LENGTH(TRIM(passport_id)) > 0),
                         nationality VARCHAR(64)  NULL
);

-- Работники (Worker)
CREATE TABLE workers (
                         id              INTEGER PRIMARY KEY DEFAULT nextval('workers_id_seq'),
                         name            VARCHAR(255) NOT NULL CHECK (LENGTH(TRIM(name)) > 0),
                         coordinates_id  INTEGER      NOT NULL REFERENCES coordinates (id) ON DELETE RESTRICT,
                         creation_date   TIMESTAMP    NOT NULL,
                         organization_id INTEGER      NULL REFERENCES organizations (id) ON DELETE RESTRICT,
                         salary          INTEGER      NOT NULL CHECK (salary >= 1),
                         rating          REAL         NOT NULL CHECK (rating > 0.0),
                         start_date      TIMESTAMP    NOT NULL,
                         position        VARCHAR(64)  NULL,
                         status          VARCHAR(64)  NOT NULL,
                         person_id       INTEGER      NOT NULL REFERENCES persons (id) ON DELETE RESTRICT
);
