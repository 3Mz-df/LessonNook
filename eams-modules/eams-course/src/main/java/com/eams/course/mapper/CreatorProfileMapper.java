package com.eams.course.mapper;

import com.eams.course.vo.CreatorProfileVO;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface CreatorProfileMapper {
    @Select("""
            SELECT u.id, COALESCE(p.display_name, CONCAT('创作者 ', u.id)) AS displayName,
                   COALESCE(p.bio, '') AS bio
            FROM sys_user u
            LEFT JOIN edu_creator_profile p ON p.user_id = u.id
            WHERE u.id = #{userId} AND u.platform_role = 'CREATOR' AND u.status = 1
            """)
    CreatorProfileVO findActiveCreator(@Param("userId") Long userId);

    @Insert("""
            INSERT INTO edu_creator_profile (user_id, display_name, bio) VALUES (#{userId}, #{displayName}, #{bio})
            ON DUPLICATE KEY UPDATE display_name = #{displayName}, bio = #{bio}
            """)
    void save(@Param("userId") Long userId, @Param("displayName") String displayName, @Param("bio") String bio);
}
