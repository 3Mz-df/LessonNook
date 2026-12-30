package com.eams.course.vo;

/** 公开课节目录只展示学员可见的字段。 */
public record CatalogLessonVO(Long id, String title, Integer sortOrder, boolean previewAvailable) {
}
