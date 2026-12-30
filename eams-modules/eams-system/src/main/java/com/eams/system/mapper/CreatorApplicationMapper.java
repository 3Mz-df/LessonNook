package com.eams.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.eams.system.entity.CreatorApplication;
import com.eams.system.enums.CreatorApplicationStatus;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface CreatorApplicationMapper extends BaseMapper<CreatorApplication> {
    @Select("""
            <script>
            SELECT a.*, u.username
            FROM sys_creator_application a
            JOIN sys_user u ON u.id = a.user_id
            <if test="status != null">WHERE a.status = #{status}</if>
            ORDER BY a.id DESC
            </script>
            """)
    Page<CreatorApplication> selectReviewPage(Page<CreatorApplication> page,
                                              @Param("status") CreatorApplicationStatus status);
}
