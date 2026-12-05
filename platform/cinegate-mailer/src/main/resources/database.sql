-- CINEGATE-MAILER (banco cinegate_mailer)
-- Carregado pelo support/docker/mysql/init em um volume novo. O Hibernate (ddl-auto=update) tambem cria a tabela.
-- userId referencia CINEGATE-USERS sem chave estrangeira (cada servico tem seu proprio banco).

CREATE TABLE IF NOT EXISTS `messages` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `userId` bigint NOT NULL,
  `recipient` varchar(160) NOT NULL,
  `subject` varchar(200) NOT NULL,
  `body` text NOT NULL,
  `status` varchar(10) NOT NULL,
  `errorMessage` varchar(500) DEFAULT NULL,
  `createdAt` datetime NOT NULL,
  `sentAt` datetime DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_messages_user` (`userId`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
