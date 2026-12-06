CREATE TABLE admin_permissions
(
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    created_at DATETIME(6)  NOT NULL,
    updated_at DATETIME(6)  NOT NULL,
    status     VARCHAR(20)  NOT NULL,
    account_id BIGINT       NOT NULL,
    feature    VARCHAR(100) NOT NULL,
    enabled    TINYINT(1)   NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_admin_permissions_account_id_feature UNIQUE (account_id, feature)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4;
