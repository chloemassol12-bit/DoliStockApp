CREATE TABLE llx_dolistock_line (
    rowid integer AUTO_INCREMENT PRIMARY KEY,
    entity integer NOT NULL,
    list_uuid varchar(36) NOT NULL,
    line_uuid varchar(36) NOT NULL,
    payload_hash char(64) NOT NULL,
    fk_user integer NOT NULL,
    sent_at datetime NOT NULL,
    label varchar(255) NOT NULL,
    warehouse_id integer NOT NULL,
    mode varchar(16) NOT NULL,
    article_code varchar(128) NOT NULL,
    quantity integer NOT NULL,
    status varchar(16) NOT NULL,
    reason varchar(255),
    movement_id integer,
    UNIQUE (entity, line_uuid)
) ENGINE=InnoDB;
