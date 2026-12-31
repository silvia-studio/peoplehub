package com.silviastudio.peoplehub.org.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.silviastudio.peoplehub.common.api.ApiResponse;
import com.silviastudio.peoplehub.common.audit.Audit;
import com.silviastudio.peoplehub.common.exception.BizException;
import com.silviastudio.peoplehub.org.entity.Grade;
import com.silviastudio.peoplehub.org.mapper.GradeMapper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/org/grades")
public class GradeController {

    private final GradeMapper mapper;
    private final JdbcTemplate jdbc;

    public GradeController(GradeMapper mapper, JdbcTemplate jdbc) {
        this.mapper = mapper;
        this.jdbc = jdbc;
    }

    public record GradeReq(
            @NotBlank(message = "职级编码不能为空") @Size(max = 16) String code,
            @NotBlank(message = "职级名称不能为空") @Size(max = 64) String name,
            @NotBlank(message = "所属序列不能为空") String sequence,
            @NotNull(message = "等级数字不能为空") Integer level,
            Integer sort) {}

    @GetMapping
    @PreAuthorize("hasAnyAuthority('org:view','employee:view','employee:create','change:view','change:create')")
    public ApiResponse<List<Grade>> list() {
        return ApiResponse.ok(mapper.selectList(
                new LambdaQueryWrapper<Grade>().orderByAsc(Grade::getSequence, Grade::getLevel, Grade::getSort)));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('org:edit')")
    @Audit(module = "org", action = "createGrade")
    public ApiResponse<Grade> create(@Valid @RequestBody GradeReq req) {
        String code = req.code().trim().toUpperCase();
        if (mapper.selectCount(new LambdaQueryWrapper<Grade>().eq(Grade::getCode, code)) > 0) {
            throw BizException.badRequest("职级编码已存在");
        }
        Grade g = new Grade();
        g.setCode(code);
        g.setName(req.name().trim());
        g.setSequence(req.sequence().trim().toUpperCase());
        g.setLevel(req.level());
        g.setSort(req.sort() == null ? 0 : req.sort());
        mapper.insert(g);
        return ApiResponse.ok(g);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('org:edit')")
    @Audit(module = "org", action = "updateGrade")
    public ApiResponse<Grade> update(@PathVariable Long id, @Valid @RequestBody GradeReq req) {
        Grade g = mapper.selectById(id);
        if (g == null) throw BizException.notFound("职级");
        String code = req.code().trim().toUpperCase();
        if (mapper.selectCount(new LambdaQueryWrapper<Grade>()
                .eq(Grade::getCode, code).ne(Grade::getId, id)) > 0) {
            throw BizException.badRequest("职级编码已存在");
        }
        g.setCode(code);
        g.setName(req.name().trim());
        g.setSequence(req.sequence().trim().toUpperCase());
        g.setLevel(req.level());
        if (req.sort() != null) g.setSort(req.sort());
        mapper.updateById(g);
        return ApiResponse.ok(g);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('org:edit')")
    @Audit(module = "org", action = "deleteGrade")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        if (mapper.selectById(id) == null) throw BizException.notFound("职级");
        Long cnt = jdbc.queryForObject("SELECT COUNT(1) FROM hr_employee WHERE grade_id = ?", Long.class, id);
        if (cnt != null && cnt > 0) {
            throw BizException.badRequest("该职级已被员工使用，无法删除");
        }
        mapper.deleteById(id);
        return ApiResponse.ok();
    }
}
