ALTER TABLE edu_course_lesson
    ADD COLUMN video_key CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NULL COMMENT '视频文件标识'
    AFTER preview_enabled;
