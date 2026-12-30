package com.eams.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eams.system.enums.CreatorApplicationStatus;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("sys_creator_application")
public class CreatorApplication {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String reason;
    private CreatorApplicationStatus status;
    private String reviewNote;
    private Long reviewerUserId;
    private LocalDateTime submittedAt;
    private LocalDateTime reviewedAt;

    // 管理员查看列表时联查账号名。
    @TableField(exist = false)
    private String username;
}
