CREATE TABLE IF NOT EXISTS users (
  id BIGINT NOT NULL AUTO_INCREMENT,
  name VARCHAR(255) NOT NULL,
  role VARCHAR(255) NOT NULL,
  email VARCHAR(255) NOT NULL,
  password VARCHAR(255) NOT NULL,
  active BOOLEAN,
  department VARCHAR(100),
  PRIMARY KEY (id),
  UNIQUE KEY uk_users_email (email)
);

CREATE TABLE IF NOT EXISTS access_requests (
  id BIGINT NOT NULL AUTO_INCREMENT,
  requester_id BIGINT NOT NULL,
  resource_type VARCHAR(32) NOT NULL,
  resource_name VARCHAR(255) NOT NULL,
  justification VARCHAR(1000) NOT NULL,
  status VARCHAR(32) NOT NULL,
  requested_at DATETIME NOT NULL,
  decided_at DATETIME,
  decided_by_id BIGINT,
  decision_note VARCHAR(1000),
  PRIMARY KEY (id)
);
