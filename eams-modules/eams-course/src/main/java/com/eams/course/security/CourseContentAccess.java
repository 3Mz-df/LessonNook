package com.eams.course.security;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.eams.common.context.UserContext;
import com.eams.common.context.UserContext.UserInfo;
import com.eams.common.enums.PlatformRole;
import com.eams.common.enums.ResultCode;
import com.eams.common.exception.BizException;
import com.eams.course.entity.EduCourse;
import com.eams.course.entity.EduPackage;
import com.eams.course.mapper.EduCourseMapper;
import com.eams.course.mapper.EduPackageMapper;
import org.springframework.stereotype.Component;

/** 管理接口统一按当前账号的角色和内容归属筛选。 */
@Component
public class CourseContentAccess {
    private final EduCourseMapper courseMapper;
    private final EduPackageMapper packageMapper;

    public CourseContentAccess(EduCourseMapper courseMapper, EduPackageMapper packageMapper) {
        this.courseMapper = courseMapper;
        this.packageMapper = packageMapper;
    }

    public Long ownerForNewContent() {
        return requireCreator().getUserId();
    }

    public EduCourse requireOwnedCourse(Long id) {
        requireCreator();
        return requireCourse(id);
    }

    public LambdaQueryWrapper<EduCourse> visibleCourses() {
        UserInfo actor = requireContentManager();
        return new LambdaQueryWrapper<EduCourse>()
                .eq(actor.getPlatformRole() == PlatformRole.CREATOR, EduCourse::getOwnerUserId, actor.getUserId());
    }

    public LambdaQueryWrapper<EduPackage> visiblePackages() {
        UserInfo actor = requireContentManager();
        return new LambdaQueryWrapper<EduPackage>()
                .eq(actor.getPlatformRole() == PlatformRole.CREATOR, EduPackage::getOwnerUserId, actor.getUserId());
    }

    public EduCourse requireCourse(Long id) {
        return findCourse(id, false);
    }

    public EduCourse lockCourse(Long id) {
        return findCourse(id, true);
    }

    /** 创作者的写操作同时校验当前角色和所操作内容的归属。 */
    public EduCourse lockOwnedCourse(Long id) {
        requireCreator();
        return lockCourse(id);
    }

    public EduPackage requirePackage(Long id) {
        return findPackage(id, false);
    }

    public EduPackage lockPackage(Long id) {
        return findPackage(id, true);
    }

    public EduPackage lockOwnedPackage(Long id) {
        requireCreator();
        return lockPackage(id);
    }

    private EduCourse findCourse(Long id, boolean lock) {
        EduCourse course = courseMapper.selectOne(visibleCourses()
                .eq(EduCourse::getId, id)
                .last(lock, "FOR UPDATE"));
        if (course == null) {
            throw new BizException(ResultCode.NOT_FOUND, "课程不存在");
        }
        return course;
    }

    private EduPackage findPackage(Long id, boolean lock) {
        EduPackage coursePackage = packageMapper.selectOne(visiblePackages()
                .eq(EduPackage::getId, id)
                .last(lock, "FOR UPDATE"));
        if (coursePackage == null) {
            throw new BizException(ResultCode.NOT_FOUND, "套餐不存在");
        }
        return coursePackage;
    }

    private UserInfo requireCreator() {
        UserInfo actor = UserContext.requireLogin();
        if (actor.getPlatformRole() != PlatformRole.CREATOR) {
            throw new BizException(ResultCode.FORBIDDEN, "只有创作者可以创建和编辑内容或上架");
        }
        return actor;
    }

    private UserInfo requireContentManager() {
        UserInfo actor = UserContext.requireLogin();
        if (actor.getPlatformRole() != PlatformRole.ADMIN && actor.getPlatformRole() != PlatformRole.CREATOR) {
            throw new BizException(ResultCode.FORBIDDEN);
        }
        return actor;
    }
}
