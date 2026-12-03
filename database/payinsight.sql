-- =====================================================================
-- PayInsight - database creation script (MySQL 8.0.16 or later)
--
-- WARNING: this script DROPS and recreates the PayInsight tables.
-- Run it with:   mysql -u root -p < database/payinsight.sql
-- =====================================================================

CREATE DATABASE IF NOT EXISTS payinsight CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE payinsight;

SET FOREIGN_KEY_CHECKS = 0;
DROP TABLE IF EXISTS accounts;
DROP TABLE IF EXISTS transactions;
DROP TABLE IF EXISTS terminals;
DROP TABLE IF EXISTS error_codes;
DROP TABLE IF EXISTS merchants;
DROP TABLE IF EXISTS customers;
SET FOREIGN_KEY_CHECKS = 1;

-- ---------------------------------------------------------------------
-- Reference and master data
-- ---------------------------------------------------------------------

CREATE TABLE customers (
    customer_id  VARCHAR(10)  NOT NULL,
    name         VARCHAR(100) NOT NULL,
    email        VARCHAR(150) NOT NULL,
    country      VARCHAR(60)  NOT NULL,
    PRIMARY KEY (customer_id),
    UNIQUE KEY uq_customers_email (email)
) ENGINE = InnoDB;

CREATE TABLE merchants (
    merchant_id  VARCHAR(10)  NOT NULL,
    name         VARCHAR(100) NOT NULL,
    category     VARCHAR(60)  NOT NULL,
    country      VARCHAR(60)  NOT NULL,
    PRIMARY KEY (merchant_id)
) ENGINE = InnoDB;

CREATE TABLE terminals (
    terminal_id  VARCHAR(10)  NOT NULL,
    merchant_id  VARCHAR(10)  NOT NULL,
    type         ENUM('POS', 'ATM')          NOT NULL,
    location     VARCHAR(100) NOT NULL,
    status       ENUM('active', 'inactive')  NOT NULL DEFAULT 'active',
    PRIMARY KEY (terminal_id),
    CONSTRAINT fk_terminals_merchant FOREIGN KEY (merchant_id) REFERENCES merchants (merchant_id)
) ENGINE = InnoDB;

CREATE TABLE error_codes (
    code         VARCHAR(2)   NOT NULL,
    description  VARCHAR(150) NOT NULL,
    severity     ENUM('low', 'medium', 'high') NOT NULL,
    PRIMARY KEY (code)
) ENGINE = InnoDB;

-- ---------------------------------------------------------------------
-- Login accounts. There is NO default account: create them with the AccountTool (scripts/account-tool.sh demo).
-- Only a salted PBKDF2 hash of each password is stored.
-- ---------------------------------------------------------------------

CREATE TABLE accounts (
    username       VARCHAR(50)  NOT NULL,
    password_hash  VARCHAR(200) NOT NULL,
    role           ENUM('ADMIN', 'CUSTOMER', 'AGENT') NOT NULL,
    customer_id    VARCHAR(10)  NULL,
    display_name   VARCHAR(100) NOT NULL,
    created_at     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (username),
    CONSTRAINT fk_accounts_customer FOREIGN KEY (customer_id) REFERENCES customers (customer_id),
    -- a CUSTOMER account is tied to exactly one customer; the other roles are not
    CONSTRAINT ck_account_customer CHECK (
        (role = 'CUSTOMER' AND customer_id IS NOT NULL) OR
        (role <> 'CUSTOMER' AND customer_id IS NULL))
) ENGINE = InnoDB;

-- ---------------------------------------------------------------------
-- Transactions (recorded and monitored by PayInsight - no money is moved)
-- ---------------------------------------------------------------------

CREATE TABLE transactions (
    transaction_id    VARCHAR(10)   NOT NULL,
    customer_id       VARCHAR(10)   NOT NULL,
    merchant_id       VARCHAR(10)   NOT NULL,
    channel           ENUM('ONLINE', 'MOBILE', 'ATM', 'POS')                    NOT NULL,
    payment_method    ENUM('BANK_CARD', 'DIGITAL_WALLET', 'BANK_TRANSFER')      NOT NULL,
    transaction_type  ENUM('PURCHASE', 'WITHDRAWAL', 'TRANSFER')                NOT NULL,
    terminal_id       VARCHAR(10)   NULL,
    amount            DECIMAL(12,2) NOT NULL,
    currency          CHAR(3)       NOT NULL DEFAULT 'TND',
    transaction_date  DATE          NOT NULL,
    status            ENUM('approved', 'declined', 'pending')                   NOT NULL,
    error_code        VARCHAR(2)    NULL,
    PRIMARY KEY (transaction_id),
    KEY idx_transactions_customer (customer_id),
    KEY idx_transactions_merchant (merchant_id),
    KEY idx_transactions_channel_status (channel, status),
    CONSTRAINT fk_transactions_customer FOREIGN KEY (customer_id) REFERENCES customers (customer_id),
    CONSTRAINT fk_transactions_merchant FOREIGN KEY (merchant_id) REFERENCES merchants (merchant_id),
    CONSTRAINT fk_transactions_terminal FOREIGN KEY (terminal_id) REFERENCES terminals (terminal_id),
    CONSTRAINT fk_transactions_error    FOREIGN KEY (error_code)  REFERENCES error_codes (code),
    CONSTRAINT ck_amount_positive  CHECK (amount > 0),
    CONSTRAINT ck_currency         CHECK (currency = 'TND'),
    -- ATM and POS need a terminal; ONLINE and MOBILE must not have one
    CONSTRAINT ck_channel_terminal CHECK (
        (channel IN ('ATM', 'POS')       AND terminal_id IS NOT NULL) OR
        (channel IN ('ONLINE', 'MOBILE') AND terminal_id IS NULL)),
    -- a transaction has an error code if and only if it is declined
    CONSTRAINT ck_declined_error   CHECK (
        (status = 'declined' AND error_code IS NOT NULL) OR
        (status <> 'declined' AND error_code IS NULL))
) ENGINE = InnoDB;

