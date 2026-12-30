package com.eams.system.interceptor;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.eams.common.api.Result;
import com.eams.common.context.UserContext;
import com.eams.common.enums.ResultCode;
import com.eams.common.security.JwtTokenService;
import com.eams.system.entity.SysUser;
import com.eams.system.mapper.SysUserMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * JWT 登录拦截器：校验请求头里的 token，不合法就拦截返回 401
 */
@Component
public class JwtInterceptor implements HandlerInterceptor {

    private final ObjectMapper objectMapper;
    private final JwtTokenService jwtTokenService;

    private final SysUserMapper sysUserMapper;

    public JwtInterceptor(ObjectMapper objectMapper, JwtTokenService jwtTokenService, SysUserMapper sysUserMapper) {
        this.objectMapper = objectMapper;
        this.jwtTokenService = jwtTokenService;
        this.sysUserMapper = sysUserMapper;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        UserContext.UserInfo user = jwtTokenService.authenticate(request.getHeader(HttpHeaders.AUTHORIZATION));
        if (user == null) {
            return reject(response);
        }
        // 检查账号的最新状态，已停用或已删除的账号不能继续使用旧令牌。
        SysUser account = sysUserMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .select(SysUser::getPlatformRole)
                .eq(SysUser::getId, user.getUserId())
                .eq(SysUser::getStatus, 1));
        if (account == null || account.getPlatformRole() == null) {
            return reject(response);
        }
        user.setPlatformRole(account.getPlatformRole());
        UserContext.set(user);
        return true;
    }

    // 请求结束时调用：清空线程池
    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        UserContext.remove();
    }

    // 拦截并返回 401（把错误信息写成 JSON 写回给前端）
    private boolean reject(HttpServletResponse response) throws Exception {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED); // HTTP 状态码 401
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        response.setContentType("application/json;charset=UTF-8");
        Result<Void> result = Result.failed(ResultCode.UNAUTHORIZED);
        response.getWriter().write(objectMapper.writeValueAsString(result));
        return false; // 返回 false = 拦截
    }
}
