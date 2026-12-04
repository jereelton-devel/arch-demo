-- Tables used by JdbcTokenStore (spring-security-oauth2). Executed at startup (spring.datasource.schema).
CREATE TABLE IF NOT EXISTS oauth_access_token (
  token_id VARCHAR(256),
  token MEDIUMBLOB,
  authentication_id VARCHAR(256) PRIMARY KEY,
  user_name VARCHAR(256),
  client_id VARCHAR(256),
  authentication MEDIUMBLOB,
  refresh_token VARCHAR(256)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS oauth_refresh_token (
  token_id VARCHAR(256),
  token MEDIUMBLOB,
  authentication MEDIUMBLOB
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
