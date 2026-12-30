package com.eams.course.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

import java.time.LocalDateTime;

/** 课程下的一个课节。 */
@Data
@TableName("edu_course_lesson")
public class EduCourseLesson {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long courseId;
    private String title;
    private Integer sortOrder;
    private Boolean previewEnabled;
    @JsonIgnore
    private String videoKey;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;

    /** 后台根据此字段区分是否已上传视频。 */
    public boolean isVideoUploaded() {
        return videoKey != null;
    }
}
