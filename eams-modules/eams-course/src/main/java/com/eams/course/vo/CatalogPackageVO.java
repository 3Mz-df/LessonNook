package com.eams.course.vo;

import com.eams.course.entity.EduPackage;

import java.math.BigDecimal;

/** 学员可看到的套餐信息。 */
public record CatalogPackageVO(Long id, String packageName, String description, BigDecimal price) {
    public static CatalogPackageVO from(EduPackage eduPackage) {
        return new CatalogPackageVO(
                eduPackage.getId(), eduPackage.getPackageName(), eduPackage.getDescription(), eduPackage.getPrice()
        );
    }
}
