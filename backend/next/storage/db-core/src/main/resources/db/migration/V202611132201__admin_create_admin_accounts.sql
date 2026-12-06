CREATE TABLE admin_accounts
(
    id         BIGINT      NOT NULL AUTO_INCREMENT,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    status     VARCHAR(20) NOT NULL,
    name       VARCHAR(50) NOT NULL,
    grade      VARCHAR(20) NOT NULL,
    key_hash   VARCHAR(64) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_admin_accounts_key_hash UNIQUE (key_hash)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4;
