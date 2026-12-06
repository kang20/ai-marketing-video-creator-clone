CREATE TABLE admin_audits
(
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    created_at   DATETIME(6)  NOT NULL,
    updated_at   DATETIME(6)  NOT NULL,
    status       VARCHAR(20)  NOT NULL,
    account_id   BIGINT       NOT NULL,
    feature      VARCHAR(100) NULL,
    target       VARCHAR(255) NULL,
    request_path VARCHAR(255) NOT NULL,
    result       VARCHAR(30)  NOT NULL,
    http_status  INT          NOT NULL,
    reason       VARCHAR(500) NULL,
    client_ip    VARCHAR(45)  NOT NULL,
    requested_at DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    KEY ix_admin_audits_account_id (account_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4;
