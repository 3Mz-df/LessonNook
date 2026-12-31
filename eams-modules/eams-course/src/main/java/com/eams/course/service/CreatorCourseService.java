package com.eams.course.service;

import com.eams.common.enums.ResultCode;
import com.eams.common.exception.BizException;
import com.eams.course.dto.CreatorProfileDTO;
import com.eams.course.entity.EduCourse;
import com.eams.course.entity.EduPackage;
import com.eams.course.entity.EduPackageCourse;
import com.eams.course.enums.CourseStatus;
import com.eams.course.enums.PackageStatus;
import com.eams.course.mapper.CatalogCourseMapper;
import com.eams.course.mapper.CourseLearningMapper;
import com.eams.course.mapper.CreatorProfileMapper;
import com.eams.course.mapper.EduPackageCourseMapper;
import com.eams.course.mapper.EduPackageMapper;
import com.eams.course.security.CourseContentAccess;
import com.eams.course.vo.CreatorCourseInsightsVO;
import com.eams.course.vo.CreatorProfileVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Objects;

@Service
public class CreatorCourseService {
    private final CourseContentAccess access;
    private final EduCourseService courseService;
    private final CatalogCourseMapper catalog;
    private final EduPackageMapper packages;
    private final EduPackageCourseMapper links;
    private final CreatorProfileMapper profiles;
    private final CourseLearningMapper learning;

    public CreatorCourseService(CourseContentAccess access, EduCourseService courseService, CatalogCourseMapper catalog,
                                EduPackageMapper packages, EduPackageCourseMapper links, CreatorProfileMapper profiles,
                                CourseLearningMapper learning) {
        this.access = access;
        this.courseService = courseService;
        this.catalog = catalog;
        this.packages = packages;
        this.links = links;
        this.profiles = profiles;
        this.learning = learning;
    }

    public CreatorProfileVO profile() {
        CreatorProfileVO profile = profiles.findActiveCreator(access.ownerForNewContent());
        if (profile == null) throw new BizException(ResultCode.FORBIDDEN);
        return profile;
    }

    public void saveProfile(CreatorProfileDTO input) {
        profiles.save(access.ownerForNewContent(), input.displayName().strip(), Objects.requireNonNullElse(input.bio(), "").strip());
    }

    @Transactional(readOnly = true)
    public Long freePackage(Long courseId) {
        access.requireOwnedCourse(courseId);
        return catalog.findFreePackage(courseId);
    }

    @Transactional
    public Long publishFreeCourse(Long courseId) {
        // 先锁课程。在这个事务提交后，重复请求会读到已建好的免费入口。
        EduCourse course = access.lockOwnedCourse(courseId);
        if (course.getModerationReason() != null) {
            throw new BizException(ResultCode.FORBIDDEN, "课程正被平台限制发布，请先完成整改");
        }
        boolean needsPublishing = !Objects.equals(course.getStatus(), CourseStatus.PUBLISHED.getCode());
        if (needsPublishing) {
            requireVideo(courseId);
            courseService.publishedCourse(courseId);
        }
        // 在课程上架后再判断：恢复公开时可以重新使用原来正在上架的免费套餐。
        Long existing = catalog.findFreePackage(courseId);
        if (existing != null) return existing;
        if (!needsPublishing) requireVideo(courseId);
        return createFreePackage(course);
    }

    @Transactional(readOnly = true)
    public CreatorCourseInsightsVO insights(Long courseId) {
        access.requireOwnedCourse(courseId);
        return learning.courseInsights(courseId, learning.countPlayableLessons(courseId));
    }

    private void requireVideo(Long courseId) {
        if (learning.countPlayableLessons(courseId) == 0) {
            throw new BizException(ResultCode.VALIDATE_FAILED, "请先上传至少一个课节视频再发布");
        }
    }

    private Long createFreePackage(EduCourse course) {
        EduPackage coursePackage = new EduPackage();
        coursePackage.setPackageName(course.getCourseName());
        coursePackage.setDescription(Objects.requireNonNullElse(course.getDescription(), ""));
        coursePackage.setPrice(BigDecimal.ZERO);
        coursePackage.setStatus(PackageStatus.PUBLISHED.getCode());
        coursePackage.setOwnerUserId(course.getOwnerUserId());
        if (packages.insert(coursePackage) != 1) throw new BizException("免费入口创建失败，请重试");

        EduPackageCourse link = new EduPackageCourse();
        link.setPackageId(coursePackage.getId());
        link.setCourseId(course.getId());
        if (links.insert(link) != 1) throw new BizException("免费入口关联失败，请重试");
        return coursePackage.getId();
    }
}
