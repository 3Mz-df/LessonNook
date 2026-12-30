-- 注册时由数据库保证用户名不重复。已有同名账号需先核对归属。
ALTER TABLE sys_user
    ADD UNIQUE KEY uk_sys_user_username (username);

-- 每次提交保留独立记录，申请结果和账号角色分开维护。
CREATE TABLE sys_creator_application (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    reason VARCHAR(500) NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    review_note VARCHAR(300) NULL,
    reviewer_user_id BIGINT NULL,
    submitted_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reviewed_at DATETIME NULL,
    PRIMARY KEY (id),
    KEY idx_creator_application_user (user_id, id),
    KEY idx_creator_application_status (status, id),
    CONSTRAINT chk_creator_application_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED')),
    CONSTRAINT fk_creator_application_user FOREIGN KEY (user_id) REFERENCES sys_user (id) ON DELETE CASCADE,
    CONSTRAINT fk_creator_application_reviewer FOREIGN KEY (reviewer_user_id) REFERENCES sys_user (id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='创作者申请与审核记录';
