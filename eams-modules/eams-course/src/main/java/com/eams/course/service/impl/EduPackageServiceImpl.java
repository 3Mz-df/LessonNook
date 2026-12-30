package com.eams.course.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.eams.common.api.PageResult;
import com.eams.common.enums.ResultCode;
import com.eams.common.exception.BizException;
import com.eams.course.dto.PackageAddDTO;
import com.eams.course.dto.PackageCourseUpdateDTO;
import com.eams.course.dto.PackageQueryDTO;
import com.eams.course.dto.PackageUpdateDTO;
import com.eams.course.entity.EduPackage;
import com.eams.course.entity.EduPackageCourse;
import com.eams.course.enums.PackageStatus;
import com.eams.course.mapper.EduPackageCourseMapper;
import com.eams.course.mapper.EduPackageMapper;
import com.eams.course.security.CourseContentAccess;
import com.eams.course.service.EduPackageCourseService;
import com.eams.course.service.EduPackageService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 课程套餐业务实现
 */
@Service
public class EduPackageServiceImpl extends ServiceImpl<EduPackageMapper, EduPackage> implements EduPackageService {

    private final EduPackageCourseMapper eduPackageCourseMapper;
    private final EduPackageCourseService eduPackageCourseService;

    private final CourseContentAccess contentAccess;

    public EduPackageServiceImpl(EduPackageCourseMapper eduPackageCourseMapper,
                                 EduPackageCourseService eduPackageCourseService,
                                 CourseContentAccess contentAccess) {
        this.eduPackageCourseMapper = eduPackageCourseMapper;
        this.eduPackageCourseService = eduPackageCourseService;
        this.contentAccess = contentAccess;
    }

    /**
     * 新增套餐
     */
    @Override
    public Long addPackage(PackageAddDTO packageAddDTO) {
        EduPackage eduPackage = new EduPackage();
        eduPackage.setOwnerUserId(contentAccess.ownerForNewContent());
        eduPackage.setPackageName(packageAddDTO.getPackageName().trim());
        String description = packageAddDTO.getDescription();
        eduPackage.setDescription(description == null ? "" : description);
        eduPackage.setPrice(packageAddDTO.getPrice());
        // 新增套餐默认为草稿。
        eduPackage.setStatus(PackageStatus.DRAFT.getCode());
        if (!this.save(eduPackage)) {
            throw new BizException("套餐添加失败,请稍后再试");
        }
        return eduPackage.getId();
    }

    /**
     * 根据ID查询套餐详情
     * @param id
     * @return
     */
    @Override
    public EduPackage getPackageDetail(Long id) {
        return contentAccess.requirePackage(id);
    }

    /**
     * 套餐分页查询
     * @param packageQueryDTO
     * @return
     */
    @Override
    public PageResult<EduPackage> pageQuery(PackageQueryDTO packageQueryDTO) {
        //分页对象
        Page<EduPackage> page = new Page<>(
                packageQueryDTO.getPageNum(),
                packageQueryDTO.getPageSize()
        );
        //查询条件
        LambdaQueryWrapper<EduPackage> wrapper = contentAccess.visiblePackages();
        //传入有效关键词根据套餐名称模糊查询
        String keyword = packageQueryDTO.getKeyword();
        if (keyword != null && !keyword.isBlank()){
            wrapper.like(EduPackage::getPackageName,keyword.trim());
        }
        //传入状态按状态精确筛选
        if (packageQueryDTO.getStatus() != null) {
            wrapper.eq(EduPackage::getStatus,packageQueryDTO.getStatus());
        }
        //按ID排倒序
        wrapper.orderByDesc(EduPackage::getId);

        this.page(page,wrapper);
        return PageResult.of(
                page.getCurrent(),
                page.getSize(),
                page.getTotal(),
                page.getRecords()
        );
    }

    /**
     * 修改套餐
     */
    @Override
    @Transactional
    public void updatePackage(PackageUpdateDTO packageUpdateDTO) {
        Long packageId = packageUpdateDTO.getId();
        contentAccess.lockOwnedPackage(packageId);
        //简介未传或传null清空
        String description = packageUpdateDTO.getDescription();
        if (description == null){
            description = "";
        }

        //指定要修改的套餐，要更新的字段
        LambdaUpdateWrapper<EduPackage> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(EduPackage::getId, packageId)
                .set(EduPackage::getPackageName, packageUpdateDTO.getPackageName().trim())
                .set(EduPackage::getDescription, description)
                .set(EduPackage::getPrice,packageUpdateDTO.getPrice())
                .set(EduPackage::getUpdateTime, LocalDateTime.now());
        boolean updated = this.update(wrapper);
        if (!updated){
            throw new BizException("套餐修改失败,请稍后再试");
        }

        // 提供课程清单时，在当前事务中整批替换关联。
        if (packageUpdateDTO.getCourseIds() != null) {
            PackageCourseUpdateDTO packageCourseUpdateDTO = new PackageCourseUpdateDTO();
            packageCourseUpdateDTO.setCourseIds(packageUpdateDTO.getCourseIds());
            eduPackageCourseService.updatePackageCourse(packageId, packageCourseUpdateDTO);
        }
    }

