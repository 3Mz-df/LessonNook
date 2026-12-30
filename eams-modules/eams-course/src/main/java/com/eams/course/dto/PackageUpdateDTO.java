package com.eams.course.dto;

import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 修改课程套餐的请求参数
 */
@Data
public class PackageUpdateDTO {
    //要修改的套餐ID
    @NotNull(message = "套餐ID不能为空")
    @Min(value = 1, message = "套餐ID不能小于1")
    private Long id;
    //套餐名称
    @NotBlank(message = "套餐名称不能为空")
    @Size(max = 100, message = "套餐名称不能超过100个字符")
    private String packageName;
    //套餐简介
    @Size(max = 1000, message = "套餐简介不能超过1000个字符")
    private String description;
    //套餐价格
    @NotNull(message = "套餐价格不能为空")
    @DecimalMin(value = "0.00", message = "套餐价格不能小于0")
    @Digits(integer = 8, fraction = 2, message = "套餐价格整数部分不能超过8位，小数部分不能超过2位")
    private BigDecimal price;
    // 不传或传 null 保留原关联，传空列表清空关联。
    private List<@NotNull(message = "课程ID不能为空") @Positive(message = "课程ID必须大于0") Long> courseIds;
}
