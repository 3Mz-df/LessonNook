package com.eams.course.controller;

import com.eams.common.api.PageResult;
import com.eams.common.api.Result;
import com.eams.common.enums.ResultCode;
import com.eams.course.service.CatalogCourseService;
import com.eams.course.vo.CatalogCourseVO;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Positive;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@Tag(name = "公开课程与作者主页")
@SecurityRequirements
@Validated
@RestController
@RequestMapping("/catalog")
public class CatalogCourseController {
    private final CatalogCourseService service;

    public CatalogCourseController(CatalogCourseService service) {
        this.service = service;
    }

    @GetMapping("/courses")
    public Result<PageResult<CatalogCourseVO>> courses(@RequestParam(value = "pageNum", defaultValue = "1") @Positive int pageNum) {
        return Result.success(service.listCourses(pageNum));
    }

    @GetMapping("/courses/{courseId}")
    public Result<CatalogCourseService.CourseDetail> course(@PathVariable("courseId") @Positive Long courseId) {
        return Result.success(service.courseDetail(courseId));
    }

    @GetMapping("/creators/{creatorId}")
    public Result<CatalogCourseService.CreatorPage> creator(@PathVariable("creatorId") @Positive Long creatorId,
                                                            @RequestParam(value = "pageNum", defaultValue = "1") @Positive int pageNum) {
        return Result.success(service.creatorPage(creatorId, pageNum));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public Result<Void> invalidNumber() {
        return Result.failed(ResultCode.VALIDATE_FAILED.getCode(), "编号和页码必须是正整数");
    }
}
