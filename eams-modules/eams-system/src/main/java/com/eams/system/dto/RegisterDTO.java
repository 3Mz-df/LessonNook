package com.eams.system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** 自助注册只接收账号和密码，角色由服务端指定。 */
public record RegisterDTO(
        @NotBlank(message = "用户名不能为空")
        @Pattern(regexp = "[A-Za-z0-9_]{2,20}", message = "用户名需为 2 到 20 位字母、数字或下划线")
        String username,
        @NotBlank(message = "密码不能为空")
        @Size(min = 8, max = 72, message = "密码长度需为 8 到 72 个字符")
        String password) {
}
