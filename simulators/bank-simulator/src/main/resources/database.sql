-- BANK-SIMULATOR (spec 042): simulated bank of the customer, apart from the CineGate platform.
-- Reference DDL (Hibernate ddl-auto=update creates the tables, without the foreign keys on an existing database).
CREATE DATABASE IF NOT EXISTS `bank_simulator` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE `bank_simulator`;

CREATE TABLE IF NOT EXISTS `bank_accounts` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `publicId` char(36) NOT NULL,
  `branch` varchar(4) NOT NULL,
  `number` varchar(10) NOT NULL,
  `holderName` varchar(80) NOT NULL,
  `passwordHash` varchar(100) NOT NULL,
  `balance` decimal(12,2) NOT NULL,
  `failedAttempts` int NOT NULL DEFAULT 0,
  `lockedUntil` datetime DEFAULT NULL,
  `version` bigint NOT NULL DEFAULT 0,
  `createdAt` datetime NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_bank_accounts_public_id` (`publicId`),
  UNIQUE KEY `uk_bank_accounts_number` (`branch`, `number`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

-- Sessions of the bank app: only the SHA-256 of the token
CREATE TABLE IF NOT EXISTS `bank_sessions` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `accountId` bigint NOT NULL,
  `tokenHash` char(64) NOT NULL,
  `expiresAt` datetime NOT NULL,
  `createdAt` datetime NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_bank_sessions_token` (`tokenHash`),
  CONSTRAINT `fk_bank_sessions_account` FOREIGN KEY (`accountId`) REFERENCES `bank_accounts` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

-- Statement: PIX sent (with the notice to the receiver), PIX returned, demo deposits and debit card purchases/refunds
CREATE TABLE IF NOT EXISTS `bank_entries` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `publicId` char(36) NOT NULL,
  `accountId` bigint NOT NULL,
  `kind` varchar(12) NOT NULL,
  `amount` decimal(12,2) NOT NULL,
  `counterparty` varchar(120) DEFAULT NULL,
  `description` varchar(160) DEFAULT NULL,
  `pixCode` varchar(200) DEFAULT NULL,
  `endToEndId` varchar(32) DEFAULT NULL,
  `idempotencyKey` varchar(64) DEFAULT NULL,
  `status` varchar(16) NOT NULL,
  `returnReason` varchar(24) DEFAULT NULL,
  `noticeAttempts` int NOT NULL DEFAULT 0,
  `nextNoticeAt` datetime DEFAULT NULL,
  `version` bigint NOT NULL DEFAULT 0,
  `createdAt` datetime NOT NULL,
  `updatedAt` datetime NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_bank_entries_public_id` (`publicId`),
  UNIQUE KEY `uk_bank_entries_end_to_end` (`endToEndId`),
  UNIQUE KEY `uk_bank_entries_idempotency` (`accountId`, `idempotencyKey`),
  KEY `idx_bank_entries_notice` (`status`, `nextNoticeAt`),
  CONSTRAINT `fk_bank_entries_account` FOREIGN KEY (`accountId`) REFERENCES `bank_accounts` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

-- Virtual debit cards (spec 043): only HMACs of the number and of the CVV, never the values
CREATE TABLE IF NOT EXISTS `bank_cards` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `publicId` char(36) NOT NULL,
  `accountId` bigint NOT NULL,
  `numberHash` char(64) NOT NULL,
  `last4` char(4) NOT NULL,
  `expiry` char(5) NOT NULL,
  `cvvHash` char(64) NOT NULL,
  `status` varchar(10) NOT NULL,
  `version` bigint NOT NULL DEFAULT 0,
  `createdAt` datetime NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_bank_cards_public_id` (`publicId`),
  UNIQUE KEY `uk_bank_cards_number` (`numberHash`),
  CONSTRAINT `fk_bank_cards_account` FOREIGN KEY (`accountId`) REFERENCES `bank_accounts` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

-- Debit card authorizations given to the merchants (spec 043): one per merchant reference
CREATE TABLE IF NOT EXISTS `bank_card_authorizations` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `authorizationCode` char(10) NOT NULL,
  `cardId` bigint NOT NULL,
  `entryId` bigint NOT NULL,
  `refundEntryId` bigint DEFAULT NULL,
  `merchantId` varchar(32) NOT NULL,
  `merchantReference` varchar(64) NOT NULL,
  `amount` decimal(12,2) NOT NULL,
  `status` varchar(10) NOT NULL,
  `version` bigint NOT NULL DEFAULT 0,
  `createdAt` datetime NOT NULL,
  `refundedAt` datetime DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_bank_card_authorizations_code` (`authorizationCode`),
  UNIQUE KEY `uk_bank_card_authorizations_reference` (`merchantId`, `merchantReference`),
  CONSTRAINT `fk_bank_card_authorizations_card` FOREIGN KEY (`cardId`) REFERENCES `bank_cards` (`id`),
  CONSTRAINT `fk_bank_card_authorizations_entry` FOREIGN KEY (`entryId`) REFERENCES `bank_entries` (`id`),
  CONSTRAINT `fk_bank_card_authorizations_refund` FOREIGN KEY (`refundEntryId`) REFERENCES `bank_entries` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

-- Lock of the scheduled jobs among replicas (database clock)
CREATE TABLE IF NOT EXISTS `scheduled_locks` (
  `name` varchar(64) NOT NULL,
  `lockedUntil` datetime(3) NOT NULL,
  `lockedAt` datetime(3) NOT NULL,
  `lockedBy` varchar(255) NOT NULL,
  PRIMARY KEY (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
