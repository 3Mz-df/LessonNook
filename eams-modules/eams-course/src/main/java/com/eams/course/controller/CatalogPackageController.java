package com.eams.course.controller;

import com.eams.common.api.PageResult;
import com.eams.common.api.Result;
import com.eams.common.enums.ResultCode;
import com.eams.common.exception.BizException;
import com.eams.course.dto.CatalogPackageQueryDTO;
import com.eams.course.service.CatalogPackageService;
import com.eams.course.vo.CatalogPackageDetailVO;
import com.eams.course.vo.CatalogPackageVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "学员端套餐目录")
@RestController
@RequestMapping("/catalog/packages")
public class CatalogPackageController {
    private final CatalogPackageService catalogPackageService;

    public CatalogPackageController(CatalogPackageService catalogPackageService) {
        this.catalogPackageService = catalogPackageService;
    }

    @Operation(summary = "查看已上架套餐")
    @GetMapping
    public Result<PageResult<CatalogPackageVO>> page(@Valid @ModelAttribute CatalogPackageQueryDTO query) {
        return Result.success(catalogPackageService.pagePackages(query));
    }

    @Operation(summary = "查看套餐详情和课程目录")
    @GetMapping("/{id:[0-9]+}")
    public Result<CatalogPackageDetailVO> detail(@PathVariable("id") String id) {
        long packageId;
        try {
            packageId = Long.parseLong(id);
        } catch (NumberFormatException exception) {
            throw new BizException(ResultCode.VALIDATE_FAILED, "套餐编号超出范围");
        }
        if (packageId <= 0) {
            throw new BizException(ResultCode.VALIDATE_FAILED, "套餐编号必须是正整数");
        }
        return Result.success(catalogPackageService.getPackageDetail(packageId));
    }
}
