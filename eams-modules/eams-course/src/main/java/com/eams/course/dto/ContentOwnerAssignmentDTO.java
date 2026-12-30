package com.eams.course.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.util.List;

public record ContentOwnerAssignmentDTO(
        @NotNull @Positive Long creatorId,
        @NotNull List<@NotNull @Positive Long> courseIds,
        @NotNull List<@NotNull @Positive Long> packageIds
) {
}