    /**
     * 上架套餐
     * @param id
     */
    @Override
    @Transactional
    public void publishPackage(Long id) {
        EduPackage eduPackage = contentAccess.lockOwnedPackage(id);
        Integer currentStatus = eduPackage.getStatus();
        if (currentStatus == null) {
            throw new BizException("套餐状态异常，无法上架");
        }
        //不允许重复上架
        if (currentStatus == PackageStatus.PUBLISHED.getCode()){
            throw new BizException("套餐已上架，请勿重复操作");
        }
        //只允许草稿或下架状态套餐上架
        if (currentStatus != PackageStatus.DRAFT.getCode() && currentStatus != PackageStatus.OFF_SHELF.getCode()){
            throw new BizException("当前套餐状态不允许上架");
        }
        //指定要修改的套餐，要更新的字段
        LambdaUpdateWrapper<EduPackage> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(EduPackage::getId, id)
                .eq(EduPackage::getStatus, currentStatus)
                .set(EduPackage::getStatus, PackageStatus.PUBLISHED.getCode())
                .set(EduPackage::getUpdateTime, LocalDateTime.now());
        boolean updated = this.update(wrapper);
        if (!updated){
            throw new BizException("套餐上架失败,请稍后再试");
        }
    }

    /**
     * 下架套餐
     * @param id
     */
    @Override
    @Transactional
    public void offShelfPackage(Long id) {
        EduPackage eduPackage = contentAccess.lockPackage(id);
        Integer currentStatus = eduPackage.getStatus();
        if (currentStatus == null) {
            throw new BizException("套餐状态异常，无法下架");
        }
        //不允许重复下架
        if (currentStatus == PackageStatus.OFF_SHELF.getCode()){
            throw new BizException("套餐已下架，请勿重复操作");
        }
        //只允许已上架状态的套餐下架
        if (currentStatus != PackageStatus.PUBLISHED.getCode()){
            throw new BizException("当前套餐状态不允许下架");
        }
        //指定要修改的套餐，要更新的字段
        LambdaUpdateWrapper<EduPackage> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(EduPackage::getId, id)
                .eq(EduPackage::getStatus, currentStatus)
                .set(EduPackage::getStatus, PackageStatus.OFF_SHELF.getCode())
                .set(EduPackage::getUpdateTime, LocalDateTime.now());
        boolean updated = this.update(wrapper);
        if (!updated){
            throw new BizException("套餐下架失败,请稍后再试");
        }
    }

    /**
     * 删除套餐
     * @param id
     */
    @Override
    @Transactional
    public void deletePackage(Long id) {
        // 和修改课程关联时一样，先锁住套餐记录。
        EduPackage eduPackage = contentAccess.lockOwnedPackage(id);
        Integer currentStatus = eduPackage.getStatus();
        if (currentStatus == null){
            throw new BizException("套餐状态异常，无法删除");
        }
        //已上架的套餐要求先下架
        if (currentStatus == PackageStatus.PUBLISHED.getCode()) {
            throw new BizException("已上架的套餐要求先下架");
        }
        //只允许删除已下架或草稿套餐
        if (currentStatus != PackageStatus.DRAFT.getCode() && currentStatus != PackageStatus.OFF_SHELF.getCode()) {
            throw new BizException("当前套餐状态不允许删除");
        }
        // 先从中间表清理当前套餐的关联，再删除套餐本身。
        eduPackageCourseMapper.delete(new LambdaQueryWrapper<EduPackageCourse>()
                .eq(EduPackageCourse::getPackageId, id));

        // 按套餐 ID 和已检查的状态删除。
        LambdaQueryWrapper<EduPackage> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(EduPackage::getId, id)
                .eq(EduPackage::getStatus, currentStatus);
        boolean deleted = this.remove(wrapper);
        if (!deleted){
            throw new BizException("套餐删除失败,请稍后再试");
        }
    }
}
