-- 在已有 edu_course 表的课程库执行，仅新增课节表。
CREATE TABLE IF NOT EXISTS edu_course_lesson (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '课节 ID',
    course_id BIGINT NOT NULL COMMENT '所属课程 ID',
    title VARCHAR(100) NOT NULL COMMENT '课节标题',
    sort_order INT NOT NULL COMMENT '显示顺序，从 1 开始',
    preview_enabled TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否允许试看',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_course_lesson_order (course_id, sort_order, id),
    CONSTRAINT fk_course_lesson_course FOREIGN KEY (course_id) REFERENCES edu_course (id) ON DELETE RESTRICT,
    CONSTRAINT chk_course_lesson_order CHECK (sort_order > 0),
    CONSTRAINT chk_course_lesson_preview CHECK (preview_enabled IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='课程课节';
