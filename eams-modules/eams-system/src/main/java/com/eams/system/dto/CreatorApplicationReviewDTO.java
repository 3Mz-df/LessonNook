package com.eams.system.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreatorApplicationReviewDTO(
        @NotNull(message = "请选择审核结果") Boolean approved,
        @Size(max = 300, message = "审核意见不能超过 300 个字符") String note) {
}
