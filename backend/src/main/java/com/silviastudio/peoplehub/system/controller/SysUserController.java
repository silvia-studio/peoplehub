package com.silviastudio.peoplehub.system.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.silviastudio.peoplehub.common.api.ApiResponse;
import com.silviastudio.peoplehub.common.api.PageQuery;
import com.silviastudio.peoplehub.common.api.PageResult;
import com.silviastudio.peoplehub.common.audit.Audit;
import com.silviastudio.peoplehub.common.exception.BizException;
import com.silviastudio.peoplehub.common.security.SecurityUtils;
import com.silviastudio.peoplehub.system.entity.SysRole;
import com.silviastudio.peoplehub.system.entity.SysUser;
import com.silviastudio.peoplehub.system.mapper.SysRoleMapper;
import com.silviastudio.peoplehub.system.mapper.SysUserMapper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;

@RestController
@RequestMapping("/api/system/users")
@PreAuthorize("hasAuthority('system:user')")
public class SysUserController {

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final PasswordEncoder passwordEncoder;
    private final JdbcTemplate jdbc;

    public SysUserController(SysUserMapper userMapper, SysRoleMapper roleMapper,
                             PasswordEncoder passwordEncoder, JdbcTemplate jdbc) {
        this.userMapper = userMapper;
        this.roleMapper = roleMapper;
        this.passwordEncoder = passwordEncoder;
        this.jdbc = jdbc;
    }

    public record RoleBrief(Long id, String name) {}
    public record UserVO(Long id, String username, String displayName, Long employeeId, String employeeName,
                         Integer status, List<RoleBrief> roles, LocalDateTime lastLoginAt,
                         LocalDateTime lockedUntil, LocalDateTime createdAt) {}
    public record CreateUserReq(
            @NotBlank(message = "用户名不能为空") @Size(max = 64) String username,
            @NotBlank(message = "显示名不能为空") @Size(max = 64) String displayName,
            @NotBlank(message = "密码不能为空") @Size(min = 8, max = 64, message = "密码至少 8 位") String password,
            Long employeeId,
            List<Long> roleIds,
            Integer status) {}
    public record UpdateUserReq(
            @NotBlank(message = "显示名不能为空") @Size(max = 64) String displayName,
            Long employeeId,
            List<Long> roleIds,
            Integer status) {}
    public record ResetPwdReq(
            @NotBlank(message = "密码不能为空") @Size(min = 8, max = 64, message = "密码至少 8 位") String password) {}

    @GetMapping
    public ApiResponse<PageResult<UserVO>> list(PageQuery pq, @RequestParam(required = false) String keyword) {
        LambdaQueryWrapper<SysUser> qw = new LambdaQueryWrapper<>();
        if (keyword != null && !keyword.isBlank()) {
            String k = keyword.trim();
            qw.and(w -> w.like(SysUser::getUsername, k).or().like(SysUser::getDisplayName, k));
        }
        qw.orderByAsc(SysUser::getId);
        Page<SysUser> page = userMapper.selectPage(pq.toPage(), qw);
        return ApiResponse.ok(PageResult.of(page, this::toVO));
    }

    @PostMapping
    @Transactional
    @Audit(module = "system", action = "createUser")
    public ApiResponse<UserVO> create(@Valid @RequestBody CreateUserReq req) {
        String uname = req.username().trim();
        if (userMapper.selectCount(new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, uname)) > 0) {
            throw BizException.badRequest("用户名已存在");
        }
        SysUser u = new SysUser();
        u.setUsername(uname);
        u.setDisplayName(req.displayName().trim());
        u.setPasswordHash(passwordEncoder.encode(req.password()));
        u.setEmployeeId(req.employeeId());
        u.setStatus(req.status() == null ? 1 : req.status());
        u.setBuiltin(0);
        u.setFailedCount(0);
        userMapper.insert(u);
        saveRoles(u.getId(), req.roleIds());
        return ApiResponse.ok(toVO(userMapper.selectById(u.getId())));
    }

    @PutMapping("/{id}")
    @Transactional
    @Audit(module = "system", action = "updateUser")
    public ApiResponse<UserVO> update(@PathVariable Long id, @Valid @RequestBody UpdateUserReq req) {
        SysUser u = userMapper.selectById(id);
        if (u == null) throw BizException.notFound("用户");
        u.setDisplayName(req.displayName().trim());
        u.setEmployeeId(req.employeeId());
        if (req.status() != null) {
            if (Integer.valueOf(1).equals(u.getBuiltin()) && req.status() == 0) {
                throw BizException.badRequest("内置管理员不能停用");
            }
            u.setStatus(req.status());
        }
        userMapper.updateById(u);
        if (req.roleIds() != null) {
            saveRoles(id, req.roleIds());
        }
        return ApiResponse.ok(toVO(userMapper.selectById(id)));
    }

    @PutMapping("/{id}/reset-password")
    @Audit(module = "system", action = "resetPassword")
    public ApiResponse<Void> resetPassword(@PathVariable Long id, @Valid @RequestBody ResetPwdReq req) {
        SysUser u = userMapper.selectById(id);
        if (u == null) throw BizException.notFound("用户");
        u.setPasswordHash(passwordEncoder.encode(req.password()));
        u.setFailedCount(0);
        u.setLockedUntil(null);
        userMapper.updateById(u);
        return ApiResponse.ok();
    }

    @DeleteMapping("/{id}")
    @Transactional
    @Audit(module = "system", action = "deleteUser")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        SysUser u = userMapper.selectById(id);
        if (u == null) throw BizException.notFound("用户");
        if (Integer.valueOf(1).equals(u.getBuiltin())) {
            throw BizException.badRequest("内置管理员不能删除");
        }
        if (id.equals(SecurityUtils.currentUser().userId())) {
            throw BizException.badRequest("不能删除当前登录用户");
        }
        roleMapper.deleteUserRoles(id);
        userMapper.deleteById(id);
        return ApiResponse.ok();
    }

    private void saveRoles(Long userId, List<Long> roleIds) {
        roleMapper.deleteUserRoles(userId);
        if (roleIds != null) {
            for (Long rid : new LinkedHashSet<>(roleIds)) {
                roleMapper.insertUserRole(userId, rid);
            }
        }
    }

    private UserVO toVO(SysUser u) {
        List<RoleBrief> roles = roleMapper.selectByUserId(u.getId()).stream()
                .map(r -> new RoleBrief(r.getId(), r.getName()))
                .toList();
        String empName = null;
        if (u.getEmployeeId() != null) {
            List<String> names = jdbc.queryForList(
                    "SELECT name FROM hr_employee WHERE id = ?", String.class, u.getEmployeeId());
            if (!names.isEmpty()) empName = names.get(0);
        }
        return new UserVO(u.getId(), u.getUsername(), u.getDisplayName(), u.getEmployeeId(), empName,
                u.getStatus(), roles, u.getLastLoginAt(), u.getLockedUntil(), u.getCreatedAt());
    }
}
