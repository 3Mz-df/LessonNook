package com.eams.course.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 课程实体
 */
@Data
@TableName("edu_course")
public class EduCourse {

    //课程ID
    @TableId(type = IdType.AUTO)
    private Long id;

    // 归属的用户 ID，空值表示由平台管理员管理的存量内容。
    private Long ownerUserId;

    private String courseName;
    private String description;
    private String audience;
    private String learningObjectives;

    // 0 草稿，1 上架，2 下架。
    private Integer status;

    // 非空表示平台限制发布，只有管理员可以解除。
    private String moderationReason;

    private LocalDateTime createTime;
    private LocalDateTime updateTime;

}
