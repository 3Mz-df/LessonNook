-- 现有账号默认作为学员。首位平台管理员由运营者明确指定。
ALTER TABLE sys_user
    ADD COLUMN platform_role VARCHAR(16) NOT NULL DEFAULT 'LEARNER' COMMENT '平台角色',
    ADD CONSTRAINT chk_sys_user_platform_role CHECK (platform_role IN ('ADMIN', 'CREATOR', 'LEARNER'));

-- 空归属表示平台管理的存量内容，保留原有课程、课包、课节和关联。
ALTER TABLE edu_course
    ADD COLUMN owner_user_id BIGINT NULL COMMENT '内容所有者的账号 ID',
    ADD INDEX idx_edu_course_owner (owner_user_id, id),
    ADD CONSTRAINT fk_edu_course_owner FOREIGN KEY (owner_user_id) REFERENCES sys_user (id) ON DELETE SET NULL;

ALTER TABLE edu_package
    ADD COLUMN owner_user_id BIGINT NULL COMMENT '内容所有者的账号 ID',
    ADD INDEX idx_edu_package_owner (owner_user_id, id),
    ADD CONSTRAINT fk_edu_package_owner FOREIGN KEY (owner_user_id) REFERENCES sys_user (id) ON DELETE SET NULL;
