-- CINEGATE-INVOICE (database cinegate_invoice)
-- Loaded by support/docker/mysql/init on a new volume. Hibernate (ddl-auto=update) also creates the table.
-- orderId (CINEGATE-ORDER) and partnerId (CINEGATE-PARTNER-INTEGRATION) are references without a foreign key.
-- One invoice per order; the invoice is issued on behalf of the partner (simulated issuer).
-- Spec 016: optional buyer ("CPF on the invoice"); buyerDocument stores the encrypted CPF (AES-256-GCM, "v1:...").

CREATE TABLE IF NOT EXISTS `invoices` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `orderId` bigint NOT NULL,
  `partnerId` bigint NOT NULL,
  `amount` decimal(10,2) NOT NULL,
  `description` varchar(200) NOT NULL,
  `number` varchar(30) NOT NULL,
  `verificationCode` varchar(20) NOT NULL,
  `issuedAt` datetime NOT NULL,
  `buyerName` varchar(120) DEFAULT NULL,
  `buyerDocument` varchar(120) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_invoices_order` (`orderId`),
  UNIQUE KEY `uk_invoices_number` (`number`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

-- Spec 016 (R7): log of each response carrying the full buyer CPF (without the CPF itself).
CREATE TABLE IF NOT EXISTS `personal_data_access_log` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `accessCode` varchar(40) DEFAULT NULL,
  `requesterPartnerId` bigint DEFAULT NULL,
  `subjectType` varchar(20) NOT NULL,
  `subjectId` bigint NOT NULL,
  `purpose` varchar(40) NOT NULL,
  `accessedAt` datetime NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_personal_data_access_subject` (`subjectType`,`subjectId`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
