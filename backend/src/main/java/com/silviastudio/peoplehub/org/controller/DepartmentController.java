package com.silviastudio.peoplehub.org.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.silviastudio.peoplehub.common.api.ApiResponse;
import com.silviastudio.peoplehub.common.audit.Audit;
import com.silviastudio.peoplehub.common.exception.BizException;
import com.silviastudio.peoplehub.org.entity.Company;
import com.silviastudio.peoplehub.org.entity.Department;
import com.silviastudio.peoplehub.org.mapper.CompanyMapper;
import com.silviastudio.peoplehub.org.mapper.DepartmentMapper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/org/departments")
public class DepartmentController {

    private final DepartmentMapper deptMapper;
    private final CompanyMapper companyMapper;
    private final JdbcTemplate jdbc;

    public DepartmentController(DepartmentMapper deptMapper, CompanyMapper companyMapper, JdbcTemplate jdbc) {
        this.deptMapper = deptMapper;
        this.companyMapper = companyMapper;
        this.jdbc = jdbc;
    }

    public record DeptNodeVO(Long id, String type, Long companyId, Long parentId, String code, String name,
                             Long managerId, String managerName, Integer headcountBudget,
                             long employeeCount, Integer status, Integer sort, List<DeptNodeVO> children) {}
    public record DeptDetailVO(Long id, Long companyId, String companyName, Long parentId, String parentName,
                               String path, String code, String name, Long managerId, String managerName,
                               Integer headcountBudget, long employeeCount, Integer status, Integer sort) {}
    public record DeptReq(
            @NotNull(message = "所属法人主体不能为空") Long companyId,
            Long parentId,
            @NotBlank(message = "部门编码不能为空") @Size(max = 32) String code,
            @NotBlank(message = "部门名称不能为空") @Size(max = 64) String name,
            Long managerId,
            Integer headcountBudget,
            Integer status,
            Integer sort) {}
    public record MoveReq(@NotNull(message = "目标上级部门不能为空") Long parentId, Integer sort) {}

