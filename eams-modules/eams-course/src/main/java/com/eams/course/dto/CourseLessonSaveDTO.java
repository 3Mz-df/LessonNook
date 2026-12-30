package com.eams.course.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 新增或修改课节的参数。 */
@Data
public class CourseLessonSaveDTO {
    @NotBlank(message = "课节标题不能为空")
    @Size(max = 100, message = "课节标题不能超过100个字符")
    private String title;

    @NotNull(message = "课节顺序不能为空")
    @Positive(message = "课节顺序必须大于0")
    private Integer sortOrder;

    @NotNull(message = "是否允许试看不能为空")
    private Boolean previewEnabled = false;
}
