package com.eams.course.vo;

/** 公开课页和目录共用的课程资料，不包含账号信息或下架原因。 */
public record CatalogCourseVO(Long id, String courseName, String description, String audience,
                              String learningObjectives, Long creatorId, Long freePackageId) {
}
