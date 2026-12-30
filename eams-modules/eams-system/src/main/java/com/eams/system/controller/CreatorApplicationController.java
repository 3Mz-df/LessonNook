package com.eams.system.controller;

import com.eams.common.api.PageResult;
import com.eams.common.api.Result;
import com.eams.system.dto.CreatorApplicationReviewDTO;
import com.eams.system.dto.CreatorApplicationSubmitDTO;
import com.eams.system.entity.CreatorApplication;
import com.eams.system.service.CreatorApplicationService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/system/creator-applications")
public class CreatorApplicationController {
    private final CreatorApplicationService applicationService;

    public CreatorApplicationController(CreatorApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @GetMapping("/me")
    public Result<CreatorApplication> currentApplication() {
        return Result.success(applicationService.currentApplication());
    }

    @PostMapping
    public Result<Long> submit(@Valid @RequestBody CreatorApplicationSubmitDTO input) {
        return Result.success(applicationService.submit(input));
    }

    @GetMapping
    public Result<PageResult<CreatorApplication>> list(@RequestParam(defaultValue = "1") long pageNum,
                                                        @RequestParam(defaultValue = "10") long pageSize,
                                                        @RequestParam(required = false) String status) {
        return Result.success(applicationService.reviewPage(pageNum, pageSize, status));
    }

    @PutMapping("/{id}/review")
    public Result<Void> review(@PathVariable Long id, @Valid @RequestBody CreatorApplicationReviewDTO input) {
        applicationService.review(id, input);
        return Result.success();
    }
}
