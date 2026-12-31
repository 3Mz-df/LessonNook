package com.eams.course.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreatorProfileDTO(
        @NotBlank(message = "请填写公开名称") @Size(max = 48, message = "公开名称最多 48 字") String displayName,
        @Size(max = 400, message = "公开简介最多 400 字") String bio) {
}
