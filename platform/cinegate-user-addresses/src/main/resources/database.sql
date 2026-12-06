-- CINEGATE-USER-ADDRESSES (database cinegate_user_addresses)
-- Loaded by support/docker/mysql/init on a new volume. Hibernate (ddl-auto=update) also creates the table.
-- userId (public id, spec 025) references CINEGATE-USERS without a foreign key (each service has its own database).

CREATE TABLE IF NOT EXISTS `user_addresses` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `publicId` char(36) NOT NULL,
  `userId` char(36) NOT NULL,
  `postalCode` varchar(8) NOT NULL,
  `street` varchar(160) DEFAULT NULL,
  `number` varchar(20) NOT NULL,
  `complement` varchar(120) DEFAULT NULL,
  `neighborhood` varchar(120) DEFAULT NULL,
  `city` varchar(120) DEFAULT NULL,
  `state` varchar(2) DEFAULT NULL,
  `createdAt` datetime NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_addresses_public_id` (`publicId`),
  KEY `idx_user_addresses_user` (`userId`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
