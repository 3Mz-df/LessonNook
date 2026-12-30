package com.eams.course.mapper;

import com.eams.common.enums.PlatformRole;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** 两个服务目前共用开发库，课程服务仅读取启用账号的平台角色。 */
public interface PlatformAccountMapper {
    @Select("SELECT platform_role FROM sys_user WHERE id = #{userId} AND status = 1")
    PlatformRole findActiveRole(@Param("userId") Long userId);

    @Select("SELECT platform_role FROM sys_user WHERE id = #{userId} AND status = 1 FOR UPDATE")
    PlatformRole lockActiveRole(@Param("userId") Long userId);
}
