package com.eams.course.mapper;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.eams.course.vo.CatalogCourseVO;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

public interface CatalogCourseMapper {
    // 学员从公开套餐中发现课程，课程与套餐必须同归属且都已上架。
    String VISIBLE_PACKAGES = """
            FROM edu_package_course pc
            JOIN edu_package p ON p.id = pc.package_id
            WHERE pc.course_id = c.id AND p.status = 1 AND p.owner_user_id <=> c.owner_user_id
            """;
    String FREE_PACKAGE = "(SELECT MIN(p.id) " + VISIBLE_PACKAGES + " AND p.price = 0)";
    String PUBLIC_COURSES = """
            FROM edu_course c
            WHERE c.status = 1 AND c.moderation_reason IS NULL
            """ + " AND EXISTS (SELECT 1 " + VISIBLE_PACKAGES + ") ";
    String PUBLIC_DETAILS = """
            SELECT c.id, c.course_name AS courseName, c.description, c.audience,
                   c.learning_objectives AS learningObjectives, c.owner_user_id AS creatorId,
            """ + FREE_PACKAGE + " AS freePackageId " + PUBLIC_COURSES;

    @Select(PUBLIC_DETAILS + " AND c.id = #{courseId}")
    CatalogCourseVO findPublicCourse(@Param("courseId") Long courseId);

    @Select("SELECT COUNT(*) " + PUBLIC_COURSES)
    long countPublicCourses();

    @Select("SELECT COUNT(*) " + PUBLIC_COURSES + " AND c.owner_user_id = #{creatorId}")
    long countCreatorCourses(@Param("creatorId") Long creatorId);

    @Select(PUBLIC_DETAILS + " ORDER BY c.id DESC")
    List<CatalogCourseVO> listPublicCourses(Page<CatalogCourseVO> page);

    @Select(PUBLIC_DETAILS + " AND c.owner_user_id = #{creatorId} ORDER BY c.id DESC")
    List<CatalogCourseVO> listCreatorCourses(Page<CatalogCourseVO> page, @Param("creatorId") Long creatorId);

    @Select("SELECT EXISTS (SELECT 1 " + PUBLIC_COURSES + " AND c.id = #{courseId})")
    boolean isPublic(@Param("courseId") Long courseId);

    @Select("SELECT " + FREE_PACKAGE + " FROM edu_course c"
            + " WHERE c.id = #{courseId} AND c.status = 1 AND c.moderation_reason IS NULL")
    Long findFreePackage(@Param("courseId") Long courseId);
}
