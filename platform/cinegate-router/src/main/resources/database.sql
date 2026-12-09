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
(1,'XYZ-123','Y2luZWdhdGVfY2xpZW50XzE6MTExMTExMTEtMjIyMi0zMzMzLTQ0NDQtNTU1NTU1NTU1NTU1','password','http://localhost:33001/huntercodexs/api/v1/cinegate/oauth/check_token',1,null,null,null,null,null,0,0,null),
(2,'XYZ-456','Y2luZWdhdGVfY2xpZW50XzI6MTExMTExMTEtMjIyMi0zMzMzLTQ0NDQtNjY2NjY2NjY2NjY2','password','http://localhost:33001/huntercodexs/api/v1/cinegate/oauth/check_token',1,null,null,null,null,null,0,0,null),
-- Partner CINE-DEMO (partner access): OAuth2 client cinegate_partner_cine_demo (client_credentials), reaches only
-- CINEGATE-PARTNER-INTEGRATION and is identified by the ROUTER (header X-Partner-Code = CINE-DEMO)
(3,'PTN-CINE-DEMO','Y2luZWdhdGVfcGFydG5lcl9jaW5lX2RlbW86MTExMTExMTEtMjIyMi0zMzMzLTQ0NDQtNzc3Nzc3Nzc3Nzc3','client_credentials','http://localhost:33001/huntercodexs/api/v1/cinegate/oauth/check_token',1,null,null,null,'/huntercodexs/api/v1/cinegate/partners','CINE-DEMO',0,0,null),
-- Internal service account (spec 003): OAuth2 client cinegate_internal (client_credentials); the only kind of
-- Access-Code accepted on /internal/ routes (callbacks and jobs between services). Never gets X-Partner-Code.
(4,'SYS-INTERNAL','Y2luZWdhdGVfaW50ZXJuYWw6MTExMTExMTEtMjIyMi0zMzMzLTQ0NDQtODg4ODg4ODg4ODg4','client_credentials','http://localhost:33001/huntercodexs/api/v1/cinegate/oauth/check_token',1,null,null,null,null,null,1,0,null),
-- End customer app (spec 015): OAuth2 client cinegate_customer_app (password + refresh_token for the logged-in customer,
-- client_credentials for the anonymous token). The ROUTER injects X-Customer-Id (token customer:{userId}); without login,
-- only the anonymousRoutes. Partners: only the list ($ = exact path) and the showtimes (* = one segment), never reservations.
-- Postal code lookup (spec 014, D3): /address and the /check-rules it calls with the same token, to fill in the sign-up form.
(5,'APP-WEB','Y2luZWdhdGVfY3VzdG9tZXJfYXBwOjExMTExMTExLTIyMjItMzMzMy00NDQ0LTk5OTk5OTk5OTk5OQ==','password','http://localhost:33001/huntercodexs/api/v1/cinegate/oauth/check_token',1,null,null,null,'/huntercodexs/api/v1/cinegate/accounts/,/huntercodexs/api/v1/cinegate/partners$,/huntercodexs/api/v1/cinegate/partners/*/showtimes,/huntercodexs/api/v1/cinegate/orders,/huntercodexs/api/v1/cinegate/address$,/huntercodexs/api/v1/cinegate/check-rules$',null,0,1,'/huntercodexs/api/v1/cinegate/accounts/terms,/huntercodexs/api/v1/cinegate/accounts/sign-up,/huntercodexs/api/v1/cinegate/accounts/verification,/huntercodexs/api/v1/cinegate/accounts/password/forgot,/huntercodexs/api/v1/cinegate/accounts/password/reset,/huntercodexs/api/v1/cinegate/accounts/email/confirmation,/huntercodexs/api/v1/cinegate/partners$,/huntercodexs/api/v1/cinegate/partners/*/showtimes,/huntercodexs/api/v1/cinegate/address$,/huntercodexs/api/v1/cinegate/check-rules$'),
-- Second demo partner CINE-CENTRO (spec 036): same rules as PTN-CINE-DEMO, X-Partner-Code = CINE-CENTRO
(6,'PTN-CINE-CENTRO','Y2luZWdhdGVfcGFydG5lcl9jaW5lX2NlbnRybzoxMTExMTExMS0yMjIyLTMzMzMtNDQ0NC1hYWFhYWFhYWFhYWE=','client_credentials','http://localhost:33001/huntercodexs/api/v1/cinegate/oauth/check_token',1,null,null,null,'/huntercodexs/api/v1/cinegate/partners','CINE-CENTRO',0,0,null);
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
