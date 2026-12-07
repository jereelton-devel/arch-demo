-- CINEGATE-ORDER (database cinegate_order)
-- Loaded by resources/support/docker/mysql/init on a new volume. Hibernate (ddl-auto=update) also creates the tables
-- and the new columns in existing databases.
-- userId (CINEGATE-USERS), partnerId (CINEGATE-PARTNER-INTEGRATION), paymentId (CINEGATE-PAYMENT), showtimeId and
-- reservationCode (partner system) are references without a foreign key: each service has its own database.
-- userId, partnerId and paymentId are public ids (UUID, spec 025); publicId is the only id of the order that leaves
-- this database.

CREATE TABLE IF NOT EXISTS `orders` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `publicId` char(36) NOT NULL,
  `orderKey` varchar(64) DEFAULT NULL,
  `userId` char(36) NOT NULL,
  `partnerId` char(36) NOT NULL,
  `showtimeId` varchar(40) NOT NULL,
  `movieTitle` varchar(160) NOT NULL,
  `startsAt` datetime NOT NULL,
  `seats` varchar(60) NOT NULL,
  `unitPrice` decimal(10,2) NOT NULL,
  `total` decimal(10,2) DEFAULT NULL,
  `reservationCode` varchar(64) NOT NULL,
  `expiresAt` datetime DEFAULT NULL,
  `status` varchar(20) NOT NULL,
  `cancelReason` varchar(20) DEFAULT NULL,
  `confirmedAt` datetime DEFAULT NULL,
  `chargeId` varchar(64) DEFAULT NULL,
  `chargeMethod` varchar(12) DEFAULT NULL,
  `checkoutUrl` varchar(512) DEFAULT NULL,
  `pixQrCode` varchar(512) DEFAULT NULL,
  `chargeExpiresAt` datetime DEFAULT NULL,
  `transactionId` varchar(64) DEFAULT NULL,
  `paidAt` datetime DEFAULT NULL,
  `lateChargeAt` datetime DEFAULT NULL,
  `refundRequestedAt` datetime DEFAULT NULL,
  `refundedAt` datetime DEFAULT NULL,
  `version` bigint NOT NULL DEFAULT 0,
  `invoiceNumber` varchar(30) DEFAULT NULL,
  `ticketsSent` bit(1) NOT NULL DEFAULT b'0',
  `ticketsMailAttempts` int NOT NULL DEFAULT 0,
  `invoiceCheckedAt` datetime DEFAULT NULL,
  `invoiceOverdueAt` datetime DEFAULT NULL,
  `invoiceCanceledAt` datetime DEFAULT NULL,
  `endsAt` datetime DEFAULT NULL,
  `lateEntryAcceptedAt` datetime DEFAULT NULL,
  `paidConfirmedAt` datetime DEFAULT NULL,
  `customerCancelReason` varchar(30) DEFAULT NULL,
  `customerCancelComment` varchar(300) DEFAULT NULL,
  `createdAt` datetime NOT NULL,
  `updatedAt` datetime NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_orders_public_id` (`publicId`),
  UNIQUE KEY `uk_orders_order_key` (`orderKey`),
  KEY `idx_orders_user` (`userId`),
  KEY `idx_orders_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

-- Showtime ticket types copied into the order (partner prices; spec 003)
CREATE TABLE IF NOT EXISTS `order_ticket_types` (
  `orderId` bigint NOT NULL,
  `position` int NOT NULL,
  `code` varchar(30) NOT NULL,
  `label` varchar(60) NOT NULL,
  `price` decimal(10,2) NOT NULL,
  PRIMARY KEY (`orderId`, `position`),
  CONSTRAINT `fk_order_ticket_types_order` FOREIGN KEY (`orderId`) REFERENCES `orders` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

-- Ticket type chosen for each seat of the order (spec 003)
CREATE TABLE IF NOT EXISTS `order_items` (
  `orderId` bigint NOT NULL,
  `position` int NOT NULL,
  `seat` varchar(3) NOT NULL,
  `ticketType` varchar(30) NOT NULL,
  `price` decimal(10,2) NOT NULL,
  PRIMARY KEY (`orderId`, `position`),
  CONSTRAINT `fk_order_items_order` FOREIGN KEY (`orderId`) REFERENCES `orders` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

-- One ticket per seat of a paid order
CREATE TABLE IF NOT EXISTS `order_tickets` (
  `orderId` bigint NOT NULL,
  `position` int NOT NULL,
  `seat` varchar(3) NOT NULL,
  `code` varchar(14) NOT NULL,
  PRIMARY KEY (`orderId`, `position`),
  UNIQUE KEY `uk_order_tickets_code` (`code`),
  CONSTRAINT `fk_order_tickets_order` FOREIGN KEY (`orderId`) REFERENCES `orders` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

-- Partner events already applied to orders (repeated delivery ignored; spec 003)
CREATE TABLE IF NOT EXISTS `order_partner_events` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `partnerId` char(36) NOT NULL,
  `eventId` varchar(100) NOT NULL,
  `type` varchar(30) NOT NULL,
  `orders` int NOT NULL,
  `processedAt` datetime NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_order_partner_events` (`partnerId`, `eventId`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

-- Lock of the scheduled jobs among the replicas (spec 018, R5): one row per job; the time is the database clock
CREATE TABLE IF NOT EXISTS `scheduled_locks` (
  `name` varchar(64) NOT NULL,
  `lockedUntil` datetime(3) NOT NULL,
  `lockedAt` datetime(3) NOT NULL,
  `lockedBy` varchar(255) NOT NULL,
  PRIMARY KEY (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

-- Database created before spec 003: ddl-auto=update creates the new tables and columns, but does NOT alter existing ones.
-- Run once (or recreate the volume with docker compose ... down -v):
--   ALTER TABLE orders MODIFY `status` varchar(20) NOT NULL;
--   ALTER TABLE orders MODIFY `total` decimal(10,2) NULL;
