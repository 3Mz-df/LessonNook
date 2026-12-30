package com.eams.course.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.eams.common.context.UserContext;
import com.eams.common.enums.PlatformRole;
import com.eams.common.enums.ResultCode;
import com.eams.common.exception.BizException;
import com.eams.course.dto.ContentOwnerAssignmentDTO;
import com.eams.course.entity.EduCourse;
import com.eams.course.entity.EduPackage;
import com.eams.course.entity.EduPackageCourse;
import com.eams.course.mapper.EduCourseMapper;
import com.eams.course.mapper.EduPackageCourseMapper;
import com.eams.course.mapper.EduPackageMapper;
import com.eams.course.mapper.PlatformAccountMapper;
import com.eams.course.security.CourseContentAccess;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ContentOwnerService {
    private final CourseContentAccess contentAccess;
    private final PlatformAccountMapper accountMapper;
    private final EduCourseMapper courseMapper;
    private final EduPackageMapper packageMapper;
    private final EduPackageCourseMapper relationMapper;

    public ContentOwnerService(CourseContentAccess contentAccess, PlatformAccountMapper accountMapper,
                               EduCourseMapper courseMapper, EduPackageMapper packageMapper,
                               EduPackageCourseMapper relationMapper) {
        this.contentAccess = contentAccess;
        this.accountMapper = accountMapper;
        this.courseMapper = courseMapper;
        this.packageMapper = packageMapper;
        this.relationMapper = relationMapper;
    }

    @Transactional
    public void assignPlatformContent(ContentOwnerAssignmentDTO input) {
        UserContext.requirePlatformAdmin();
        List<Long> packageIds = input.packageIds().stream().distinct().sorted().toList();
        List<Long> courseIds = input.courseIds().stream().distinct().sorted().toList();
        if (packageIds.isEmpty() && courseIds.isEmpty()) {
            throw new BizException(ResultCode.VALIDATE_FAILED, "请至少选择一门课程或一个套餐");
        }
        Long creatorId = input.creatorId();
        if (accountMapper.lockActiveRole(creatorId) != PlatformRole.CREATOR) {
            throw new BizException(ResultCode.VALIDATE_FAILED, "请选择已启用的创作者账号");
        }

        // 与修改套餐课程时使用相同的加锁顺序，检查通过前不修改任何归属。
        for (Long packageId : packageIds) {
            checkAssignable(contentAccess.lockPackage(packageId).getOwnerUserId(), creatorId);
        }
        for (Long courseId : courseIds) {
            checkAssignable(contentAccess.lockCourse(courseId).getOwnerUserId(), creatorId);
        }
        // 保留全部原有关联，关联两端必须同时分配。
        boolean missingCourses = !packageIds.isEmpty() && relationMapper.exists(new LambdaQueryWrapper<EduPackageCourse>()
                .in(EduPackageCourse::getPackageId, packageIds)
                .notIn(!courseIds.isEmpty(), EduPackageCourse::getCourseId, courseIds));
        boolean missingPackages = !courseIds.isEmpty() && relationMapper.exists(new LambdaQueryWrapper<EduPackageCourse>()
                .in(EduPackageCourse::getCourseId, courseIds)
                .notIn(!packageIds.isEmpty(), EduPackageCourse::getPackageId, packageIds));
        if (missingCourses || missingPackages) {
            throw new BizException(ResultCode.VALIDATE_FAILED, "请一起选择所有互相关联的课程和套餐");
        }

        if (!packageIds.isEmpty()) {
            packageMapper.update(null, new LambdaUpdateWrapper<EduPackage>()
                    .in(EduPackage::getId, packageIds)
                    .set(EduPackage::getOwnerUserId, creatorId));
        }
        if (!courseIds.isEmpty()) {
            courseMapper.update(null, new LambdaUpdateWrapper<EduCourse>()
                    .in(EduCourse::getId, courseIds)
                    .set(EduCourse::getOwnerUserId, creatorId));
        }
    }

    private void checkAssignable(Long ownerUserId, Long creatorId) {
        if (ownerUserId != null && !ownerUserId.equals(creatorId)) {
            throw new BizException(ResultCode.FORBIDDEN, "只能分配平台管理的内容");
        }
    }
}
