-- CINEGATE-ORDER (banco cinegate_order)
-- Carregado pelo resources/support/docker/mysql/init em um volume novo. O Hibernate (ddl-auto=update) tambem cria as tabelas
-- e as colunas novas em bancos existentes.
-- userId (CINEGATE-USERS), partnerId (CINEGATE-PARTNER-INTEGRATION), paymentId (CINEGATE-PAYMENT), showtimeId e
-- reservationCode (sistema do parceiro) sao referencias sem chave estrangeira: cada servico tem seu proprio banco.

CREATE TABLE IF NOT EXISTS `orders` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `orderKey` varchar(64) DEFAULT NULL,
  `userId` bigint NOT NULL,
  `partnerId` bigint NOT NULL,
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
  `paymentId` bigint DEFAULT NULL,
  `pixQrCode` varchar(200) DEFAULT NULL,
  `pixExpiresAt` datetime DEFAULT NULL,
  `refundRequestedAt` datetime DEFAULT NULL,
  `refundedAt` datetime DEFAULT NULL,
  `version` bigint NOT NULL DEFAULT 0,
  `invoiceNumber` varchar(30) DEFAULT NULL,
  `ticketsSent` bit(1) NOT NULL DEFAULT b'0',
  `documentOnInvoice` bit(1) NOT NULL DEFAULT b'0',
  `createdAt` datetime NOT NULL,
  `updatedAt` datetime NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_orders_order_key` (`orderKey`),
  KEY `idx_orders_user` (`userId`),
  KEY `idx_orders_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

-- Tipos de ingresso da sessao copiados no pedido (precos do parceiro; spec 003)
CREATE TABLE IF NOT EXISTS `order_ticket_types` (
  `orderId` bigint NOT NULL,
  `position` int NOT NULL,
  `code` varchar(30) NOT NULL,
  `label` varchar(60) NOT NULL,
  `price` decimal(10,2) NOT NULL,
  PRIMARY KEY (`orderId`, `position`),
  CONSTRAINT `fk_order_ticket_types_order` FOREIGN KEY (`orderId`) REFERENCES `orders` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

-- Tipo de ingresso escolhido para cada assento do pedido (spec 003)
CREATE TABLE IF NOT EXISTS `order_items` (
  `orderId` bigint NOT NULL,
  `position` int NOT NULL,
  `seat` varchar(3) NOT NULL,
  `ticketType` varchar(30) NOT NULL,
  `price` decimal(10,2) NOT NULL,
  PRIMARY KEY (`orderId`, `position`),
  CONSTRAINT `fk_order_items_order` FOREIGN KEY (`orderId`) REFERENCES `orders` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

-- Um ingresso por assento de um pedido pago
CREATE TABLE IF NOT EXISTS `order_tickets` (
  `orderId` bigint NOT NULL,
  `position` int NOT NULL,
  `seat` varchar(3) NOT NULL,
  `code` varchar(14) NOT NULL,
  PRIMARY KEY (`orderId`, `position`),
  UNIQUE KEY `uk_order_tickets_code` (`code`),
  CONSTRAINT `fk_order_tickets_order` FOREIGN KEY (`orderId`) REFERENCES `orders` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

-- Eventos de parceiro ja aplicados aos pedidos (entrega repetida ignorada; spec 003)
CREATE TABLE IF NOT EXISTS `order_partner_events` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `partnerId` bigint NOT NULL,
  `eventId` varchar(100) NOT NULL,
  `type` varchar(30) NOT NULL,
  `orders` int NOT NULL,
  `processedAt` datetime NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_order_partner_events` (`partnerId`, `eventId`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

-- Banco criado antes da spec 003: o ddl-auto=update cria as tabelas e colunas novas, mas NAO altera as existentes.
-- Rode uma vez (ou recrie o volume com docker compose ... down -v):
--   ALTER TABLE orders MODIFY `status` varchar(20) NOT NULL;
--   ALTER TABLE orders MODIFY `total` decimal(10,2) NULL;
