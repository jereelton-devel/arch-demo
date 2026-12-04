-- MySQL dump 10.13  Distrib 8.0.28, for Linux (x86_64)
--
-- Host: localhost    Database: huntercodexs
-- ------------------------------------------------------
-- Server version	8.0.28-0ubuntu0.20.04.3

/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!50503 SET NAMES utf8mb4 */;
/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;

--
-- Table structure for table `access_control_router`
--

DROP TABLE IF EXISTS `access_control_router`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `access_control_router` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `accessCode` varchar(255) DEFAULT NULL,
  `basicAuth` varchar(255) DEFAULT NULL,
  `grantType` varchar(255) DEFAULT NULL,
  `urlCheckToken` varchar(255) DEFAULT NULL,
  `status` int DEFAULT NULL,
  `createdAt` varchar(255) DEFAULT NULL,
  `updatedAt` varchar(255) DEFAULT NULL,
  `deletedAt` varchar(255) DEFAULT NULL,
  `allowedRoutes` varchar(1000) DEFAULT NULL,
  `partnerCode` varchar(40) DEFAULT NULL,
  `internalAccess` tinyint(1) NOT NULL DEFAULT 0,
  `customerAccess` tinyint(1) NOT NULL DEFAULT 0,
  `anonymousRoutes` varchar(1000) DEFAULT NULL,
  PRIMARY KEY (`id`)
) ENGINE=MyISAM AUTO_INCREMENT=0 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `access_control_router`
--

LOCK TABLES `access_control_router` WRITE;
/*!40000 ALTER TABLE `access_control_router` DISABLE KEYS */;
INSERT INTO `access_control_router` VALUES
(1,'XYZ-123','YXJjaF9kZW1vX2NsaWVudF8xOjExMTExMTExLTIyMjItMzMzMy00NDQ0LTU1NTU1NTU1NTU1NQ==','password','http://localhost:33001/huntercodexs/arch-demo/service-authorizator/api/rest/oauth/v1/oauth/check_token',1,null,null,null,null,null,0,0,null),
(2,'XYZ-456','YXJjaF9kZW1vX2NsaWVudF8yOjExMTExMTExLTIyMjItMzMzMy00NDQ0LTY2NjY2NjY2NjY2Ng==','password','http://localhost:33001/huntercodexs/arch-demo/service-authorizator/api/rest/oauth/v1/oauth/check_token',1,null,null,null,null,null,0,0,null),
-- Parceiro CINE-DEMO (acesso de parceiros): client OAuth2 arch_demo_partner_cine_demo (client_credentials), so alcanca
-- o SERVICE-PARTNER-INTEGRATION e e identificado pelo ROUTER (header X-Partner-Code = CINE-DEMO)
(3,'PTN-CINE-DEMO','YXJjaF9kZW1vX3BhcnRuZXJfY2luZV9kZW1vOjExMTExMTExLTIyMjItMzMzMy00NDQ0LTc3Nzc3Nzc3Nzc3Nw==','client_credentials','http://localhost:33001/huntercodexs/arch-demo/service-authorizator/api/rest/oauth/v1/oauth/check_token',1,null,null,null,'/huntercodexs/arch-demo/service-partner-integration/','CINE-DEMO',0,0,null),
-- Conta de servico interna (spec 003): client OAuth2 arch_demo_internal (client_credentials); unico tipo de
-- Access-Code aceito nas rotas /internal/ (callbacks e jobs entre servicos). Nunca recebe X-Partner-Code.
(4,'SYS-INTERNAL','YXJjaF9kZW1vX2ludGVybmFsOjExMTExMTExLTIyMjItMzMzMy00NDQ0LTg4ODg4ODg4ODg4OA==','client_credentials','http://localhost:33001/huntercodexs/arch-demo/service-authorizator/api/rest/oauth/v1/oauth/check_token',1,null,null,null,null,null,1,0,null),
-- App do cliente final (spec 015): client OAuth2 arch_demo_customer_app (password + refresh_token para o cliente logado,
-- client_credentials para o token anonimo). O ROUTER injeta X-Customer-Id (token customer:{userId}); sem login, so as
-- anonymousRoutes. Parceiros: so a listagem ($ = path exato) e as sessoes (* = um segmento), nunca as reservas.
(5,'APP-WEB','YXJjaF9kZW1vX2N1c3RvbWVyX2FwcDoxMTExMTExMS0yMjIyLTMzMzMtNDQ0NC05OTk5OTk5OTk5OTk=','password','http://localhost:33001/huntercodexs/arch-demo/service-authorizator/api/rest/oauth/v1/oauth/check_token',1,null,null,null,'/huntercodexs/arch-demo/service-users/api/accounts/,/huntercodexs/arch-demo/service-partner-integration/api/partners$,/huntercodexs/arch-demo/service-partner-integration/api/partners/*/showtimes,/huntercodexs/arch-demo/service-order/api/orders',null,0,1,'/huntercodexs/arch-demo/service-users/api/accounts/terms,/huntercodexs/arch-demo/service-users/api/accounts/sign-up,/huntercodexs/arch-demo/service-users/api/accounts/verification,/huntercodexs/arch-demo/service-partner-integration/api/partners$,/huntercodexs/arch-demo/service-partner-integration/api/partners/*/showtimes');
/*!40000 ALTER TABLE `access_control_router` ENABLE KEYS */;
UNLOCK TABLES;


/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;
/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

-- Dump completed on 2022-04-18 14:14:47
