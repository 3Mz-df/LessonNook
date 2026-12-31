package com.eams.course.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.eams.common.api.PageResult;
import com.eams.common.context.UserContext;
import com.eams.common.enums.PlatformRole;
import com.eams.common.enums.ResultCode;
import com.eams.common.exception.BizException;
import com.eams.course.dto.LessonProgressDTO;
import com.eams.course.entity.EduCourse;
import com.eams.course.entity.EduCourseLesson;
import com.eams.course.enums.CourseStatus;
import com.eams.course.enums.PackageStatus;
import com.eams.course.mapper.CourseLearningMapper;
import com.eams.course.mapper.EduCourseLessonMapper;
import com.eams.course.mapper.EduCourseMapper;
import com.eams.course.vo.LearningCourseDetailVO;
import com.eams.course.vo.LearningCourseVO;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

@Service
public class CourseLearningService {
    private static final int PAGE_SIZE = 12;

    private final CourseLearningMapper learningMapper;
    private final EduCourseMapper courseMapper;
    private final EduCourseLessonMapper lessonMapper;
    private final CourseVideoStorage videoStorage;

    public CourseLearningService(CourseLearningMapper learningMapper, EduCourseMapper courseMapper,
                                 EduCourseLessonMapper lessonMapper, CourseVideoStorage videoStorage) {
        this.learningMapper = learningMapper;
        this.courseMapper = courseMapper;
        this.lessonMapper = lessonMapper;
        this.videoStorage = videoStorage;
    }

    @Transactional
    public void enroll(Long packageId, Long courseId) {
        Long userId = requireLearner();
        Long eligibleCourseId = learningMapper.lockEligibleCourse(packageId, courseId,
                PackageStatus.PUBLISHED.getCode(), CourseStatus.PUBLISHED.getCode());
        if (eligibleCourseId == null) {
            throw new BizException(ResultCode.FORBIDDEN, "只能领取已上架免费套餐中的课程");
        }
        learningMapper.enroll(userId, courseId);
    }

    public List<Long> listEnrolledCourseIds(Long packageId) {
        return learningMapper.listEnrolledCourseIds(requireLearner(), packageId);
    }

    public PageResult<LearningCourseVO> listCourses(int pageNum) {
        Page<LearningCourseVO> page = new Page<>(pageNum, PAGE_SIZE);
        List<LearningCourseVO> courses = learningMapper.listCourses(page, requireLearner(), CourseStatus.PUBLISHED.getCode());
        return PageResult.of(page.getCurrent(), page.getSize(), page.getTotal(), courses);
    }

    @Transactional(readOnly = true)
    public LearningCourseDetailVO getCourse(Long courseId) {
        Long enrollmentId = requireEnrollment(courseId);
        EduCourse course = requirePublishedCourse(courseId);
        return new LearningCourseDetailVO(course.getId(), course.getCourseName(), course.getDescription(),
                learningMapper.findLastLessonId(enrollmentId), learningMapper.listLessons(enrollmentId, courseId));
    }

    @Transactional(readOnly = true)
    public Resource getVideo(Long courseId, Long lessonId) {
        requireEnrollment(courseId);
        requirePublishedCourse(courseId);
        EduCourseLesson lesson = lessonMapper.selectOne(new LambdaQueryWrapper<EduCourseLesson>()
                .select(EduCourseLesson::getVideoKey)
                .eq(EduCourseLesson::getCourseId, courseId)
                .eq(EduCourseLesson::getId, lessonId));
        String key = lesson == null ? null : lesson.getVideoKey();
        return videoStorage.find(key).orElseThrow(() -> new BizException(ResultCode.NOT_FOUND, "课节视频不可用"));
    }

    @Transactional
    public void saveProgress(Long courseId, Long lessonId, LessonProgressDTO input) {
        Long enrollmentId = requireEnrollment(courseId);
        if (learningMapper.lockPlayableLesson(courseId, lessonId, CourseStatus.PUBLISHED.getCode()) == null) {
            throw new BizException(ResultCode.NOT_FOUND, "课程已下架或课节视频不可用");
        }
        learningMapper.saveProgress(enrollmentId, lessonId, input.positionSeconds(), input.completed());
    }

    public Long requireLearner() {
        UserContext.UserInfo actor = UserContext.requireLogin();
        // 创作者升级后仍可学习，运营管理员使用独立的后台账号。
        if (actor.getPlatformRole() != PlatformRole.LEARNER && actor.getPlatformRole() != PlatformRole.CREATOR) {
            throw new BizException(ResultCode.FORBIDDEN, "请使用用户账号学习");
        }
        return actor.getUserId();
    }

    private Long requireEnrollment(Long courseId) {
        Long enrollmentId = learningMapper.findEnrollment(requireLearner(), courseId);
        if (enrollmentId == null) {
            throw new BizException(ResultCode.FORBIDDEN, "请先领取这门课程");
        }
        return enrollmentId;
    }

    private EduCourse requirePublishedCourse(Long courseId) {
        EduCourse course = courseMapper.selectById(courseId);
        if (course == null || !Objects.equals(course.getStatus(), CourseStatus.PUBLISHED.getCode())) {
            throw new BizException(ResultCode.NOT_FOUND, "课程不存在或已下架");
        }
        return course;
    }
}
