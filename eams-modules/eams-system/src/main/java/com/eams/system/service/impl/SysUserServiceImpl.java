package com.eams.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.eams.common.api.PageResult;
import com.eams.common.enums.PlatformRole;
import com.eams.common.enums.ResultCode;
import com.eams.common.exception.BizException;
import com.eams.system.dto.LoginDTO;
import com.eams.system.dto.RegisterDTO;
import com.eams.system.entity.SysUser;
import com.eams.system.mapper.SysUserMapper;
import com.eams.system.service.SysUserService;
import com.eams.common.security.JwtTokenService;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;

/**
 * 用户服务实现
 */
@Service
public class SysUserServiceImpl extends ServiceImpl<SysUserMapper, SysUser> implements SysUserService {
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService jwtTokenService;

    // 注入密码校验和令牌签发所需的对象。
    public SysUserServiceImpl(PasswordEncoder passwordEncoder, JwtTokenService jwtTokenService) {
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenService = jwtTokenService;
    }

    @Override
    public PageResult<SysUser> pageQuery(Long pageNum, Long pageSize, String keyword, Integer userType, Integer status) {
        //构建分页对象
        Page<SysUser> page = new Page<>(pageNum, pageSize);
        //构建条件构造器
        LambdaQueryWrapper<SysUser> wrapper = new LambdaQueryWrapper<>();
        //关键词模糊匹配（手机号，用户名）
        if (keyword != null && !keyword.isEmpty()) {
            wrapper.and(w -> w.like(SysUser::getUsername, keyword)
                    .or().like(SysUser::getPhone, keyword));
        }
        //(用户类型) 传了才筛选
        if (userType != null){
            wrapper.eq(SysUser::getUserType, userType);
        }
        //(状态) 传了才筛选
        if (status != null){
            wrapper.eq(SysUser::getStatus, status);
        }
        //执行分页查询 条件清单一并上交
        this.page(page, wrapper);
        //返回分页结果
        return PageResult.of(page.getCurrent(), page.getSize(), page.getTotal(), page.getRecords());
    }

    @Override
    public String login(LoginDTO loginDTO, boolean adminLogin) {
        //根据用户名查用户
        SysUser user = this.getOne(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, loginDTO.getUsername().trim()));
        //用户不存在
        if (user == null || user.getPassword() == null || passwordTooLong(loginDTO.getPassword())
                || !passwordEncoder.matches(loginDTO.getPassword(), user.getPassword())) {
            throw new BizException(ResultCode.UNAUTHORIZED, "用户名或密码错误");
        }
        if (!Integer.valueOf(1).equals(user.getStatus())) {
            throw new BizException(ResultCode.FORBIDDEN, "账号已停用");
        }

        boolean isAdmin = user.getPlatformRole() == PlatformRole.ADMIN;
        if (adminLogin != isAdmin) {
            throw new BizException(ResultCode.FORBIDDEN,
                    adminLogin ? "请使用管理员账号登录" : "请从管理员入口登录");
        }
        return jwtTokenService.generateToken(user.getId(), user.getUsername());
    }

    @Override
    public void register(RegisterDTO input) {
        SysUser user = new SysUser();
        user.setUsername(input.username());
        user.setPassword(input.password());
        user.setStatus(1);
        addUser(user);
    }

    @Override
    public void addUser(SysUser user) {
        //密码不能为空
        if (user.getPassword() == null || user.getPassword().isEmpty()) {
            throw new BizException("密码不能为空");
        }
        // 新账号默认为学员，由平台管理员单独开通发课权限。
        user.setId(null);
        user.setPlatformRole(PlatformRole.LEARNER);
        //把明文密码加密成密文，再入库
        user.setPassword(encodePassword(user.getPassword()));
        try {
            this.save(user);
        } catch (DuplicateKeyException e) {
            throw new BizException(ResultCode.VALIDATE_FAILED, "用户名已存在");
        }
    }

    @Override
    public void updateUser(SysUser user) {
        SysUser existing = requireUser(user.getId());
        if (existing.getPlatformRole() == PlatformRole.ADMIN && user.getStatus() != null && user.getStatus() != 1) {
            throw new BizException(ResultCode.FORBIDDEN, "平台管理员账号不能通过此接口停用");
        }
        user.setPlatformRole(null);
        // 传了密码才加密；没传（null 或空串），让 updateById 自动跳过，保持原密码不变
        if (user.getPassword() != null && !user.getPassword().isEmpty()) {
            user.setPassword(encodePassword(user.getPassword()));
        } else {
            user.setPassword(null);
        }
        try {
            this.updateById(user);
        } catch (DuplicateKeyException e) {
            throw new BizException(ResultCode.VALIDATE_FAILED, "用户名已存在");
        }
    }

    @Override
    public void changePlatformRole(Long id, PlatformRole platformRole) {
        SysUser account = requireUser(id);
        if (account.getPlatformRole() == PlatformRole.ADMIN) {
            throw new BizException(ResultCode.FORBIDDEN, "不能通过此接口更改平台管理员角色");
        }
        if (platformRole != PlatformRole.LEARNER) {
            throw new BizException(ResultCode.FORBIDDEN, "请通过创作者申请审核开通权限");
        }
        if (account.getPlatformRole() == platformRole) {
            return;
        }
        if (!this.update(new LambdaUpdateWrapper<SysUser>()
                .eq(SysUser::getId, id)
                .ne(SysUser::getPlatformRole, PlatformRole.ADMIN)
                .set(SysUser::getPlatformRole, platformRole))) {
            throw new BizException("角色修改失败，请刷新后重试");
        }
    }

    @Override
    public void deleteUser(Long id) {
        boolean deleted = this.remove(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getId, id)
                .ne(SysUser::getPlatformRole, PlatformRole.ADMIN));
        if (!deleted && this.getById(id) != null) {
            throw new BizException(ResultCode.FORBIDDEN, "平台管理员账号不能通过此接口删除");
        }
    }

    private String encodePassword(String password) {
        if (passwordTooLong(password)) {
            throw new BizException(ResultCode.VALIDATE_FAILED, "密码不能超过 72 字节");
        }
        return passwordEncoder.encode(password);
    }

    private static boolean passwordTooLong(String password) {
        return password.getBytes(StandardCharsets.UTF_8).length > 72;
    }

    private SysUser requireUser(Long id) {
        if (id == null || id <= 0) {
            throw new BizException(ResultCode.VALIDATE_FAILED, "用户 ID 必须是正整数");
        }
        SysUser account = this.getById(id);
        if (account == null) {
            throw new BizException(ResultCode.NOT_FOUND, "用户不存在");
        }
        return account;
    }
}
