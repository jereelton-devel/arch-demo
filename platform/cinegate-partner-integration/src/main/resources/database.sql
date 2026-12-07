-- CINEGATE-PARTNER-INTEGRATION (database cinegate_partner_integration)
-- Loaded by resources/support/docker/mysql/init on a new volume. Hibernate (ddl-auto=update) also creates the tables.
-- The demo partner (CINE-DEMO -> CINEGATE-PARTNER-SIMULATOR) is registered at service startup
-- (DemoPartnerLoader), with the URL from partner.demo.base-url. The API key is not stored in the database (partner.api-keys[CODE]).

CREATE TABLE IF NOT EXISTS `partners` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `publicId` char(36) NOT NULL,
  `code` varchar(40) NOT NULL,
  `name` varchar(120) NOT NULL,
  `baseUrl` varchar(200) NOT NULL,
  `connectorType` varchar(20) NOT NULL,
  -- address of the cinema (spec 036; one partner = one cinema until specs 008/029)
  `postalCode` varchar(9) DEFAULT NULL,
  `street` varchar(120) DEFAULT NULL,
  `number` varchar(20) DEFAULT NULL,
  `district` varchar(120) DEFAULT NULL,
  `city` varchar(120) DEFAULT NULL,
  `state` varchar(2) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_partners_public_id` (`publicId`),
  UNIQUE KEY `uk_partners_code` (`code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

-- Events received from partners (HMAC-signed webhook; spec 003). eventId unique per partner.
CREATE TABLE IF NOT EXISTS `partner_events` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `partnerId` bigint NOT NULL,
  `eventId` varchar(64) NOT NULL,
  `type` varchar(30) NOT NULL,
  `showtimeId` varchar(40) NOT NULL,
  `reservationCode` varchar(64) DEFAULT NULL,
  `seats` varchar(60) DEFAULT NULL,
  `chargeId` varchar(64) DEFAULT NULL,
  `chargeMethod` varchar(12) DEFAULT NULL,
  `chargeAmount` decimal(10,2) DEFAULT NULL,
  `transactionId` varchar(64) DEFAULT NULL,
  `paidAt` datetime DEFAULT NULL,
  `invoiceNumber` varchar(30) DEFAULT NULL,
  `occurredAt` datetime NOT NULL,
  `receivedAt` datetime NOT NULL,
  `status` varchar(10) NOT NULL,
  `forwardAttempts` int NOT NULL,
  `forwardedAt` datetime DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_partner_events_partner_event` (`partnerId`, `eventId`),
  KEY `idx_partner_events_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

-- Lock of the scheduled jobs among the replicas (spec 018, R5): one row per job; the time is the database clock
CREATE TABLE IF NOT EXISTS `scheduled_locks` (
  `name` varchar(64) NOT NULL,
  `lockedUntil` datetime(3) NOT NULL,
  `lockedAt` datetime(3) NOT NULL,
  `lockedBy` varchar(255) NOT NULL,
  PRIMARY KEY (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
