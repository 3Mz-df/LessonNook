package com.eams.course.vo;

/** 只返回课程的汇总人数，不返回学员身份。 */
public record CreatorCourseInsightsVO(long enrolledLearners, long completedLearners, int lessonCount) {
}
