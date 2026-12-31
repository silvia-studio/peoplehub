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
import jakarta.validation.constraints.Size;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/org/companies")
public class CompanyController {

    private final CompanyMapper companyMapper;
    private final DepartmentMapper deptMapper;
    private final JdbcTemplate jdbc;

    public CompanyController(CompanyMapper companyMapper, DepartmentMapper deptMapper, JdbcTemplate jdbc) {
        this.companyMapper = companyMapper;
        this.deptMapper = deptMapper;
        this.jdbc = jdbc;
    }

    public record CompanyVO(Long id, String code, String name, String shortName, String creditCode,
                            String legalPerson, String address, Integer status, Integer sort, long employeeCount) {}
    public record CompanyReq(
            @NotBlank(message = "编码不能为空") @Size(max = 32) String code,
            @NotBlank(message = "名称不能为空") @Size(max = 128) String name,
            @Size(max = 64) String shortName,
            @Size(max = 32) String creditCode,
            @Size(max = 64) String legalPerson,
            @Size(max = 255) String address,
            Integer status,
            Integer sort) {}

    @GetMapping
    @PreAuthorize("hasAnyAuthority('org:view','employee:view','employee:create','change:view','contract:view','dashboard:view')")
    public ApiResponse<List<CompanyVO>> list() {
        List<Company> companies = companyMapper.selectList(
                new LambdaQueryWrapper<Company>().orderByAsc(Company::getSort, Company::getId));
        return ApiResponse.ok(companies.stream().map(this::toVO).toList());
    }

    @PostMapping
    @PreAuthorize("hasAuthority('org:edit')")
    @Audit(module = "org", action = "createCompany")
    public ApiResponse<CompanyVO> create(@Valid @RequestBody CompanyReq req) {
        String code = req.code().trim().toUpperCase();
        if (companyMapper.selectCount(new LambdaQueryWrapper<Company>().eq(Company::getCode, code)) > 0) {
            throw BizException.badRequest("法人主体编码已存在");
        }
        Company c = new Company();
        c.setCode(code);
        c.setName(req.name().trim());
        c.setShortName(req.shortName());
        c.setCreditCode(req.creditCode());
        c.setLegalPerson(req.legalPerson());
        c.setAddress(req.address());
        c.setStatus(req.status() == null ? 1 : req.status());
        c.setSort(req.sort() == null ? 0 : req.sort());
        companyMapper.insert(c);
        return ApiResponse.ok(toVO(c));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('org:edit')")
    @Audit(module = "org", action = "updateCompany")
    public ApiResponse<CompanyVO> update(@PathVariable Long id, @Valid @RequestBody CompanyReq req) {
        Company c = companyMapper.selectById(id);
        if (c == null) throw BizException.notFound("法人主体");
        String code = req.code().trim().toUpperCase();
        if (companyMapper.selectCount(new LambdaQueryWrapper<Company>()
                .eq(Company::getCode, code).ne(Company::getId, id)) > 0) {
            throw BizException.badRequest("法人主体编码已存在");
        }
        c.setCode(code);
        c.setName(req.name().trim());
        c.setShortName(req.shortName());
        c.setCreditCode(req.creditCode());
        c.setLegalPerson(req.legalPerson());
        c.setAddress(req.address());
        if (req.status() != null) c.setStatus(req.status());
        if (req.sort() != null) c.setSort(req.sort());
        companyMapper.updateById(c);
        return ApiResponse.ok(toVO(c));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('org:edit')")
    @Audit(module = "org", action = "deleteCompany")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        if (companyMapper.selectById(id) == null) throw BizException.notFound("法人主体");
        if (deptMapper.selectCount(new LambdaQueryWrapper<Department>().eq(Department::getCompanyId, id)) > 0) {
            throw BizException.badRequest("该法人主体下仍有部门，无法删除");
        }
        Long empCount = jdbc.queryForObject(
                "SELECT COUNT(1) FROM hr_employee WHERE company_id = ?", Long.class, id);
        if (empCount != null && empCount > 0) {
            throw BizException.badRequest("该法人主体下仍有员工，无法删除");
        }
        companyMapper.deleteById(id);
        return ApiResponse.ok();
    }

    private CompanyVO toVO(Company c) {
        Long cnt = jdbc.queryForObject(
                "SELECT COUNT(1) FROM hr_employee WHERE company_id = ? AND status IN ('PENDING','PROBATION','REGULAR')",
                Long.class, c.getId());
        return new CompanyVO(c.getId(), c.getCode(), c.getName(), c.getShortName(), c.getCreditCode(),
                c.getLegalPerson(), c.getAddress(), c.getStatus(), c.getSort(), cnt == null ? 0L : cnt);
    }
}
