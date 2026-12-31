package com.eams.course.controller;

import com.eams.common.enums.ResultCode;
import com.eams.common.exception.BizException;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.util.function.Supplier;

/** 使用 Resource 交给 Spring 处理 Range；所有视频响应统一禁止缓存。 */
final class CourseVideoResponse {
    private static final MediaType MP4 = MediaType.valueOf("video/mp4");

    private CourseVideoResponse() {
    }

    static ResponseEntity<Resource> publicVideo(Resource resource) {
        return video(resource, false);
    }

    static ResponseEntity<Resource> protectedVideo(Supplier<Resource> source) {
        try {
            return video(source.get(), true);
        } catch (BizException exception) {
            HttpStatus status = exception.getCode() == ResultCode.FORBIDDEN.getCode()
                    ? HttpStatus.FORBIDDEN : HttpStatus.NOT_FOUND;
            return unavailable(status);
        }
    }

    static ResponseEntity<Resource> unavailable(HttpStatus status) {
        return ResponseEntity.status(status).cacheControl(CacheControl.noStore()).build();
    }

    private static ResponseEntity<Resource> video(Resource resource, boolean sameOrigin) {
        ResponseEntity.BodyBuilder response = ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .header("X-Content-Type-Options", "nosniff").contentType(MP4);
        if (sameOrigin) response.header("Cross-Origin-Resource-Policy", "same-origin");
        return response.body(resource);
    }
}
