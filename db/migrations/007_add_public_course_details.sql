-- 选填的课程详情；已有课程不需要补值即可使用。
ALTER TABLE edu_course
    ADD COLUMN audience VARCHAR(160) NULL COMMENT '适合人群' AFTER description,
    ADD COLUMN learning_objectives VARCHAR(600) NULL COMMENT '学习目标' AFTER audience;

-- 与登录资料分开存储，只有创作者主动保存的名称和简介用于公开展示。
CREATE TABLE edu_creator_profile (
    user_id BIGINT NOT NULL COMMENT '创作者账号 ID',
    display_name VARCHAR(48) NOT NULL COMMENT '公开显示名称',
    bio VARCHAR(400) NOT NULL DEFAULT '' COMMENT '公开简介',
    PRIMARY KEY (user_id),
    CONSTRAINT fk_creator_profile_user FOREIGN KEY (user_id) REFERENCES sys_user (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='创作者公开资料';
