-- CINEGATE-PARTNER-INTEGRATION (banco cinegate_partner_integration)
-- Carregado pelo resources/support/docker/mysql/init em um volume novo. O Hibernate (ddl-auto=update) tambem cria as tabelas.
-- O parceiro de demonstracao (CINE-DEMO -> CINEGATE-PARTNER-SIMULATOR) e cadastrado na subida do servico
-- (DemoPartnerLoader), com a URL de partner.demo.base-url. A API key nao fica no banco (partner.api-keys[CODIGO]).

CREATE TABLE IF NOT EXISTS `partners` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `code` varchar(40) NOT NULL,
  `name` varchar(120) NOT NULL,
  `baseUrl` varchar(200) NOT NULL,
  `connectorType` varchar(20) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_partners_code` (`code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

-- Eventos recebidos dos parceiros (webhook assinado com HMAC; spec 003). eventId unico por parceiro.
CREATE TABLE IF NOT EXISTS `partner_events` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `partnerId` bigint NOT NULL,
  `eventId` varchar(64) NOT NULL,
  `type` varchar(30) NOT NULL,
  `showtimeId` varchar(40) NOT NULL,
  `reservationCode` varchar(64) DEFAULT NULL,
  `seats` varchar(60) DEFAULT NULL,
  `occurredAt` datetime NOT NULL,
  `receivedAt` datetime NOT NULL,
  `status` varchar(10) NOT NULL,
  `forwardAttempts` int NOT NULL,
  `forwardedAt` datetime DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_partner_events_partner_event` (`partnerId`, `eventId`),
  KEY `idx_partner_events_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
