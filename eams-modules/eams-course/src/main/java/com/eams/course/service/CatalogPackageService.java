package com.eams.course.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.eams.common.api.PageResult;
import com.eams.common.enums.ResultCode;
import com.eams.common.exception.BizException;
import com.eams.course.dto.CatalogPackageQueryDTO;
import com.eams.course.entity.EduPackage;
import com.eams.course.enums.CourseStatus;
import com.eams.course.enums.PackageStatus;
import com.eams.course.mapper.EduPackageCourseMapper;
import com.eams.course.mapper.EduPackageMapper;
import com.eams.course.vo.CatalogPackageDetailVO;
import com.eams.course.vo.CatalogPackageDetailVO.CourseItem;
import com.eams.course.vo.CatalogPackageVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class CatalogPackageService {
    private final EduPackageMapper eduPackageMapper;
    private final EduPackageCourseMapper eduPackageCourseMapper;

    public CatalogPackageService(EduPackageMapper eduPackageMapper, EduPackageCourseMapper eduPackageCourseMapper) {
        this.eduPackageMapper = eduPackageMapper;
        this.eduPackageCourseMapper = eduPackageCourseMapper;
    }

    public PageResult<CatalogPackageVO> pagePackages(CatalogPackageQueryDTO query) {
        Page<EduPackage> page = eduPackageMapper.selectPage(
                new Page<>(query.getPageNum(), query.getPageSize()),
                publishedPackages().orderByDesc(EduPackage::getId)
        );
        List<CatalogPackageVO> packages = page.getRecords().stream().map(CatalogPackageVO::from).toList();
        return PageResult.of(page.getCurrent(), page.getSize(), page.getTotal(), packages);
    }

    @Transactional(readOnly = true)
    public CatalogPackageDetailVO getPackageDetail(long id) {
        EduPackage eduPackage = eduPackageMapper.selectOne(publishedPackages().eq(EduPackage::getId, id));
        if (eduPackage == null) {
            throw new BizException(ResultCode.NOT_FOUND, "套餐不存在或已下架");
        }

        List<CourseItem> courses = eduPackageCourseMapper
                .listPublishedCourses(id, PackageStatus.PUBLISHED.getCode(), CourseStatus.PUBLISHED.getCode()).stream()
                .map(CourseItem::from)
                .toList();
        return new CatalogPackageDetailVO(CatalogPackageVO.from(eduPackage), courses);
    }

    private LambdaQueryWrapper<EduPackage> publishedPackages() {
        return new LambdaQueryWrapper<EduPackage>()
                .select(EduPackage::getId, EduPackage::getPackageName, EduPackage::getDescription, EduPackage::getPrice)
                .eq(EduPackage::getStatus, PackageStatus.PUBLISHED.getCode());
    }
}
