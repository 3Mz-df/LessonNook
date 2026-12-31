package com.eams.course.vo;

import java.util.List;

/** 学员可学习的课节目录和个人进度，不返回文件存储标识。 */
public record LearningCourseDetailVO(Long id, String courseName, String description, Long lastLessonId,
                                     List<Lesson> lessons) {
    public record Lesson(Long id, String title, Integer sortOrder, boolean videoAvailable,
                         int positionSeconds, boolean completed) {
    }
}
