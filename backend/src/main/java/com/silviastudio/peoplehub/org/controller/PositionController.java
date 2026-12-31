package com.silviastudio.peoplehub.org.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.silviastudio.peoplehub.common.api.ApiResponse;
import com.silviastudio.peoplehub.common.audit.Audit;
import com.silviastudio.peoplehub.common.exception.BizException;
import com.silviastudio.peoplehub.org.entity.Department;
import com.silviastudio.peoplehub.org.entity.Position;
import com.silviastudio.peoplehub.org.mapper.DepartmentMapper;
import com.silviastudio.peoplehub.org.mapper.PositionMapper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/org/positions")
public class PositionController {

    private final PositionMapper mapper;
    private final DepartmentMapper deptMapper;
    private final JdbcTemplate jdbc;

    public PositionController(PositionMapper mapper, DepartmentMapper deptMapper, JdbcTemplate jdbc) {
        this.mapper = mapper;
        this.deptMapper = deptMapper;
        this.jdbc = jdbc;
    }

    public record PositionVO(Long id, String code, String name, String category, Long deptId,
                             String deptName, String description, Integer status, Integer sort) {}
    public record PositionReq(
            @NotBlank(message = "岗位编码不能为空") @Size(max = 32) String code,
            @NotBlank(message = "岗位名称不能为空") @Size(max = 64) String name,
            @NotBlank(message = "岗位序列不能为空") String category,
            Long deptId,
            @Size(max = 500) String description,
            Integer status,
            Integer sort) {}

    @GetMapping
    @PreAuthorize("hasAnyAuthority('org:view','employee:view','employee:create','change:view','change:create')")
    public ApiResponse<List<PositionVO>> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) Long deptId) {
        LambdaQueryWrapper<Position> qw = new LambdaQueryWrapper<>();
        if (keyword != null && !keyword.isBlank()) {
            String k = keyword.trim();
            qw.and(w -> w.like(Position::getCode, k).or().like(Position::getName, k));
        }
        if (category != null && !category.isBlank()) qw.eq(Position::getCategory, category.trim());
        if (deptId != null) qw.eq(Position::getDeptId, deptId);
        qw.orderByAsc(Position::getSort, Position::getId);
        Map<Long, String> deptNames = deptMapper.selectList(null).stream()
                .collect(Collectors.toMap(Department::getId, Department::getName, (a, b) -> a));
        return ApiResponse.ok(mapper.selectList(qw).stream()
                .map(p -> new PositionVO(p.getId(), p.getCode(), p.getName(), p.getCategory(),
                        p.getDeptId(), p.getDeptId() == null ? null : deptNames.get(p.getDeptId()),
                        p.getDescription(), p.getStatus(), p.getSort()))
                .toList());
    }

    @PostMapping
    @PreAuthorize("hasAuthority('org:edit')")
    @Audit(module = "org", action = "createPosition")
    public ApiResponse<Position> create(@Valid @RequestBody PositionReq req) {
        String code = req.code().trim().toUpperCase();
        if (mapper.selectCount(new LambdaQueryWrapper<Position>().eq(Position::getCode, code)) > 0) {
            throw BizException.badRequest("岗位编码已存在");
        }
        Position p = new Position();
        p.setCode(code);
        p.setName(req.name().trim());
        p.setCategory(req.category().trim().toUpperCase());
        p.setDeptId(req.deptId());
        p.setDescription(req.description());
        p.setStatus(req.status() == null ? 1 : req.status());
        p.setSort(req.sort() == null ? 0 : req.sort());
        mapper.insert(p);
        return ApiResponse.ok(p);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('org:edit')")
    @Audit(module = "org", action = "updatePosition")
    public ApiResponse<Position> update(@PathVariable Long id, @Valid @RequestBody PositionReq req) {
        Position p = mapper.selectById(id);
        if (p == null) throw BizException.notFound("岗位");
        String code = req.code().trim().toUpperCase();
        if (mapper.selectCount(new LambdaQueryWrapper<Position>()
                .eq(Position::getCode, code).ne(Position::getId, id)) > 0) {
            throw BizException.badRequest("岗位编码已存在");
        }
        p.setCode(code);
        p.setName(req.name().trim());
        p.setCategory(req.category().trim().toUpperCase());
        p.setDeptId(req.deptId());
        p.setDescription(req.description());
        if (req.status() != null) p.setStatus(req.status());
        if (req.sort() != null) p.setSort(req.sort());
        mapper.updateById(p);
        return ApiResponse.ok(p);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('org:edit')")
    @Audit(module = "org", action = "deletePosition")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        if (mapper.selectById(id) == null) throw BizException.notFound("岗位");
        Long cnt = jdbc.queryForObject("SELECT COUNT(1) FROM hr_employee WHERE position_id = ?", Long.class, id);
        if (cnt != null && cnt > 0) {
            throw BizException.badRequest("该岗位已被员工使用，无法删除");
        }
        mapper.deleteById(id);
        return ApiResponse.ok();
    }
}
