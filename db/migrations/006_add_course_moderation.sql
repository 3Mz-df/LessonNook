-- 非空的下架原因表示这门课正由平台限制发布；已有课程默认没有限制。
ALTER TABLE edu_course
    ADD COLUMN moderation_reason VARCHAR(200) NULL COMMENT '平台下架原因，解除限制后清空' AFTER status;
