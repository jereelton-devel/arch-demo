-- CINEGATE-SHORTENER (database cinegate_shortener), spec 041
-- Loaded by support/docker/mysql/init on a new volume. Hibernate (ddl-auto=update) also creates the tables.
-- The code is the public id of a link (spec 025): the internal id never leaves this database.
-- No owner, IP or user agent is kept (LGPD); the target may carry a token, so expired links are deleted by a job.

CREATE TABLE IF NOT EXISTS `short_links` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `code` char(12) NOT NULL,
  `targetUrl` varchar(2048) NOT NULL,
  `createdAt` datetime NOT NULL,
  `expiresAt` datetime NOT NULL,
  `clickCount` bigint NOT NULL DEFAULT 0,
  `lastClickedAt` datetime DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_short_links_code` (`code`),
  KEY `idx_short_links_expires_at` (`expiresAt`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

-- Lock of the scheduled jobs among the replicas (spec 018, R5): one row per job; the time is the database clock
CREATE TABLE IF NOT EXISTS `scheduled_locks` (
  `name` varchar(64) NOT NULL,
  `lockedUntil` datetime(3) NOT NULL,
  `lockedAt` datetime(3) NOT NULL,
  `lockedBy` varchar(255) NOT NULL,
  PRIMARY KEY (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
