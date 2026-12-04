-- SERVICE-INVOICE (banco arch_demo_invoice)
-- Carregado pelo support/docker/mysql/init em um volume novo. O Hibernate (ddl-auto=update) tambem cria a tabela.
-- orderId (SERVICE-ORDER) e partnerId (SERVICE-PARTNER-INTEGRATION) sao referencias sem chave estrangeira.
-- Uma nota por pedido; a nota e emitida em nome do parceiro (emissor simulado).

CREATE TABLE IF NOT EXISTS `invoices` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `orderId` bigint NOT NULL,
  `partnerId` bigint NOT NULL,
  `amount` decimal(10,2) NOT NULL,
  `description` varchar(200) NOT NULL,
  `number` varchar(30) NOT NULL,
  `verificationCode` varchar(20) NOT NULL,
  `issuedAt` datetime NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_invoices_order` (`orderId`),
  UNIQUE KEY `uk_invoices_number` (`number`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
