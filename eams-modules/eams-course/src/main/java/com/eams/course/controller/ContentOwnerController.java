package com.eams.course.controller;

import com.eams.common.api.Result;
import com.eams.course.dto.ContentOwnerAssignmentDTO;
import com.eams.course.service.ContentOwnerService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/content")
public class ContentOwnerController {
    private final ContentOwnerService contentOwnerService;

    public ContentOwnerController(ContentOwnerService contentOwnerService) {
        this.contentOwnerService = contentOwnerService;
    }

    @PutMapping("/owner")
    public Result<Void> assign(@Valid @RequestBody ContentOwnerAssignmentDTO input) {
        contentOwnerService.assignPlatformContent(input);
        return Result.success();
    }
}
