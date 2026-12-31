package com.eams.course.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 平台下架时需要填写供创作者查看的原因。 */
public record CourseOffShelfDTO(
        @NotBlank(message = "请填写下架原因")
        @Size(max = 200, message = "下架原因不能超过 200 个字符") String reason) {
}
