package com.eams.course.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/** 保存播放器最近的秒数和完课状态。 */
public record LessonProgressDTO(
        @NotNull(message = "请提供播放位置") @PositiveOrZero(message = "播放位置不能小于零") Integer positionSeconds,
        @NotNull(message = "请提供课节完成状态") Boolean completed) {
}
