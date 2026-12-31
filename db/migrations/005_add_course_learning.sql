-- 已领取的课程。一个账号对同一门课程只保留一条领取记录。
CREATE TABLE IF NOT EXISTS edu_course_enrollment (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '领取记录 ID',
    user_id BIGINT NOT NULL COMMENT '学员账号 ID',
    course_id BIGINT NOT NULL COMMENT '课程 ID',
    create_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '领取时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_enrollment_user_course (user_id, course_id),
    KEY idx_enrollment_course (course_id),
    CONSTRAINT fk_enrollment_user FOREIGN KEY (user_id) REFERENCES sys_user (id) ON DELETE CASCADE,
    CONSTRAINT fk_enrollment_course FOREIGN KEY (course_id) REFERENCES edu_course (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='学员课程领取记录';

-- 分课节保存最近的播放位置。删除课节或领取记录时清理对应进度。
CREATE TABLE IF NOT EXISTS edu_lesson_progress (
    enrollment_id BIGINT NOT NULL COMMENT '领取记录 ID',
    lesson_id BIGINT NOT NULL COMMENT '课节 ID',
    position_seconds INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '播放到第几秒',
    completed TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否看完',
    update_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '最近保存时间',
    PRIMARY KEY (enrollment_id, lesson_id),
    KEY idx_progress_recent (enrollment_id, update_time, lesson_id),
    KEY idx_progress_lesson (lesson_id),
    CONSTRAINT fk_progress_enrollment FOREIGN KEY (enrollment_id) REFERENCES edu_course_enrollment (id) ON DELETE CASCADE,
    CONSTRAINT fk_progress_lesson FOREIGN KEY (lesson_id) REFERENCES edu_course_lesson (id) ON DELETE CASCADE,
    CONSTRAINT chk_progress_completed CHECK (completed IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='学员课节进度';