-- ===== Sample data (same content as src/main/resources/data/payments.xml) =====

INSERT INTO customers (customer_id, name, email, country) VALUES
  ('C001', 'Ahmed Ben Ali', 'ahmed@example.com', 'Tunisia'),
  ('C002', 'Sarah Mansour', 'sarah@example.com', 'Tunisia'),
  ('C003', 'Youssef Trabelsi', 'youssef@example.com', 'Tunisia'),
  ('C004', 'Amira Chaabane', 'amira@example.com', 'Tunisia');

INSERT INTO merchants (merchant_id, name, category, country) VALUES
  ('M001', 'TechStore', 'Electronics', 'Tunisia'),
  ('M002', 'FashionShop', 'Clothing', 'Tunisia'),
  ('M003', 'FreshMarket', 'Groceries', 'Tunisia');

INSERT INTO terminals (terminal_id, merchant_id, type, location, status) VALUES
  ('T001', 'M001', 'POS', 'Sfax', 'active'),
  ('T002', 'M002', 'POS', 'Tunis', 'inactive'),
  ('T003', 'M001', 'ATM', 'Sfax', 'active'),
  ('T004', 'M002', 'POS', 'Tunis', 'active'),
  ('T005', 'M003', 'POS', 'Sousse', 'active'),
  ('T006', 'M003', 'ATM', 'Sousse', 'active');

INSERT INTO error_codes (code, description, severity) VALUES
  ('05', 'Transaction declined by issuer', 'medium'),
  ('51', 'Insufficient funds', 'medium'),
  ('55', 'Incorrect PIN', 'low'),
  ('91', 'Issuer or switch inoperative', 'high'),
  ('96', 'System malfunction', 'high');

INSERT INTO transactions (transaction_id, customer_id, merchant_id, channel, payment_method, transaction_type, terminal_id, amount, currency, transaction_date, status, error_code) VALUES
  ('TX001', 'C001', 'M001', 'ONLINE', 'BANK_CARD', 'PURCHASE', NULL, 250.00, 'TND', '2026-10-08', 'approved', NULL),
  ('TX002', 'C002', 'M002', 'POS', 'BANK_CARD', 'PURCHASE', 'T004', 120.00, 'TND', '2026-10-09', 'declined', '51'),
  ('TX003', 'C001', 'M001', 'MOBILE', 'DIGITAL_WALLET', 'PURCHASE', NULL, 75.50, 'TND', '2026-10-10', 'approved', NULL),
  ('TX004', 'C002', 'M001', 'ATM', 'BANK_CARD', 'WITHDRAWAL', 'T003', 200.00, 'TND', '2026-10-11', 'approved', NULL),
  ('TX005', 'C001', 'M002', 'ONLINE', 'BANK_TRANSFER', 'TRANSFER', NULL, 500.00, 'TND', '2026-10-12', 'pending', NULL),
  ('TX006', 'C003', 'M003', 'POS', 'BANK_CARD', 'PURCHASE', 'T005', 89.90, 'TND', '2026-11-02', 'approved', NULL),
  ('TX007', 'C003', 'M003', 'ATM', 'BANK_CARD', 'WITHDRAWAL', 'T006', 300.00, 'TND', '2026-11-03', 'declined', '55'),
  ('TX008', 'C004', 'M001', 'ONLINE', 'BANK_CARD', 'PURCHASE', NULL, 1200.00, 'TND', '2026-11-05', 'declined', '05'),
  ('TX009', 'C004', 'M002', 'MOBILE', 'DIGITAL_WALLET', 'PURCHASE', NULL, 45.00, 'TND', '2026-11-08', 'approved', NULL),
  ('TX010', 'C002', 'M003', 'POS', 'DIGITAL_WALLET', 'PURCHASE', 'T005', 33.25, 'TND', '2026-11-12', 'approved', NULL),
  ('TX011', 'C001', 'M001', 'POS', 'BANK_CARD', 'PURCHASE', 'T001', 640.00, 'TND', '2026-11-15', 'declined', '96'),
  ('TX012', 'C003', 'M002', 'ONLINE', 'BANK_TRANSFER', 'TRANSFER', NULL, 150.00, 'TND', '2026-11-20', 'approved', NULL),
  ('TX013', 'C004', 'M003', 'ATM', 'BANK_CARD', 'WITHDRAWAL', 'T006', 100.00, 'TND', '2026-11-25', 'declined', '91'),
  ('TX014', 'C002', 'M001', 'MOBILE', 'DIGITAL_WALLET', 'PURCHASE', NULL, 18.00, 'TND', '2026-11-28', 'pending', NULL);
