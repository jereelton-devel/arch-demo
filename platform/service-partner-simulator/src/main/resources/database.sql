-- SERVICE-PARTNER-SIMULATOR (banco arch_demo_partner_simulator) - sistema SIMULADO de um parceiro (cinema)
-- Carregado pelo resources/support/docker/mysql/init em um volume novo. O Hibernate (ddl-auto=update) tambem cria as tabelas.
-- As sessoes de demonstracao (e seus assentos) sao criadas na subida do servico (DemoDataLoader) quando nao ha sessoes.

CREATE TABLE IF NOT EXISTS `showtimes` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `movieTitle` varchar(160) NOT NULL,
  `room` varchar(40) NOT NULL,
  `startsAt` datetime NOT NULL,
  `price` decimal(10,2) NOT NULL,
  `status` varchar(10) NOT NULL DEFAULT 'SCHEDULED',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

-- Tipos de ingresso da sessao (definidos pelo parceiro; spec 003)
CREATE TABLE IF NOT EXISTS `ticket_types` (
  `showtimeId` bigint NOT NULL,
  `position` int NOT NULL,
  `code` varchar(30) NOT NULL,
  `label` varchar(60) NOT NULL,
  `price` decimal(10,2) NOT NULL,
  PRIMARY KEY (`showtimeId`, `position`),
  CONSTRAINT `fk_ticket_types_showtime` FOREIGN KEY (`showtimeId`) REFERENCES `showtimes` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

CREATE TABLE IF NOT EXISTS `seats` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `showtimeId` bigint NOT NULL,
  `code` varchar(3) NOT NULL,
  `status` varchar(10) NOT NULL,
  `kind` varchar(12) DEFAULT NULL,
  `version` bigint NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_seats_showtime_code` (`showtimeId`, `code`),
  CONSTRAINT `fk_seats_showtime` FOREIGN KEY (`showtimeId`) REFERENCES `showtimes` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

CREATE TABLE IF NOT EXISTS `reservations` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `code` varchar(64) NOT NULL,
  `showtimeId` bigint NOT NULL,
  `seats` varchar(60) NOT NULL,
  `status` varchar(10) NOT NULL,
  `idempotencyKey` varchar(64) DEFAULT NULL,
  `expiresAt` datetime DEFAULT NULL,
  `createdAt` datetime NOT NULL,
  `updatedAt` datetime NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_reservations_code` (`code`),
  UNIQUE KEY `uk_reservations_idempotency_key` (`idempotencyKey`),
  KEY `idx_reservations_status_expires` (`status`, `expiresAt`),
  CONSTRAINT `fk_reservations_showtime` FOREIGN KEY (`showtimeId`) REFERENCES `showtimes` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
