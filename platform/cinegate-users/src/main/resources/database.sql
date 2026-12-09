-- CINEGATE-USERS (database cinegate_users)
-- Loaded by support/docker/mysql/init on a new volume. Hibernate (ddl-auto=update) also creates the table.

CREATE TABLE IF NOT EXISTS `users` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `publicId` char(36) NOT NULL,
  `name` varchar(120) NOT NULL,
  `email` varchar(160) NOT NULL,
  `phone` varchar(20) DEFAULT NULL,
  `birthDate` date DEFAULT NULL,
  `createdAt` datetime NOT NULL,
  `updatedAt` datetime NOT NULL,
  `status` varchar(30) NOT NULL DEFAULT 'ACTIVE',
  `document` varchar(11) DEFAULT NULL,
  `termsVersion` varchar(20) DEFAULT NULL,
  `termsAcceptedAt` datetime DEFAULT NULL,
  `emailVerifiedAt` datetime DEFAULT NULL,
  `pendingEmail` varchar(160) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_users_public_id` (`publicId`),
  UNIQUE KEY `uk_users_email` (`email`),
  UNIQUE KEY `uk_users_document` (`document`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

-- Spec 015: sign-up e-mail verification token (SHA-256 only; single use; resending invalidates the previous ones)
CREATE TABLE IF NOT EXISTS `user_email_verifications` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `userId` bigint NOT NULL,
  `tokenHash` char(64) NOT NULL,
  `expiresAt` datetime NOT NULL,
  `usedAt` datetime DEFAULT NULL,
  `createdAt` datetime NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_email_verifications_token` (`tokenHash`),
  KEY `ix_user_email_verifications_user` (`userId`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

-- Spec 017: links of the account self-service (password reset, e-mail change); SHA-256 only, single use
CREATE TABLE IF NOT EXISTS `user_account_tokens` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `userId` bigint NOT NULL,
  `purpose` varchar(20) NOT NULL,
  `tokenHash` char(64) NOT NULL,
  `newEmail` varchar(160) DEFAULT NULL,
  `expiresAt` datetime NOT NULL,
  `usedAt` datetime DEFAULT NULL,
  `createdAt` datetime NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_account_tokens_token` (`tokenHash`),
  KEY `ix_user_account_tokens_user` (`userId`, `purpose`),
  CONSTRAINT `fk_user_account_tokens_user` FOREIGN KEY (`userId`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

-- Spec 016 (R7): log of each response carrying the full CPF (without the CPF itself). E.g.: invoice buyer identity.
CREATE TABLE IF NOT EXISTS `personal_data_access_log` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `accessCode` varchar(40) DEFAULT NULL,
  `subjectType` varchar(20) NOT NULL,
  `subjectId` bigint NOT NULL,
  `purpose` varchar(40) NOT NULL,
  `reference` varchar(60) DEFAULT NULL,
  `accessedAt` datetime NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_personal_data_access_subject` (`subjectType`,`subjectId`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
