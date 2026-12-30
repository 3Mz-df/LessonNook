package com.eams.course.controller;

import com.eams.common.api.Result;
import com.eams.common.enums.ResultCode;
import com.eams.course.dto.CourseLessonSaveDTO;
import com.eams.course.entity.EduCourseLesson;
import com.eams.course.service.CourseLessonService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

import java.util.List;

@Tag(name = "课节管理")
@Validated
@RestController
@RequestMapping("/course/{courseId}/lessons")
public class CourseLessonController {
    private final CourseLessonService courseLessonService;

    public CourseLessonController(CourseLessonService courseLessonService) {
        this.courseLessonService = courseLessonService;
    }

    @Operation(summary = "查看课程的课节")
    @GetMapping
    public Result<List<EduCourseLesson>> list(@PathVariable("courseId") @Positive Long courseId) {
        return Result.success(courseLessonService.listLessons(courseId));
    }

    @Operation(summary = "新增课节")
    @PostMapping
    public Result<Long> add(@PathVariable("courseId") @Positive Long courseId,
                            @Valid @RequestBody CourseLessonSaveDTO input) {
        return Result.success(courseLessonService.addLesson(courseId, input));
    }

    @Operation(summary = "修改课节")
    @PutMapping("/{lessonId}")
    public Result<Void> update(@PathVariable("courseId") @Positive Long courseId,
                               @PathVariable("lessonId") @Positive Long lessonId,
                               @Valid @RequestBody CourseLessonSaveDTO input) {
        courseLessonService.updateLesson(courseId, lessonId, input);
        return Result.success();
    }

    @Operation(summary = "删除课节")
    @DeleteMapping("/{lessonId}")
    public Result<Void> delete(@PathVariable("courseId") @Positive Long courseId,
                               @PathVariable("lessonId") @Positive Long lessonId) {
        courseLessonService.deleteLesson(courseId, lessonId);
        return Result.success();
    }

    @Operation(summary = "上传或替换课节 MP4 视频")
    @PutMapping(value = "/{lessonId}/video", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<Void> uploadVideo(@PathVariable("courseId") @Positive Long courseId,
                                    @PathVariable("lessonId") @Positive Long lessonId,
                                    @RequestPart("file") MultipartFile file) {
        courseLessonService.uploadVideo(courseId, lessonId, file);
        return Result.success();
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public Result<Void> handleOversizedVideo() {
        return Result.failed(ResultCode.VALIDATE_FAILED.getCode(), "视频超过上传大小限制");
    }

    @ExceptionHandler(MissingServletRequestPartException.class)
    public Result<Void> handleMissingVideo() {
        return Result.failed(ResultCode.VALIDATE_FAILED.getCode(), "请选择需要上传的 MP4 视频");
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public Result<Void> handleInvalidId() {
        return Result.failed(ResultCode.VALIDATE_FAILED.getCode(), "课程和课节 ID 必须是正整数");
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public Result<Void> handleInvalidBody() {
        return Result.failed(ResultCode.VALIDATE_FAILED.getCode(), "课节请求体必须是有效的 JSON 对象");
    }
}
