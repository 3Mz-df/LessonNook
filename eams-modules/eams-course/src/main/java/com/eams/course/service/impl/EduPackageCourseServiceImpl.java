package com.eams.course.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.eams.common.enums.ResultCode;
import com.eams.common.exception.BizException;
import com.eams.course.dto.PackageCourseUpdateDTO;
import com.eams.course.entity.EduCourse;
import com.eams.course.entity.EduPackage;
import com.eams.course.entity.EduPackageCourse;
import com.eams.course.enums.PackageStatus;
import com.eams.course.mapper.EduCourseMapper;
import com.eams.course.mapper.EduPackageCourseMapper;
import com.eams.course.security.CourseContentAccess;
import com.eams.course.service.EduPackageCourseService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * 套餐关联课程业务接口实现类
 */
@Service
public class EduPackageCourseServiceImpl extends ServiceImpl<EduPackageCourseMapper, EduPackageCourse> implements EduPackageCourseService {
    private final CourseContentAccess contentAccess;
    //用于查询课程
    private final EduCourseMapper eduCourseMapper;
    //注入mapper对象
    public EduPackageCourseServiceImpl(CourseContentAccess contentAccess, EduCourseMapper eduCourseMapper) {
        this.contentAccess = contentAccess;
        this.eduCourseMapper = eduCourseMapper;
    }

    /**
     * 根据套餐id查询课程列表
     * @param packageId
     * @return
     */
    @Override
    @Transactional(readOnly = true)
    public List<EduCourse> listPackageCourses(Long packageId) {
        if (packageId == null || packageId <= 0) {
            throw new BizException(ResultCode.VALIDATE_FAILED, "套餐id必须是正数");
        }
        EduPackage coursePackage = contentAccess.requirePackage(packageId);

        // 中间表只记录关联，先查出这个套餐的课程 ID。
        List<EduPackageCourse> relations = this.list(new LambdaQueryWrapper<EduPackageCourse>()
                .select(EduPackageCourse::getCourseId)
                .eq(EduPackageCourse::getPackageId, packageId));
        if (relations.isEmpty()) {
            return List.of();
        }
        List<Long> courseIds = new ArrayList<>(relations.size());
        for (EduPackageCourse relation : relations) {
            courseIds.add(relation.getCourseId());
        }

        // 按课程 ID 批量查询详情，让返回顺序保持一致。
        LambdaQueryWrapper<EduCourse> courses = new LambdaQueryWrapper<EduCourse>()
                .in(EduCourse::getId, courseIds)
                .orderByAsc(EduCourse::getId);
        // 即便遇到旧数据中的不一致关联，也不返回其他作者的课程。
        Long owner = coursePackage.getOwnerUserId();
        courses.isNull(owner == null, EduCourse::getOwnerUserId)
                .eq(owner != null, EduCourse::getOwnerUserId, owner);
        return eduCourseMapper.selectList(courses);
    }

    /**
     * 设置套餐包含的课程，整体替换原有的关联 实现
     * @param packageId
     * @param packageCourseUpdateDTO
     */
    @Override
    @Transactional
    public void updatePackageCourse(Long packageId, PackageCourseUpdateDTO packageCourseUpdateDTO) {
        //套餐id必须是正数
        if (packageId == null || packageId <= 0) {
            throw new BizException(ResultCode.VALIDATE_FAILED, "套餐id必须是正数");
        }
        //必须提供课程id列表，允许穿孔列表清空关联
        if (packageCourseUpdateDTO == null || packageCourseUpdateDTO.getCourseIds() == null){
            throw new BizException(ResultCode.VALIDATE_FAILED, "课程id列表必须传入");
        }
        EduPackage eduPackage = contentAccess.lockOwnedPackage(packageId);
        //读取套餐当前状态
        Integer currentStatus = eduPackage.getStatus();
        if (currentStatus == null) {
            throw new BizException(ResultCode.VALIDATE_FAILED, "套餐状态异常");
        }
        //已上架的套餐要先下架
        if (currentStatus == PackageStatus.PUBLISHED.getCode()){
            throw new BizException(ResultCode.VALIDATE_FAILED, "已上架的套餐要求先下架");
        }
        //只允许草稿或者已下架的套餐调整课程
        if (currentStatus != PackageStatus.DRAFT.getCode() && currentStatus != PackageStatus.OFF_SHELF.getCode()) {
            throw new BizException(ResultCode.VALIDATE_FAILED, "只允许草稿或者已下架的套餐调整课程");
        }
        //收集校验通过的课程id，同一个id只保留一次
        Set<Long> uniqueCourseIds = new LinkedHashSet<>();
        for(Long courseId : packageCourseUpdateDTO.getCourseIds()) {
            if (courseId == null || courseId <= 0) {
                throw new BizException(ResultCode.VALIDATE_FAILED,"课程id必须大于0");
            }
            uniqueCourseIds.add(courseId);
        }
        //有课程id时，批量查询课程表
        if (!uniqueCourseIds.isEmpty()) {
            // 先锁套餐，再锁课程。与分配课程归属时的加锁顺序一致。
            List<EduCourse> courses = eduCourseMapper.selectList(new LambdaQueryWrapper<EduCourse>()
                    .select(EduCourse::getId, EduCourse::getOwnerUserId)
                    .in(EduCourse::getId, uniqueCourseIds)
                    .orderByAsc(EduCourse::getId)
                    .last("FOR UPDATE"));
            if (courses.size() != uniqueCourseIds.size()) {
                throw new BizException(ResultCode.NOT_FOUND, "部分课程不存在");
            }
            for (EduCourse course : courses) {
                if (!Objects.equals(eduPackage.getOwnerUserId(), course.getOwnerUserId())) {
                    throw new BizException(ResultCode.FORBIDDEN, "套餐只能关联同一所有者的课程");
                }
            }
        }
            //只删除当前套餐的旧关联
            this.remove(new LambdaQueryWrapper<EduPackageCourse>()
                    .eq(EduPackageCourse::getPackageId, packageId));
            //空列表表示清空，删完结束
            if (uniqueCourseIds.isEmpty()){
                return;
            }
            //每个课程Id对应一条新的关联记录
            List<EduPackageCourse> relations = new ArrayList<>();
            for(Long courseId : uniqueCourseIds) {
                EduPackageCourse relation = new EduPackageCourse();
                relation.setPackageId(packageId);
                relation.setCourseId(courseId);
                relations.add(relation);
            }
            //批量保存，失败抛异常让事务回滚
            if (!this.saveBatch(relations)) {
                throw new BizException("保存套餐课程失败，请稍后重试");
            }
    }
}
