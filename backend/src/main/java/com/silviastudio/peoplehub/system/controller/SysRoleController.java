package com.silviastudio.peoplehub.system.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.silviastudio.peoplehub.common.api.ApiResponse;
import com.silviastudio.peoplehub.common.audit.Audit;
import com.silviastudio.peoplehub.common.exception.BizException;
import com.silviastudio.peoplehub.common.security.DataScope;
import com.silviastudio.peoplehub.common.security.Permissions;
import com.silviastudio.peoplehub.system.entity.SysRole;
import com.silviastudio.peoplehub.system.mapper.SysRoleMapper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashSet;
import java.util.List;

@RestController
@RequestMapping("/api/system")
public class SysRoleController {

    private final SysRoleMapper roleMapper;

    public SysRoleController(SysRoleMapper roleMapper) {
        this.roleMapper = roleMapper;
    }

    public record RoleVO(Long id, String code, String name, String description, boolean builtin,
                         String dataScope, List<Long> customDeptIds, List<String> permissions, long userCount) {}
    public record RoleReq(
            @NotBlank(message = "角色编码不能为空") @Size(max = 64) String code,
            @NotBlank(message = "角色名称不能为空") @Size(max = 64) String name,
            @Size(max = 255) String description,
            @NotBlank(message = "数据范围不能为空") String dataScope,
            List<Long> customDeptIds,
            List<String> permissions) {}

    @GetMapping("/permissions")
    public ApiResponse<List<Permissions.Group>> permissions() {
        return ApiResponse.ok(Permissions.ALL_GROUPS);
    }

    @GetMapping("/roles")
    @PreAuthorize("hasAnyAuthority('system:role', 'system:user')")
    public ApiResponse<List<RoleVO>> list() {
        List<SysRole> list = roleMapper.selectList(new LambdaQueryWrapper<SysRole>().orderByAsc(SysRole::getId));
        return ApiResponse.ok(list.stream().map(this::toVO).toList());
    }

    @GetMapping("/roles/{id}")
    @PreAuthorize("hasAuthority('system:role')")
    public ApiResponse<RoleVO> get(@PathVariable Long id) {
        SysRole r = roleMapper.selectById(id);
        if (r == null) throw BizException.notFound("角色");
        return ApiResponse.ok(toVO(r));
    }

    @PostMapping("/roles")
    @Transactional
    @PreAuthorize("hasAuthority('system:role')")
    @Audit(module = "system", action = "createRole")
    public ApiResponse<RoleVO> create(@Valid @RequestBody RoleReq req) {
        validateScope(req.dataScope());
        String code = req.code().trim().toUpperCase();
        if (roleMapper.selectCount(new LambdaQueryWrapper<SysRole>().eq(SysRole::getCode, code)) > 0) {
            throw BizException.badRequest("角色编码已存在");
        }
        SysRole r = new SysRole();
        r.setCode(code);
        r.setName(req.name().trim());
        r.setDescription(req.description());
        r.setBuiltin(0);
        r.setDataScope(req.dataScope());
        roleMapper.insert(r);
        saveGrants(r.getId(), req.permissions(), req.customDeptIds());
        return ApiResponse.ok(toVO(roleMapper.selectById(r.getId())));
    }

    @PutMapping("/roles/{id}")
    @Transactional
    @PreAuthorize("hasAuthority('system:role')")
    @Audit(module = "system", action = "updateRole")
    public ApiResponse<RoleVO> update(@PathVariable Long id, @Valid @RequestBody RoleReq req) {
        validateScope(req.dataScope());
        SysRole r = roleMapper.selectById(id);
        if (r == null) throw BizException.notFound("角色");
        r.setName(req.name().trim());
        r.setDescription(req.description());
        r.setDataScope(req.dataScope());
        roleMapper.updateById(r);
        saveGrants(id, req.permissions(), req.customDeptIds());
        return ApiResponse.ok(toVO(roleMapper.selectById(id)));
    }

    @DeleteMapping("/roles/{id}")
    @Transactional
    @PreAuthorize("hasAuthority('system:role')")
    @Audit(module = "system", action = "deleteRole")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        SysRole r = roleMapper.selectById(id);
        if (r == null) throw BizException.notFound("角色");
        if (Integer.valueOf(1).equals(r.getBuiltin())) {
            throw BizException.badRequest("内置角色不能删除");
        }
        if (roleMapper.countUsersByRoleId(id) > 0) {
            throw BizException.badRequest("该角色下仍有用户，无法删除");
        }
        roleMapper.deleteRolePermissions(id);
        roleMapper.deleteRoleDepts(id);
        roleMapper.deleteById(id);
        return ApiResponse.ok();
    }

    private void validateScope(String scope) {
        try {
            DataScope.valueOf(scope);
        } catch (IllegalArgumentException e) {
            throw BizException.badRequest("不支持的数据范围: " + scope);
        }
    }

    private void saveGrants(Long roleId, List<String> perms, List<Long> deptIds) {
        roleMapper.deleteRolePermissions(roleId);
        if (perms != null) {
            for (String p : new LinkedHashSet<>(perms)) {
                if (Permissions.ALL_CODES.contains(p)) {
                    roleMapper.insertRolePermission(roleId, p);
                }
            }
        }
        roleMapper.deleteRoleDepts(roleId);
        if (deptIds != null) {
            for (Long did : new LinkedHashSet<>(deptIds)) {
                roleMapper.insertRoleDept(roleId, did);
            }
        }
    }

    private RoleVO toVO(SysRole r) {
        return new RoleVO(
                r.getId(), r.getCode(), r.getName(), r.getDescription(),
                Integer.valueOf(1).equals(r.getBuiltin()),
                r.getDataScope(),
                roleMapper.selectDeptIdsByRoleId(r.getId()),
                roleMapper.selectPermissionsByRoleId(r.getId()),
                roleMapper.countUsersByRoleId(r.getId())
        );
    }
}
