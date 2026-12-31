package com.silviastudio.peoplehub.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.silviastudio.peoplehub.system.entity.SysRole;
import org.apache.ibatis.annotations.*;

import java.util.List;

public interface SysRoleMapper extends BaseMapper<SysRole> {

    @Select("SELECT r.* FROM sys_role r JOIN sys_user_role ur ON r.id = ur.role_id WHERE ur.user_id = #{userId}")
    List<SysRole> selectByUserId(Long userId);

    @Select("SELECT role_id FROM sys_user_role WHERE user_id = #{userId}")
    List<Long> selectRoleIdsByUserId(Long userId);

    @Select("SELECT COUNT(1) FROM sys_user_role WHERE role_id = #{roleId}")
    long countUsersByRoleId(Long roleId);

    @Delete("DELETE FROM sys_user_role WHERE user_id = #{userId}")
    void deleteUserRoles(Long userId);

    @Insert("INSERT INTO sys_user_role (user_id, role_id) VALUES (#{userId}, #{roleId})")
    void insertUserRole(@Param("userId") Long userId, @Param("roleId") Long roleId);

    @Select("SELECT permission_code FROM sys_role_permission WHERE role_id = #{roleId}")
    List<String> selectPermissionsByRoleId(Long roleId);

    @Delete("DELETE FROM sys_role_permission WHERE role_id = #{roleId}")
    void deleteRolePermissions(Long roleId);

    @Insert("INSERT INTO sys_role_permission (role_id, permission_code) VALUES (#{roleId}, #{code})")
    void insertRolePermission(@Param("roleId") Long roleId, @Param("code") String code);

    @Select("SELECT dept_id FROM sys_role_dept WHERE role_id = #{roleId}")
    List<Long> selectDeptIdsByRoleId(Long roleId);

    @Delete("DELETE FROM sys_role_dept WHERE role_id = #{roleId}")
    void deleteRoleDepts(Long roleId);

    @Insert("INSERT INTO sys_role_dept (role_id, dept_id) VALUES (#{roleId}, #{deptId})")
    void insertRoleDept(@Param("roleId") Long roleId, @Param("deptId") Long deptId);
}
