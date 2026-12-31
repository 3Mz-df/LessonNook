package com.eams.course.controller;

import com.eams.common.api.Result;
import com.eams.course.dto.CreatorProfileDTO;
import com.eams.course.service.CreatorCourseService;
import com.eams.course.vo.CreatorCourseInsightsVO;
import com.eams.course.vo.CreatorProfileVO;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "创作者公开资料与课程发布")
@Validated
@RestController
@RequestMapping("/creator")
public class CreatorCourseController {
    private final CreatorCourseService service;

    public CreatorCourseController(CreatorCourseService service) {
        this.service = service;
    }

    @GetMapping("/profile")
    public Result<CreatorProfileVO> profile() {
        return Result.success(service.profile());
    }

    @PutMapping("/profile")
    public Result<Void> saveProfile(@Valid @RequestBody CreatorProfileDTO input) {
        service.saveProfile(input);
        return Result.success();
    }

    @GetMapping("/courses/{courseId}/free-share")
    public Result<Long> freeShare(@PathVariable("courseId") @Positive Long courseId) {
        return Result.success(service.freePackage(courseId));
    }

    @PutMapping("/courses/{courseId}/free-share")
    public Result<Long> publishFree(@PathVariable("courseId") @Positive Long courseId) {
        return Result.success(service.publishFreeCourse(courseId));
    }

    @GetMapping("/courses/{courseId}/insights")
    public Result<CreatorCourseInsightsVO> insights(@PathVariable("courseId") @Positive Long courseId) {
        return Result.success(service.insights(courseId));
    }
}
