-- CINEGATE-PAYMENT (database cinegate_payment)
-- Loaded by resources/support/docker/mysql/init on a new volume. Hibernate (ddl-auto=update) also creates the table.
-- orderId (CINEGATE-ORDER) is a reference without a foreign key: each service has its own database.
-- orderId is the public id of the order and publicId the only id of the payment that leaves this database (UUID,
-- spec 025).
-- The card token is never stored. Status: PENDING (PIX), APPROVED, REFUSED, EXPIRED, REFUNDED (spec 003).

CREATE TABLE IF NOT EXISTS `payments` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `publicId` char(36) NOT NULL,
  `orderId` char(36) NOT NULL,
  `amount` decimal(10,2) NOT NULL,
  `method` varchar(20) NOT NULL,
  `status` varchar(10) NOT NULL,
  `transactionId` varchar(40) DEFAULT NULL,
  `refusalReason` varchar(120) DEFAULT NULL,
  `pixQrCode` varchar(200) DEFAULT NULL,
  `expiresAt` datetime DEFAULT NULL,
  `settledAt` datetime DEFAULT NULL,
  `refundId` varchar(40) DEFAULT NULL,
  `refundedAt` datetime DEFAULT NULL,
  `notifiedAt` datetime DEFAULT NULL,
  `createdAt` datetime NOT NULL,
  `version` bigint NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_payments_public_id` (`publicId`),
  KEY `idx_payments_order` (`orderId`),
  KEY `idx_payments_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
