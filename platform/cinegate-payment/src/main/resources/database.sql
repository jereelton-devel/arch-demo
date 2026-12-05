-- CINEGATE-PAYMENT (banco cinegate_payment)
-- Carregado pelo resources/support/docker/mysql/init em um volume novo. O Hibernate (ddl-auto=update) tambem cria a tabela.
-- orderId (CINEGATE-ORDER) e referencia sem chave estrangeira: cada servico tem seu proprio banco.
-- O token do cartao nunca e gravado. Status: PENDING (PIX), APPROVED, REFUSED, EXPIRED, REFUNDED (spec 003).

CREATE TABLE IF NOT EXISTS `payments` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `orderId` bigint NOT NULL,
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
  KEY `idx_payments_order` (`orderId`),
  KEY `idx_payments_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
