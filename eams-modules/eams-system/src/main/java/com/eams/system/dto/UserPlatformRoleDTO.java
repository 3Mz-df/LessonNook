package com.eams.system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record UserPlatformRoleDTO(
        @NotBlank(message = "请选择平台角色")
        @Pattern(regexp = "CREATOR|LEARNER", message = "平台角色只能是 CREATOR 或 LEARNER")
        String platformRole
) {
}
