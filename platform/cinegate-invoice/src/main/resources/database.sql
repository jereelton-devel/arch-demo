-- CINEGATE-INVOICE (banco cinegate_invoice)
-- Carregado pelo support/docker/mysql/init em um volume novo. O Hibernate (ddl-auto=update) tambem cria a tabela.
-- orderId (CINEGATE-ORDER) e partnerId (CINEGATE-PARTNER-INTEGRATION) sao referencias sem chave estrangeira.
-- Uma nota por pedido; a nota e emitida em nome do parceiro (emissor simulado).
-- Spec 016: comprador opcional ("CPF na nota"); buyerDocument guarda o CPF cifrado (AES-256-GCM, "v1:...").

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

-- Spec 016 (R7): registro de cada resposta com o CPF completo do comprador (sem o CPF).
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
