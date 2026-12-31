package com.eams.course.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.eams.course.entity.EduCourse;
import com.eams.course.entity.EduPackageCourse;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 套餐关联课程数据库接口
 */
public interface EduPackageCourseMapper extends BaseMapper<EduPackageCourse> {
    // 公开目录只返回已上架的套餐及其同归属的已上架课程。
    @Select("""
            SELECT c.id, c.course_name AS courseName, c.description
            FROM edu_package_course pc
            JOIN edu_package p ON p.id = pc.package_id
            JOIN edu_course c ON c.id = pc.course_id
            WHERE pc.package_id = #{packageId}
              AND p.status = #{packageStatus}
              AND c.status = #{courseStatus} AND c.moderation_reason IS NULL
              AND p.owner_user_id <=> c.owner_user_id
            ORDER BY c.id
            """)
    List<EduCourse> listPublishedCourses(@Param("packageId") Long packageId,
                                        @Param("packageStatus") int packageStatus,
                                        @Param("courseStatus") int courseStatus);
}
