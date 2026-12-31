package com.eams.course.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

/** 更新使用相同的资料校验；新选填字段未传时保留原值。 */
@Getter
@Setter
public class CourseUpdateDTO extends CourseAddDTO {
    @NotNull(message = "课程ID不能为空")
    @Min(value = 1, message = "课程ID不能小于1")
    private Long id;
}
