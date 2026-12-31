package com.eams.course.controller;

import com.eams.common.api.PageResult;
import com.eams.common.api.Result;
import com.eams.common.enums.ResultCode;
import com.eams.common.security.JwtTokenService;
import com.eams.course.dto.LessonProgressDTO;
import com.eams.course.security.CourseJwtFilter;
import com.eams.course.service.CourseLearningService;
import com.eams.course.service.CourseLessonService;
import com.eams.course.vo.LearningCourseDetailVO;
import com.eams.course.vo.LearningCourseVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.time.Duration;
import java.util.List;

@Tag(name = "学员端课程学习")
@Validated
@RestController
@RequestMapping("/learning")
public class CourseLearningController {
    private final CourseLearningService learningService;
    private final CourseLessonService lessonService;
    private final JwtTokenService jwtTokenService;

    public CourseLearningController(CourseLearningService learningService, CourseLessonService lessonService,
                                    JwtTokenService jwtTokenService) {
        this.learningService = learningService;
        this.lessonService = lessonService;
        this.jwtTokenService = jwtTokenService;
    }

    @Operation(summary = "查看当前账号已经领取的套餐内课程")
    @GetMapping("/packages/{packageId}/enrollments")
    public Result<List<Long>> enrolledCourses(@PathVariable("packageId") @Positive Long packageId) {
        return Result.success(learningService.listEnrolledCourseIds(packageId));
    }

    @Operation(summary = "领取已上架免费套餐内的课程")
    @PutMapping("/packages/{packageId}/courses/{courseId}/enrollment")
    public Result<Void> enroll(@PathVariable("packageId") @Positive Long packageId,
                               @PathVariable("courseId") @Positive Long courseId) {
        learningService.enroll(packageId, courseId);
        return Result.success();
    }

    @GetMapping("/courses/{courseId}/enrollment")
    public Result<Boolean> enrollment(@PathVariable("courseId") @Positive Long courseId) {
        return Result.success(learningService.hasEnrollment(courseId));
    }

    @Operation(summary = "分页查看我的课程")
    @GetMapping("/courses")
    public Result<PageResult<LearningCourseVO>> list(@RequestParam(value = "pageNum", defaultValue = "1")
                                                    @Positive int pageNum) {
        return Result.success(learningService.listCourses(pageNum));
    }

    @Operation(summary = "查看个人课程的课节和进度")
    @GetMapping("/courses/{courseId}")
    public Result<LearningCourseDetailVO> detail(@PathVariable("courseId") @Positive Long courseId) {
        return Result.success(learningService.getCourse(courseId));
    }

    @Operation(summary = "为浏览器播放器设置短期播放凭据")
    @PostMapping("/session")
    public ResponseEntity<Result<Void>> openSession(@RequestHeader(HttpHeaders.AUTHORIZATION) String authorization,
                                                    HttpServletRequest request) {
        learningService.requireLearner();
        return sessionResponse(request, jwtTokenService.generatePlaybackToken(authorization), JwtTokenService.PLAYBACK_LIFETIME);
    }

    @Operation(summary = "清除当前浏览器的播放凭据")
    @DeleteMapping("/session")
    public ResponseEntity<Result<Void>> closeSession(HttpServletRequest request) {
        return sessionResponse(request, "", Duration.ZERO);
    }

    @Operation(summary = "播放已领取课程的正片")
    @GetMapping("/courses/{courseId}/lessons/{lessonId}/video")
    public ResponseEntity<Resource> video(@PathVariable("courseId") @Positive Long courseId,
                                          @PathVariable("lessonId") @Positive Long lessonId) {
        return CourseVideoResponse.protectedVideo(() -> learningService.getVideo(courseId, lessonId));
    }

    @Operation(summary = "创作者私下预览自己的课节，支持草稿，不记录学习进度")
    @GetMapping("/preview/courses/{courseId}/lessons/{lessonId}/video")
    public ResponseEntity<Resource> ownerPreview(@PathVariable("courseId") @Positive Long courseId,
                                                 @PathVariable("lessonId") @Positive Long lessonId) {
        return CourseVideoResponse.protectedVideo(() -> lessonService.ownerPreview(courseId, lessonId));
    }

    @Operation(summary = "保存个人课节的播放位置")
    @PutMapping("/courses/{courseId}/lessons/{lessonId}/progress")
    public Result<Void> progress(@PathVariable("courseId") @Positive Long courseId,
                                 @PathVariable("lessonId") @Positive Long lessonId,
                                 @Valid @RequestBody LessonProgressDTO input) {
        learningService.saveProgress(courseId, lessonId, input);
        return Result.success();
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public Result<Void> handleInvalidNumber() {
        return Result.failed(ResultCode.VALIDATE_FAILED.getCode(), "编号和页码必须是正整数");
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public Result<Void> handleInvalidProgress() {
        return Result.failed(ResultCode.VALIDATE_FAILED.getCode(), "学习进度必须是有效的 JSON 对象");
    }

    private ResponseEntity<Result<Void>> sessionResponse(HttpServletRequest request, String token, Duration lifetime) {
        // 由浏览器按 /session 的外部地址确定 Cookie 路径，兼容不同反向代理前缀。
        ResponseCookie cookie = ResponseCookie.from(CourseJwtFilter.PLAYBACK_COOKIE, token)
                .httpOnly(true).sameSite("Strict").secure(request.isSecure()).maxAge(lifetime).build();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE, cookie.toString()).body(Result.success());
    }
}
