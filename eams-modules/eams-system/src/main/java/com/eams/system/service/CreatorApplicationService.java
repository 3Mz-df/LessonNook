package com.eams.system.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.eams.common.api.PageResult;
import com.eams.common.context.UserContext;
import com.eams.common.enums.PlatformRole;
import com.eams.common.enums.ResultCode;
import com.eams.common.exception.BizException;
import com.eams.system.dto.CreatorApplicationReviewDTO;
import com.eams.system.dto.CreatorApplicationSubmitDTO;
import com.eams.system.entity.CreatorApplication;
import com.eams.system.entity.SysUser;
import com.eams.system.enums.CreatorApplicationStatus;
import com.eams.system.mapper.CreatorApplicationMapper;
import com.eams.system.mapper.SysUserMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
public class CreatorApplicationService {
    private final CreatorApplicationMapper applicationMapper;
    private final SysUserMapper userMapper;

    public CreatorApplicationService(CreatorApplicationMapper applicationMapper, SysUserMapper userMapper) {
        this.applicationMapper = applicationMapper;
        this.userMapper = userMapper;
    }

    public CreatorApplication currentApplication() {
        return latestApplication(UserContext.requireLogin().getUserId());
    }

    @Transactional
    public Long submit(CreatorApplicationSubmitDTO input) {
        Long userId = UserContext.requireLogin().getUserId();
        // 同一账号的提交和审核都先锁账号，防止重复提交或同时开通权限。
        SysUser account = lockAccount(userId);
        requireActiveLearner(account);
        CreatorApplication previous = latestApplication(userId);
        if (previous != null && previous.getStatus() == CreatorApplicationStatus.PENDING) {
            throw new BizException("已有待审核的申请");
        }

        CreatorApplication application = new CreatorApplication();
        application.setUserId(userId);
        application.setReason(input.reason().strip());
        application.setStatus(CreatorApplicationStatus.PENDING);
        applicationMapper.insert(application);
        return application.getId();
    }

    public PageResult<CreatorApplication> reviewPage(long pageNum, long pageSize, String status) {
        UserContext.requirePlatformAdmin();
        if (pageNum < 1 || pageNum > Integer.MAX_VALUE || pageSize < 1 || pageSize > 100) {
            throw new BizException(ResultCode.VALIDATE_FAILED, "页码和每页条数无效");
        }
        CreatorApplicationStatus filter = null;
        if (status != null && !status.isBlank()) {
            try {
                filter = CreatorApplicationStatus.valueOf(status);
            } catch (IllegalArgumentException e) {
                throw new BizException(ResultCode.VALIDATE_FAILED, "申请状态无效");
            }
        }
        Page<CreatorApplication> page = applicationMapper.selectReviewPage(new Page<>(pageNum, pageSize), filter);
        return PageResult.of(page.getCurrent(), page.getSize(), page.getTotal(), page.getRecords());
    }

    @Transactional
    public void review(Long id, CreatorApplicationReviewDTO input) {
        Long reviewerId = UserContext.requirePlatformAdmin().getUserId();
        String note = input.note() == null ? "" : input.note().strip();
        if (!input.approved() && note.isEmpty()) {
            throw new BizException(ResultCode.VALIDATE_FAILED, "请填写驳回原因");
        }
        CreatorApplication application = applicationMapper.selectById(id);
        if (application == null) {
            throw new BizException(ResultCode.NOT_FOUND, "申请不存在");
        }
        SysUser account = lockAccount(application.getUserId());
        CreatorApplicationStatus decision = input.approved()
                ? CreatorApplicationStatus.APPROVED : CreatorApplicationStatus.REJECTED;
        int affected = applicationMapper.update(null, new LambdaUpdateWrapper<CreatorApplication>()
                .eq(CreatorApplication::getId, id)
                .eq(CreatorApplication::getStatus, CreatorApplicationStatus.PENDING)
                .set(CreatorApplication::getStatus, decision)
                .set(CreatorApplication::getReviewerUserId, reviewerId)
                .set(CreatorApplication::getReviewNote, note.isEmpty() ? null : note)
                .set(CreatorApplication::getReviewedAt, LocalDateTime.now()));
        if (affected != 1) {
            throw new BizException("此申请已处理，请刷新列表");
        }
        if (input.approved()) {
            // 开通角色和批准申请在同一笔事务里完成。
            requireActiveLearner(account);
            userMapper.update(null, new LambdaUpdateWrapper<SysUser>()
                    .eq(SysUser::getId, application.getUserId())
                    .set(SysUser::getPlatformRole, PlatformRole.CREATOR));
        }
    }

    private CreatorApplication latestApplication(Long userId) {
        return applicationMapper.selectOne(new LambdaQueryWrapper<CreatorApplication>()
                .eq(CreatorApplication::getUserId, userId)
                .orderByDesc(CreatorApplication::getId)
                .last("LIMIT 1"));
    }

    private SysUser lockAccount(Long userId) {
        SysUser account = userMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .select(SysUser::getId, SysUser::getStatus, SysUser::getPlatformRole)
                .eq(SysUser::getId, userId)
                .last("FOR UPDATE"));
        if (account == null) {
            throw new BizException(ResultCode.NOT_FOUND, "账号不存在");
        }
        return account;
    }

    private void requireActiveLearner(SysUser account) {
        if (account.getPlatformRole() != PlatformRole.LEARNER || !Integer.valueOf(1).equals(account.getStatus())) {
            throw new BizException(ResultCode.FORBIDDEN, "只有已启用的学员账号可以开通创作者权限");
        }
    }
}
