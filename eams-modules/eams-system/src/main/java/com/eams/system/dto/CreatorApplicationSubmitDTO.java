package com.eams.system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreatorApplicationSubmitDTO(
        @NotBlank(message = "请填写申请理由")
        @Size(max = 500, message = "申请理由不能超过 500 个字符")
        String reason) {
}
