package com.eams.course.vo;

/** 我的课程列表中的课程和最近学习位置。 */
public record LearningCourseVO(Long id, String courseName, String description, boolean available,
                               String lastLessonTitle, int positionSeconds, int lessonCount, int completedLessons) {
}
