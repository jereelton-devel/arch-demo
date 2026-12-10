-- CINEGATE-PARTNER-SIMULATOR (database cinegate_partner_simulator) - SIMULATED partner (cinema) system
-- Loaded by resources/support/docker/mysql/init on a new volume. Hibernate (ddl-auto=update) also creates the tables.
-- The demo showtimes (and their seats) are created at service startup (DemoDataLoader) when there are no showtimes.

CREATE TABLE IF NOT EXISTS `showtimes` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `movieTitle` varchar(160) NOT NULL,
  `room` varchar(40) NOT NULL,
  `startsAt` datetime NOT NULL,
  `durationMinutes` int NOT NULL DEFAULT 120,
  `price` decimal(10,2) NOT NULL,
  `status` varchar(10) NOT NULL DEFAULT 'SCHEDULED',
  -- spec 036: cinema (tenant by X-Api-Key) and the media sent by the partner (poster, banner)
  `tenant` varchar(40) NOT NULL DEFAULT 'CINE-DEMO',
  `posterUrl` varchar(500) DEFAULT NULL,
  `bannerUrl` varchar(500) DEFAULT NULL,
  -- spec 036 (R14): movie sheet sent by the partner, every field optional; lists one item per line
  `movieOriginalTitle` varchar(160) DEFAULT NULL,
  `movieSynopsis` varchar(2000) DEFAULT NULL,
  `movieAgeRating` varchar(2) DEFAULT NULL,
  `movieContentDescriptors` varchar(700) DEFAULT NULL,
  `movieGenres` varchar(250) DEFAULT NULL,
  `movieDirector` varchar(160) DEFAULT NULL,
  `movieCast` varchar(1700) DEFAULT NULL,
  `movieCountry` varchar(60) DEFAULT NULL,
  `movieReleaseYear` int DEFAULT NULL,
  `movieDistributor` varchar(80) DEFAULT NULL,
  `movieTrailerUrl` varchar(500) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_showtimes_tenant` (`tenant`, `startsAt`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

-- Showtime ticket types (defined by the partner; spec 003)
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

-- Charges asked by the platform (spec 026): the customer pays in the partner checkout/PIX; one charge per reservation
CREATE TABLE IF NOT EXISTS `charges` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `chargeId` varchar(36) NOT NULL,
  `reservationId` bigint NOT NULL,
  `method` varchar(12) NOT NULL,
  `amount` decimal(10,2) NOT NULL,
  `status` varchar(10) NOT NULL,
  `expiresAt` datetime NOT NULL,
  `transactionId` varchar(64) DEFAULT NULL,
  `cardIssuer` varchar(6) DEFAULT NULL,
  `paidAt` datetime DEFAULT NULL,
  `refundedAt` datetime DEFAULT NULL,
  `invoiceNumber` varchar(30) DEFAULT NULL,
  `invoiceCanceledAt` datetime DEFAULT NULL,
  `version` bigint NOT NULL DEFAULT 0,
  `createdAt` datetime NOT NULL,
  `updatedAt` datetime NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_charges_charge_id` (`chargeId`),
  UNIQUE KEY `uk_charges_reservation` (`reservationId`),
  CONSTRAINT `fk_charges_reservation` FOREIGN KEY (`reservationId`) REFERENCES `reservations` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
