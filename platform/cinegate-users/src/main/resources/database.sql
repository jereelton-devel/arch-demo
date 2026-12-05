-- CINEGATE-USERS (banco cinegate_users)
-- Carregado pelo support/docker/mysql/init em um volume novo. O Hibernate (ddl-auto=update) tambem cria a tabela.

CREATE TABLE IF NOT EXISTS `users` (
  `id` bigint NOT NULL AUTO_INCREMENT,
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
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_users_email` (`email`),
  UNIQUE KEY `uk_users_document` (`document`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

-- Spec 015: token de validacao do e-mail do cadastro (so o SHA-256; uso unico; o reenvio invalida os anteriores)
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

-- Spec 016 (R7): registro de cada resposta com o CPF completo (sem o CPF). Ex.: identidade do comprador da nota.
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
