package com.eams.course.mapper;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.eams.course.vo.LearningCourseDetailVO.Lesson;
import com.eams.course.vo.LearningCourseVO;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

public interface CourseLearningMapper {
    // 领取事务内锁定套餐、关联和课程，避免校验后才收到改价或下架。
    @Select("""
            SELECT c.id
            FROM edu_package_course pc
            JOIN edu_package p ON p.id = pc.package_id
            JOIN edu_course c ON c.id = pc.course_id
            WHERE p.id = #{packageId} AND c.id = #{courseId}
              AND p.price = 0 AND p.status = #{packageStatus} AND c.status = #{courseStatus}
              AND p.owner_user_id <=> c.owner_user_id
            FOR SHARE
            """)
    Long lockEligibleCourse(@Param("packageId") Long packageId, @Param("courseId") Long courseId,
                            @Param("packageStatus") int packageStatus, @Param("courseStatus") int courseStatus);

    @Insert("""
            INSERT INTO edu_course_enrollment (user_id, course_id) VALUES (#{userId}, #{courseId})
            ON DUPLICATE KEY UPDATE create_time = edu_course_enrollment.create_time
            """)
    void enroll(@Param("userId") Long userId, @Param("courseId") Long courseId);

    @Select("SELECT id FROM edu_course_enrollment WHERE user_id = #{userId} AND course_id = #{courseId}")
    Long findEnrollment(@Param("userId") Long userId, @Param("courseId") Long courseId);

    @Select("""
            SELECT e.course_id
            FROM edu_course_enrollment e
            JOIN edu_package_course pc ON pc.course_id = e.course_id
            WHERE e.user_id = #{userId} AND pc.package_id = #{packageId}
            """)
    List<Long> listEnrolledCourseIds(@Param("userId") Long userId, @Param("packageId") Long packageId);

    @Select("""
            SELECT c.id, c.course_name AS courseName, c.description, c.status = #{publishedStatus} AS available,
                   l.title AS lastLessonTitle, COALESCE(p.position_seconds, 0) AS positionSeconds
            FROM edu_course_enrollment e
            JOIN edu_course c ON c.id = e.course_id
            LEFT JOIN edu_lesson_progress p ON p.enrollment_id = e.id AND p.lesson_id = (
                SELECT recent.lesson_id FROM edu_lesson_progress recent
                WHERE recent.enrollment_id = e.id
                ORDER BY recent.update_time DESC, recent.lesson_id DESC LIMIT 1
            )
            LEFT JOIN edu_course_lesson l ON l.id = p.lesson_id
            WHERE e.user_id = #{userId}
            ORDER BY COALESCE(p.update_time, e.create_time) DESC, e.id DESC
            """)
    List<LearningCourseVO> listCourses(Page<LearningCourseVO> page, @Param("userId") Long userId,
                                       @Param("publishedStatus") int publishedStatus);

    @Select("""
            SELECT l.id, l.title, l.sort_order AS sortOrder, l.video_key IS NOT NULL AS videoAvailable,
                   COALESCE(p.position_seconds, 0) AS positionSeconds, COALESCE(p.completed, 0) AS completed
            FROM edu_course_lesson l
            LEFT JOIN edu_lesson_progress p ON p.lesson_id = l.id AND p.enrollment_id = #{enrollmentId}
            WHERE l.course_id = #{courseId}
            ORDER BY l.sort_order, l.id
            """)
    List<Lesson> listLessons(@Param("enrollmentId") Long enrollmentId, @Param("courseId") Long courseId);

    @Select("""
            SELECT lesson_id FROM edu_lesson_progress WHERE enrollment_id = #{enrollmentId}
            ORDER BY update_time DESC, lesson_id DESC LIMIT 1
            """)
    Long findLastLessonId(@Param("enrollmentId") Long enrollmentId);

    // 写进度时锁定当前课程和课节，和课程下架、课节删除串行处理。
    @Select("""
            SELECT l.id FROM edu_course_lesson l
            JOIN edu_course c ON c.id = l.course_id
            WHERE c.id = #{courseId} AND c.status = #{publishedStatus}
              AND l.id = #{lessonId} AND l.video_key IS NOT NULL
            FOR SHARE
            """)
    Long lockPlayableLesson(@Param("courseId") Long courseId, @Param("lessonId") Long lessonId,
                            @Param("publishedStatus") int publishedStatus);

    @Insert("""
            INSERT INTO edu_lesson_progress (enrollment_id, lesson_id, position_seconds, completed)
            VALUES (#{enrollmentId}, #{lessonId}, #{positionSeconds}, #{completed})
            ON DUPLICATE KEY UPDATE position_seconds = #{positionSeconds},
                completed = (edu_lesson_progress.completed OR #{completed}), update_time = CURRENT_TIMESTAMP(6)
            """)
    void saveProgress(@Param("enrollmentId") Long enrollmentId, @Param("lessonId") Long lessonId,
                      @Param("positionSeconds") int positionSeconds, @Param("completed") boolean completed);
}
