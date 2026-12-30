package com.eams.course.controller;

import com.eams.common.api.Result;
import com.eams.common.enums.ResultCode;
import com.eams.course.service.CourseLessonService;
import com.eams.course.vo.CatalogLessonVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Positive;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.List;

@Tag(name = "学员端课节与试看")
@SecurityRequirements
@Validated
@RestController
@RequestMapping("/catalog/courses/{courseId}/lessons")
public class CatalogLessonController {
    private final CourseLessonService courseLessonService;

    public CatalogLessonController(CourseLessonService courseLessonService) {
        this.courseLessonService = courseLessonService;
    }

    @Operation(summary = "查看已上架课程的课节目录")
    @GetMapping
    public Result<List<CatalogLessonVO>> list(@PathVariable("courseId") @Positive Long courseId) {
        return Result.success(courseLessonService.listCatalogLessons(courseId));
    }

    @Operation(summary = "播放开放试看的课节视频")
    @GetMapping("/{lessonId}/preview")
    public ResponseEntity<Resource> preview(@PathVariable("courseId") @Positive Long courseId,
                                            @PathVariable("lessonId") @Positive Long lessonId) {
        return courseLessonService.findPreviewVideo(courseId, lessonId)
                .map(video -> ResponseEntity.ok()
                        .cacheControl(CacheControl.noStore())
                        .header("X-Content-Type-Options", "nosniff")
                        .contentType(MediaType.valueOf("video/mp4"))
                        .body(video))
                .orElseGet(() -> ResponseEntity.notFound().cacheControl(CacheControl.noStore()).build());
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public Result<Void> handleInvalidId() {
        return Result.failed(ResultCode.VALIDATE_FAILED.getCode(), "课程和课节 ID 必须是正整数");
    }
}
