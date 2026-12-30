package com.eams.course.vo;

import com.eams.course.entity.EduCourse;

import java.util.List;

/** 套餐详情和学员可浏览的课程目录。 */
public record CatalogPackageDetailVO(CatalogPackageVO packageInfo, List<CourseItem> courses) {
    public record CourseItem(Long id, String courseName, String description) {
        public static CourseItem from(EduCourse course) {
            return new CourseItem(course.getId(), course.getCourseName(), course.getDescription());
        }
    }
}