    @GetMapping("/tree")
    @PreAuthorize("hasAnyAuthority('org:view','employee:view','employee:create','change:view','change:create','system:role')")
    public ApiResponse<List<DeptNodeVO>> tree(@RequestParam(required = false) Long companyId) {
        Map<Long, Long> directCounts = loadDirectCounts();
        Map<Long, String> empNames = loadManagerNames();

        LambdaQueryWrapper<Department> qw = new LambdaQueryWrapper<>();
        if (companyId != null) qw.eq(Department::getCompanyId, companyId);
        qw.orderByAsc(Department::getSort, Department::getId);
        List<Department> allDepts = deptMapper.selectList(qw);

        if (companyId != null) {
            return ApiResponse.ok(buildChildren(allDepts, 0L, directCounts, empNames));
        }
        List<Company> companies = companyMapper.selectList(
                new LambdaQueryWrapper<Company>().orderByAsc(Company::getSort, Company::getId));
        Map<Long, List<Department>> byCompany = new HashMap<>();
        for (Department d : allDepts) {
            byCompany.computeIfAbsent(d.getCompanyId(), k -> new ArrayList<>()).add(d);
        }
        List<DeptNodeVO> forest = new ArrayList<>();
        for (Company c : companies) {
            List<DeptNodeVO> children = buildChildren(
                    byCompany.getOrDefault(c.getId(), List.of()), 0L, directCounts, empNames);
            long total = children.stream().mapToLong(DeptNodeVO::employeeCount).sum();
            forest.add(new DeptNodeVO(-c.getId(), "COMPANY", c.getId(), 0L, c.getCode(), c.getName(),
                    null, null, null, total, c.getStatus(), c.getSort(), children));
        }
        return ApiResponse.ok(forest);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('org:view')")
    public ApiResponse<DeptDetailVO> get(@PathVariable Long id) {
        Department d = deptMapper.selectById(id);
        if (d == null) throw BizException.notFound("部门");
        return ApiResponse.ok(toDetail(d));
    }

    @PostMapping
    @Transactional
    @PreAuthorize("hasAuthority('org:edit')")
    @Audit(module = "org", action = "createDept")
    public ApiResponse<DeptDetailVO> create(@Valid @RequestBody DeptReq req) {
        Company c = companyMapper.selectById(req.companyId());
        if (c == null) throw BizException.notFound("法人主体");
        String code = req.code().trim().toUpperCase();
        if (deptMapper.selectCount(new LambdaQueryWrapper<Department>().eq(Department::getCode, code)) > 0) {
            throw BizException.badRequest("部门编码已存在");
        }
        long parentId = req.parentId() == null ? 0L : req.parentId();
        String parentPath = "/";
        if (parentId > 0) {
            Department parent = deptMapper.selectById(parentId);
            if (parent == null) throw BizException.notFound("上级部门");
            if (!parent.getCompanyId().equals(req.companyId())) {
                throw BizException.badRequest("上级部门必须属于同一法人主体");
            }
            parentPath = parent.getPath();
        }
        Department d = new Department();
        d.setCompanyId(req.companyId());
        d.setParentId(parentId);
        d.setPath("/");
        d.setCode(code);
        d.setName(req.name().trim());
        d.setManagerId(req.managerId());
        d.setHeadcountBudget(req.headcountBudget());
        d.setStatus(req.status() == null ? 1 : req.status());
        d.setSort(req.sort() == null ? 0 : req.sort());
        deptMapper.insert(d);
        d.setPath(parentPath + d.getId() + "/");
        deptMapper.updateById(d);
        return ApiResponse.ok(toDetail(d));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('org:edit')")
    @Audit(module = "org", action = "updateDept")
    public ApiResponse<DeptDetailVO> update(@PathVariable Long id, @Valid @RequestBody DeptReq req) {
        Department d = deptMapper.selectById(id);
        if (d == null) throw BizException.notFound("部门");
        String code = req.code().trim().toUpperCase();
        if (deptMapper.selectCount(new LambdaQueryWrapper<Department>()
                .eq(Department::getCode, code).ne(Department::getId, id)) > 0) {
            throw BizException.badRequest("部门编码已存在");
        }
        d.setCode(code);
        d.setName(req.name().trim());
        d.setManagerId(req.managerId());
        d.setHeadcountBudget(req.headcountBudget());
        if (req.status() != null) d.setStatus(req.status());
        if (req.sort() != null) d.setSort(req.sort());
        deptMapper.updateById(d);
        return ApiResponse.ok(toDetail(d));
    }

    @PutMapping("/{id}/move")
    @Transactional
    @PreAuthorize("hasAuthority('org:edit')")
    @Audit(module = "org", action = "moveDept")
    public ApiResponse<DeptDetailVO> move(@PathVariable Long id, @Valid @RequestBody MoveReq req) {
        Department d = deptMapper.selectById(id);
        if (d == null) throw BizException.notFound("部门");
        long newParentId = req.parentId();
        if (newParentId == id) {
            throw BizException.badRequest("不能将部门移动到自身下");
        }
        String newParentPath = "/";
        if (newParentId > 0) {
            Department np = deptMapper.selectById(newParentId);
            if (np == null) throw BizException.notFound("目标上级部门");
            if (!np.getCompanyId().equals(d.getCompanyId())) {
                throw BizException.badRequest("不能跨法人主体移动部门");
            }
            if (np.getPath().startsWith(d.getPath())) {
                throw BizException.badRequest("不能将部门移动到自身下级");
            }
            newParentPath = np.getPath();
        }
        String oldPath = d.getPath();
        String newPath = newParentPath + d.getId() + "/";
        d.setParentId(newParentId);
        d.setPath(newPath);
        if (req.sort() != null) d.setSort(req.sort());
        deptMapper.updateById(d);

        // 同步更新所有子部门路径
        List<Department> descendants = deptMapper.selectList(new LambdaQueryWrapper<Department>()
                .likeRight(Department::getPath, oldPath)
                .ne(Department::getId, id));
        for (Department sub : descendants) {
            sub.setPath(newPath + sub.getPath().substring(oldPath.length()));
            deptMapper.updateById(sub);
        }
        return ApiResponse.ok(toDetail(d));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('org:edit')")
    @Audit(module = "org", action = "deleteDept")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        if (deptMapper.selectById(id) == null) throw BizException.notFound("部门");
        if (deptMapper.selectCount(new LambdaQueryWrapper<Department>().eq(Department::getParentId, id)) > 0) {
            throw BizException.badRequest("存在下级部门，无法删除");
        }
        Long empCount = jdbc.queryForObject(
                "SELECT COUNT(1) FROM hr_employee WHERE dept_id = ? AND status IN ('PENDING','PROBATION','REGULAR')",
                Long.class, id);
        if (empCount != null && empCount > 0) {
            throw BizException.badRequest("该部门下仍有在职员工，无法删除");
        }
        deptMapper.deleteById(id);
        return ApiResponse.ok();
    }

    private List<DeptNodeVO> buildChildren(List<Department> all, Long parentId,
                                           Map<Long, Long> directCounts, Map<Long, String> empNames) {
        List<DeptNodeVO> result = new ArrayList<>();
        for (Department d : all) {
            if (Objects.equals(d.getParentId(), parentId)) {
                List<DeptNodeVO> children = buildChildren(all, d.getId(), directCounts, empNames);
                long count = directCounts.getOrDefault(d.getId(), 0L)
                        + children.stream().mapToLong(DeptNodeVO::employeeCount).sum();
                result.add(new DeptNodeVO(d.getId(), "DEPT", d.getCompanyId(), d.getParentId(),
                        d.getCode(), d.getName(), d.getManagerId(),
                        d.getManagerId() == null ? null : empNames.get(d.getManagerId()),
                        d.getHeadcountBudget(), count, d.getStatus(), d.getSort(), children));
            }
        }
        return result;
    }

    private DeptDetailVO toDetail(Department d) {
        Company c = companyMapper.selectById(d.getCompanyId());
        String parentName = null;
        if (d.getParentId() != null && d.getParentId() > 0) {
            Department p = deptMapper.selectById(d.getParentId());
            if (p != null) parentName = p.getName();
        }
        String managerName = null;
        if (d.getManagerId() != null) {
            List<String> names = jdbc.queryForList(
                    "SELECT name FROM hr_employee WHERE id = ?", String.class, d.getManagerId());
            if (!names.isEmpty()) managerName = names.get(0);
        }
        Long cnt = jdbc.queryForObject(
                "SELECT COUNT(1) FROM hr_employee e JOIN org_department od ON e.dept_id = od.id " +
                "WHERE od.path LIKE ? AND e.status IN ('PENDING','PROBATION','REGULAR')",
                Long.class, d.getPath() + "%");
        return new DeptDetailVO(d.getId(), d.getCompanyId(), c == null ? null : c.getName(),
                d.getParentId(), parentName, d.getPath(), d.getCode(), d.getName(),
                d.getManagerId(), managerName, d.getHeadcountBudget(), cnt == null ? 0L : cnt,
                d.getStatus(), d.getSort());
    }

    private Map<Long, Long> loadDirectCounts() {
        Map<Long, Long> map = new HashMap<>();
        jdbc.query(
                "SELECT dept_id, COUNT(1) AS cnt FROM hr_employee " +
                "WHERE status IN ('PENDING','PROBATION','REGULAR') GROUP BY dept_id",
                rs -> { map.put(rs.getLong("dept_id"), rs.getLong("cnt")); });
        return map;
    }

    private Map<Long, String> loadManagerNames() {
        Map<Long, String> map = new HashMap<>();
        jdbc.query("SELECT id, name FROM hr_employee",
                rs -> { map.put(rs.getLong("id"), rs.getString("name")); });
        return map;
    }
}
