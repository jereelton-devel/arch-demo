-- CINEGATE-MAILER (database cinegate_mailer)
-- Loaded by support/docker/mysql/init on a new volume. Hibernate (ddl-auto=update) also creates the table.
-- userId (public id, spec 025) references CINEGATE-USERS without a foreign key (each service has its own database).

CREATE TABLE IF NOT EXISTS `messages` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `publicId` char(36) NOT NULL,
  `userId` char(36) NOT NULL,
  `recipient` varchar(160) NOT NULL,
  `subject` varchar(200) NOT NULL,
  `body` text NOT NULL,
  `status` varchar(10) NOT NULL,
  `errorMessage` varchar(500) DEFAULT NULL,
  `createdAt` datetime NOT NULL,
  `sentAt` datetime DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_messages_public_id` (`publicId`),
  KEY `idx_messages_user` (`userId`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
