package com.silviastudio.peoplehub.employee.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.silviastudio.peoplehub.change.entity.EmployeeChange;
import com.silviastudio.peoplehub.change.mapper.EmployeeChangeMapper;
import com.silviastudio.peoplehub.common.api.PageQuery;
import com.silviastudio.peoplehub.common.api.PageResult;
import com.silviastudio.peoplehub.common.audit.AuditLogService;
import com.silviastudio.peoplehub.common.config.AppProperties;
import com.silviastudio.peoplehub.common.crypto.CryptoService;
import com.silviastudio.peoplehub.common.exception.BizException;
import com.silviastudio.peoplehub.common.mask.MaskUtil;
import com.silviastudio.peoplehub.common.mask.Sensitive;
import com.silviastudio.peoplehub.common.mask.SensitiveType;
import com.silviastudio.peoplehub.common.security.DataScopeSql;
import com.silviastudio.peoplehub.common.security.SecurityUtils;
import com.silviastudio.peoplehub.common.util.IdCardUtil;
import com.silviastudio.peoplehub.common.util.JsonUtil;
import com.silviastudio.peoplehub.common.util.OrgLookup;
import com.silviastudio.peoplehub.employee.entity.Employee;
import com.silviastudio.peoplehub.employee.entity.EmployeeAttachment;
import com.silviastudio.peoplehub.employee.entity.JobAssignment;
import com.silviastudio.peoplehub.employee.mapper.EmployeeAttachmentMapper;
import com.silviastudio.peoplehub.employee.mapper.EmployeeMapper;
import com.silviastudio.peoplehub.employee.mapper.JobAssignmentMapper;
import com.silviastudio.peoplehub.org.entity.Department;
import com.silviastudio.peoplehub.org.mapper.DepartmentMapper;
import com.silviastudio.peoplehub.system.service.SequenceService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Period;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class EmployeeService {

    private final EmployeeMapper employeeMapper;
    private final JobAssignmentMapper assignmentMapper;
    private final EmployeeChangeMapper changeMapper;
    private final EmployeeAttachmentMapper attachmentMapper;
    private final DepartmentMapper deptMapper;
    private final SequenceService sequenceService;
    private final CryptoService crypto;
    private final OrgLookup orgLookup;
    private final AuditLogService auditLogService;
    private final JdbcTemplate jdbc;
    private final Clock clock;
    private final Path storageDir;

    public EmployeeService(EmployeeMapper employeeMapper, JobAssignmentMapper assignmentMapper,
                           EmployeeChangeMapper changeMapper, EmployeeAttachmentMapper attachmentMapper,
                           DepartmentMapper deptMapper, SequenceService sequenceService,
                           CryptoService crypto, OrgLookup orgLookup, AuditLogService auditLogService,
                           JdbcTemplate jdbc, Clock clock, AppProperties props) {
        this.employeeMapper = employeeMapper;
        this.assignmentMapper = assignmentMapper;
        this.changeMapper = changeMapper;
        this.attachmentMapper = attachmentMapper;
        this.deptMapper = deptMapper;
        this.sequenceService = sequenceService;
        this.crypto = crypto;
        this.orgLookup = orgLookup;
        this.auditLogService = auditLogService;
        this.jdbc = jdbc;
        this.clock = clock;
        String dir = props.storage() == null || props.storage().dir() == null ? "./data/attachments" : props.storage().dir();
        this.storageDir = Path.of(dir).toAbsolutePath().normalize();
    }

    public record EmployeeListVO(
            Long id, String empNo, String name, String gender,
            @Sensitive(SensitiveType.MOBILE) String mobile, String workEmail,
            Long companyId, String companyName, Long deptId, String deptName,
            Long positionId, String positionName, Long gradeId, String gradeName,
            Long managerId, String managerName, String status, String employmentType,
            LocalDate hireDate, LocalDate probationEndDate, LocalDate regularDate,
            LocalDate resignDate, String workLocation) {}

    public record EducationItem(Long id, String school, String major, String degree,
                                LocalDate startDate, LocalDate endDate, Boolean fullTime) {}
    public record ExperienceItem(Long id, String company, String position,
                                 LocalDate startDate, LocalDate endDate, String leaveReason) {}
    public record ContactItem(Long id, String name, String relation, String mobile) {}
    public record AssignmentVO(Long id, String companyName, String deptName, String positionName,
                               String gradeName, String managerName, String employmentType,
                               LocalDate effectiveFrom, LocalDate effectiveTo, String changeType) {}
    public record ChangeBriefVO(Long id, Long employeeId, String empNo, String employeeName, String deptName,
                                String type, String status, LocalDate effectiveDate, String reason,
                                String summary, Map<String, Object> before, Map<String, Object> after,
                                String createdByName, LocalDateTime createdAt, LocalDateTime effectiveAt,
                                LocalDateTime cancelledAt) {}
    public record OptionVO(Long id, String empNo, String name, String deptName, String positionName, String status) {}
    public record AttachmentVO(Long id, String category, String fileName, Long size,
                               String uploadedByName, LocalDateTime createdAt) {}

    public record EmployeeDetailVO(
            Long id, String empNo, String name, String gender,
            @Sensitive(SensitiveType.MOBILE) String mobile, String workEmail,
            Long companyId, String companyName, Long deptId, String deptName,
            Long positionId, String positionName, Long gradeId, String gradeName,
            Long managerId, String managerName, String status, String employmentType,
            LocalDate hireDate, LocalDate probationEndDate, LocalDate regularDate,
            LocalDate resignDate, String workLocation,
            String idType, @Sensitive(SensitiveType.ID_NUMBER) String idNumber,
            LocalDate birthDate, Integer age, String nationality, String ethnicity,
            String maritalStatus, String politicalStatus, String highestEducation,
            String householdType, String householdAddress, String currentAddress,
            String personalEmail, String bankName,
            @Sensitive(SensitiveType.BANK_ACCOUNT) String bankAccount,
            LocalDate firstWorkDate, Double companySeniority, Integer probationMonths, String remark,
            List<EducationItem> educations, List<ExperienceItem> experiences,
            List<ContactItem> contacts, List<AssignmentVO> assignments, List<ChangeBriefVO> changes) {}

    public record OnboardReq(
            String name, String gender, String mobile, String workEmail,
            String idType, String idNumber, LocalDate birthDate,
            Long companyId, Long deptId, Long positionId, Long gradeId, Long managerId,
            String employmentType, LocalDate hireDate, Integer probationMonths,
            String workLocation, String highestEducation, String remark) {}

    public record UpdateProfileReq(
            String name, String gender, String mobile, String workEmail,
            String idType, String idNumber, LocalDate birthDate,
            String nationality, String ethnicity, String maritalStatus,
            String politicalStatus, String highestEducation, String householdType,
            String householdAddress, String currentAddress, String personalEmail,
            String bankName, String bankAccount, LocalDate firstWorkDate, String remark) {}

    public PageResult<EmployeeListVO> page(PageQuery pq, String keyword, Long companyId, Long deptId,
                                           String status, String employmentType,
                                           LocalDate hireDateFrom, LocalDate hireDateTo) {
        QueryWrapper<Employee> qw = buildFilter(keyword, companyId, deptId, status, employmentType, hireDateFrom, hireDateTo);
        qw.orderByDesc(true, "id");
        Page<Employee> page = employeeMapper.selectPage(pq.toPage(), qw);
        OrgLookup.Snapshot snap = orgLookup.load();
        return PageResult.of(page, e -> toListVO(e, snap));
    }

    public List<Employee> listForExport(String keyword, Long companyId, Long deptId,
                                        String status, String employmentType,
                                        LocalDate hireDateFrom, LocalDate hireDateTo) {
        QueryWrapper<Employee> qw = buildFilter(keyword, companyId, deptId, status, employmentType, hireDateFrom, hireDateTo);
        qw.orderByAsc(true, "emp_no");
        return employeeMapper.selectList(qw);
    }

    private QueryWrapper<Employee> buildFilter(String keyword, Long companyId, Long deptId,
                                               String status, String employmentType,
                                               LocalDate hireDateFrom, LocalDate hireDateTo) {
        QueryWrapper<Employee> qw = new QueryWrapper<>();
        DataScopeSql.applyToEmployeeWrapper(qw);
        if (keyword != null && !keyword.isBlank()) {
            String k = keyword.trim();
            String h = crypto.hash(k);
            qw.and(w -> w.like("name", k).or().like("emp_no", k).or().eq("mobile_hash", h));
        }
        if (companyId != null) qw.eq("company_id", companyId);
        if (deptId != null) {
            Department d = deptMapper.selectById(deptId);
            if (d != null) {
                String p = d.getPath().replaceAll("[^0-9/]", "");
                qw.apply("dept_id IN (SELECT id FROM org_department WHERE path LIKE '" + p + "%')");
            } else {
                qw.apply("1=0");
            }
        }
        if (status != null && !status.isBlank()) {
            List<String> sts = Arrays.stream(status.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
            if (!sts.isEmpty()) qw.in("status", sts);
        } else {
            qw.in("status", List.of("PENDING", "PROBATION", "REGULAR"));
        }
        if (employmentType != null && !employmentType.isBlank()) qw.eq("employment_type", employmentType.trim());
        if (hireDateFrom != null) qw.ge("hire_date", hireDateFrom);
        if (hireDateTo != null) qw.le("hire_date", hireDateTo);
        return qw;
    }

    public Employee getAndCheckAccess(Long id) {
        Employee e = employeeMapper.selectById(id);
        if (e == null) throw BizException.notFound("员工");
        Department d = deptMapper.selectById(e.getDeptId());
        DataScopeSql.assertCanAccessEmployee(e.getId(), e.getCompanyId(), e.getDeptId(), d == null ? null : d.getPath());
        return e;
    }

    public EmployeeDetailVO getDetail(Long id) {
        Employee e = getAndCheckAccess(id);
        OrgLookup.Snapshot snap = orgLookup.load();
        LocalDate today = LocalDate.now(clock);
        Integer age = e.getBirthDate() == null ? null : Period.between(e.getBirthDate(), today).getYears();
        Double seniority = null;
        if (e.getHireDate() != null && !e.getHireDate().isAfter(today)) {
            LocalDate end = e.getResignDate() != null ? e.getResignDate() : today;
            long days = Math.max(0, ChronoUnit.DAYS.between(e.getHireDate(), end));
            seniority = BigDecimal.valueOf(days / 365.25).setScale(1, RoundingMode.HALF_UP).doubleValue();
        }
        return new EmployeeDetailVO(
                e.getId(), e.getEmpNo(), e.getName(), e.getGender(), e.getMobile(), e.getWorkEmail(),
                e.getCompanyId(), snap.company(e.getCompanyId()),
                e.getDeptId(), snap.dept(e.getDeptId()),
                e.getPositionId(), snap.position(e.getPositionId()),
                e.getGradeId(), snap.grade(e.getGradeId()),
                e.getManagerId(), snap.empName(e.getManagerId()),
                e.getStatus(), e.getEmploymentType(),
                e.getHireDate(), e.getProbationEndDate(), e.getRegularDate(), e.getResignDate(), e.getWorkLocation(),
                e.getIdType(), e.getIdNumber(), e.getBirthDate(), age,
                e.getNationality(), e.getEthnicity(), e.getMaritalStatus(), e.getPoliticalStatus(),
                e.getHighestEducation(), e.getHouseholdType(), e.getHouseholdAddress(), e.getCurrentAddress(),
                e.getPersonalEmail(), e.getBankName(), e.getBankAccount(), e.getFirstWorkDate(),
                seniority, e.getProbationMonths(), e.getRemark(),
                loadEducations(id), loadExperiences(id), loadContacts(id),
                loadAssignments(id, snap), loadChanges(id, e, snap)
        );
    }

    @Transactional
    public EmployeeDetailVO onboard(OnboardReq req) {
        if (req.name() == null || req.name().isBlank()) throw BizException.badRequest("姓名不能为空");
        if (req.mobile() == null || req.mobile().isBlank()) throw BizException.badRequest("手机号不能为空");
        if (req.idNumber() == null || req.idNumber().isBlank()) throw BizException.badRequest("证件号码不能为空");
        if (req.companyId() == null || req.deptId() == null) throw BizException.badRequest("法人主体和部门不能为空");
        if (req.hireDate() == null) throw BizException.badRequest("入职日期不能为空");

        String idType = req.idType() == null || req.idType().isBlank() ? "ID_CARD" : req.idType();
        String idNum = req.idNumber().trim().toUpperCase();
        String gender = req.gender();
        LocalDate birthDate = req.birthDate();
        if ("ID_CARD".equals(idType)) {
            if (!IdCardUtil.isValid(idNum)) {
                throw BizException.badRequest("身份证号码格式或校验码不正确");
            }
            if (birthDate == null) birthDate = IdCardUtil.birthDate(idNum);
            if (gender == null || gender.isBlank()) gender = IdCardUtil.gender(idNum);
        }
        if (gender == null || gender.isBlank()) throw BizException.badRequest("性别不能为空");

        String mobile = req.mobile().trim();
        String idHash = crypto.hash(idNum);
        String mobileHash = crypto.hash(mobile);
        ensureUniqueActive("id_number_hash", idHash, null, "该证件号码对应的在职员工已存在");
        ensureUniqueActive("mobile_hash", mobileHash, null, "该手机号对应的在职员工已存在");

        int probMonths = req.probationMonths() == null ? 0 : Math.max(0, req.probationMonths());
        LocalDate today = LocalDate.now(clock);
        String status = req.hireDate().isAfter(today)
                ? "PENDING"
                : (probMonths > 0 ? "PROBATION" : "REGULAR");

        Employee e = new Employee();
        e.setEmpNo(sequenceService.nextEmpNo());
        e.setName(req.name().trim());
        e.setGender(gender);
        e.setMobile(mobile);
        e.setMobileHash(mobileHash);
        e.setWorkEmail(req.workEmail());
        e.setIdType(idType);
        e.setIdNumber(idNum);
        e.setIdNumberHash(idHash);
        e.setBirthDate(birthDate);
        e.setNationality("中国");
        e.setHighestEducation(req.highestEducation());
        e.setCompanyId(req.companyId());
        e.setDeptId(req.deptId());
        e.setPositionId(req.positionId());
        e.setGradeId(req.gradeId());
        e.setManagerId(req.managerId());
        e.setEmploymentType(req.employmentType() == null ? "FULL_TIME" : req.employmentType());
        e.setStatus(status);
        e.setWorkLocation(req.workLocation());
        e.setHireDate(req.hireDate());
        e.setProbationMonths(probMonths);
        e.setProbationEndDate(probMonths > 0 ? req.hireDate().plusMonths(probMonths) : null);
        if ("REGULAR".equals(status)) e.setRegularDate(req.hireDate());
        e.setRemark(req.remark());
        employeeMapper.insert(e);

        OrgLookup.Snapshot snap = orgLookup.load();
        // 创建入职异动记录
        EmployeeChange ch = new EmployeeChange();
        ch.setEmployeeId(e.getId());
        ch.setType("ONBOARD");
        ch.setStatus("PENDING".equals(status) ? "PENDING" : "EFFECTIVE");
        ch.setEffectiveDate(req.hireDate());
        ch.setReason("新员工入职");
        Map<String, Object> after = new LinkedHashMap<>();
        after.put("companyName", snap.company(e.getCompanyId()));
        after.put("deptName", snap.dept(e.getDeptId()));
        after.put("positionName", snap.position(e.getPositionId()));
        after.put("gradeName", snap.grade(e.getGradeId()));
        after.put("status", status);
        ch.setAfterJson(JsonUtil.toJson(after));
        ch.setSummary("入职 → " + nullToEmpty(snap.dept(e.getDeptId()))
                + (e.getPositionId() == null ? "" : "/" + nullToEmpty(snap.position(e.getPositionId()))));
        if ("EFFECTIVE".equals(ch.getStatus())) {
            ch.setEffectiveAt(LocalDateTime.now(clock));
        }
        changeMapper.insert(ch);

        // 创建首条任职记录
        JobAssignment ja = new JobAssignment();
        ja.setEmployeeId(e.getId());
        ja.setCompanyId(e.getCompanyId());
        ja.setDeptId(e.getDeptId());
        ja.setPositionId(e.getPositionId());
        ja.setGradeId(e.getGradeId());
        ja.setManagerId(e.getManagerId());
        ja.setEmploymentType(e.getEmploymentType());
        ja.setWorkLocation(e.getWorkLocation());
        ja.setEffectiveFrom(e.getHireDate());
        ja.setChangeId(ch.getId());
        ja.setChangeType("ONBOARD");
        ja.setCreatedAt(LocalDateTime.now(clock));
        assignmentMapper.insert(ja);

        return getDetail(e.getId());
    }

    @Transactional
    public EmployeeDetailVO updateProfile(Long id, UpdateProfileReq req) {
        Employee e = getAndCheckAccess(id);
        if (req.name() != null && !req.name().isBlank()) e.setName(req.name().trim());
        if (req.gender() != null && !req.gender().isBlank()) e.setGender(req.gender());
        if (!MaskUtil.isMaskedOrBlank(req.mobile())) {
            String m = req.mobile().trim();
            String mh = crypto.hash(m);
            ensureUniqueActive("mobile_hash", mh, id, "该手机号已被其他在职员工使用");
            e.setMobile(m);
            e.setMobileHash(mh);
        }
        if (req.workEmail() != null) e.setWorkEmail(req.workEmail());
        if (req.idType() != null && !req.idType().isBlank()) e.setIdType(req.idType());
        if (!MaskUtil.isMaskedOrBlank(req.idNumber())) {
            String idn = req.idNumber().trim().toUpperCase();
            if ("ID_CARD".equals(e.getIdType()) && !IdCardUtil.isValid(idn)) {
                throw BizException.badRequest("身份证号码格式或校验码不正确");
            }
            String ih = crypto.hash(idn);
            ensureUniqueActive("id_number_hash", ih, id, "该证件号码已被其他在职员工使用");
            e.setIdNumber(idn);
            e.setIdNumberHash(ih);
        }
        if (req.birthDate() != null) e.setBirthDate(req.birthDate());
        e.setNationality(req.nationality());
        e.setEthnicity(req.ethnicity());
        e.setMaritalStatus(req.maritalStatus());
        e.setPoliticalStatus(req.politicalStatus());
        e.setHighestEducation(req.highestEducation());
        e.setHouseholdType(req.householdType());
        e.setHouseholdAddress(req.householdAddress());
        e.setCurrentAddress(req.currentAddress());
        e.setPersonalEmail(req.personalEmail());
        e.setBankName(req.bankName());
        if (!MaskUtil.isMaskedOrBlank(req.bankAccount())) {
            e.setBankAccount(req.bankAccount().trim());
        }
        e.setFirstWorkDate(req.firstWorkDate());
        e.setRemark(req.remark());
        employeeMapper.updateById(e);
        return getDetail(id);
    }

    public String revealSensitive(Long id, String field) {
        SecurityUtils.requirePermission("employee:sensitive");
        Employee e = getAndCheckAccess(id);
        String val = switch (field) {
            case "mobile" -> e.getMobile();
            case "idNumber" -> e.getIdNumber();
            case "bankAccount" -> e.getBankAccount();
            default -> throw BizException.badRequest("不支持的敏感字段: " + field);
        };
        auditLogService.record("employee", "viewSensitive", e.getEmpNo() + ":" + field, true, null, 0);
        return val == null ? "" : val;
    }

    public List<OptionVO> options(String keyword, int limit) {
        QueryWrapper<Employee> qw = new QueryWrapper<>();
        DataScopeSql.applyToEmployeeWrapper(qw);
        qw.in("status", List.of("PENDING", "PROBATION", "REGULAR"));
        if (keyword != null && !keyword.isBlank()) {
            String k = keyword.trim();
            qw.and(w -> w.like("name", k).or().like("emp_no", k));
        }
        qw.orderByAsc("emp_no");
        qw.last("LIMIT " + Math.min(Math.max(limit, 1), 100));
        OrgLookup.Snapshot snap = orgLookup.load();
        return employeeMapper.selectList(qw).stream()
                .map(e -> new OptionVO(e.getId(), e.getEmpNo(), e.getName(),
                        snap.dept(e.getDeptId()), snap.position(e.getPositionId()), e.getStatus()))
                .toList();
    }

    @Transactional
    public void replaceEducations(Long empId, List<EducationItem> items) {
        getAndCheckAccess(empId);
        jdbc.update("DELETE FROM hr_education WHERE employee_id = ?", empId);
        if (items != null) {
            for (EducationItem it : items) {
                jdbc.update("INSERT INTO hr_education (employee_id, school, major, degree, start_date, end_date, full_time) VALUES (?,?,?,?,?,?,?)",
                        empId, it.school(), it.major(), it.degree(), it.startDate(), it.endDate(),
                        Boolean.FALSE.equals(it.fullTime()) ? 0 : 1);
            }
        }
    }

    @Transactional
    public void replaceExperiences(Long empId, List<ExperienceItem> items) {
        getAndCheckAccess(empId);
        jdbc.update("DELETE FROM hr_work_experience WHERE employee_id = ?", empId);
        if (items != null) {
            for (ExperienceItem it : items) {
                jdbc.update("INSERT INTO hr_work_experience (employee_id, company, position, start_date, end_date, leave_reason) VALUES (?,?,?,?,?,?)",
                        empId, it.company(), it.position(), it.startDate(), it.endDate(), it.leaveReason());
            }
        }
    }

    @Transactional
    public void replaceContacts(Long empId, List<ContactItem> items) {
        getAndCheckAccess(empId);
        jdbc.update("DELETE FROM hr_emergency_contact WHERE employee_id = ?", empId);
        if (items != null) {
            for (ContactItem it : items) {
                jdbc.update("INSERT INTO hr_emergency_contact (employee_id, name, relation, mobile) VALUES (?,?,?,?)",
                        empId, it.name(), it.relation(), it.mobile());
            }
        }
    }

    public List<AttachmentVO> listAttachments(Long empId) {
        getAndCheckAccess(empId);
        OrgLookup.Snapshot snap = orgLookup.load();
        return attachmentMapper.selectList(new LambdaQueryWrapper<EmployeeAttachment>()
                        .eq(EmployeeAttachment::getEmployeeId, empId)
                        .orderByDesc(EmployeeAttachment::getId))
                .stream()
                .map(a -> new AttachmentVO(a.getId(), a.getCategory(), a.getFileName(),
                        a.getSize(), snap.user(a.getCreatedBy()), a.getCreatedAt()))
                .toList();
    }

    public AttachmentVO uploadAttachment(Long empId, MultipartFile file, String category) {
        getAndCheckAccess(empId);
        if (file == null || file.isEmpty()) throw BizException.badRequest("请选择要上传的文件");
        if (file.getSize() > 10 * 1024 * 1024L) throw BizException.badRequest("文件大小不能超过 10MB");
        try {
            Files.createDirectories(storageDir);
            String orig = file.getOriginalFilename() == null ? "file" : Path.of(file.getOriginalFilename()).getFileName().toString();
            String storedName = UUID.randomUUID() + "_" + orig.replaceAll("[^a-zA-Z0-9._-]", "_");
            Path dest = storageDir.resolve(storedName);
            file.transferTo(dest);

            EmployeeAttachment att = new EmployeeAttachment();
            att.setEmployeeId(empId);
            att.setCategory(category == null || category.isBlank() ? "OTHER" : category.trim().toUpperCase());
            att.setFileName(orig);
            att.setStoragePath(storedName);
            att.setSize(file.getSize());
            att.setContentType(file.getContentType());
            att.setCreatedBy(SecurityUtils.currentUserIdOrNull());
            att.setCreatedAt(LocalDateTime.now(clock));
            attachmentMapper.insert(att);

            OrgLookup.Snapshot snap = orgLookup.load();
            return new AttachmentVO(att.getId(), att.getCategory(), att.getFileName(),
                    att.getSize(), snap.user(att.getCreatedBy()), att.getCreatedAt());
        } catch (IOException e) {
            throw new IllegalStateException("保存附件失败", e);
        }
    }

    public record DownloadFile(String fileName, String contentType, byte[] bytes) {}

    public DownloadFile downloadAttachment(Long attachmentId) {
        EmployeeAttachment att = attachmentMapper.selectById(attachmentId);
        if (att == null) throw BizException.notFound("附件");
        getAndCheckAccess(att.getEmployeeId());
        try {
            Path p = storageDir.resolve(att.getStoragePath()).normalize();
            if (!p.startsWith(storageDir) || !Files.exists(p)) {
                throw BizException.notFound("附件文件");
            }
            return new DownloadFile(att.getFileName(), att.getContentType(), Files.readAllBytes(p));
        } catch (IOException e) {
            throw new IllegalStateException("读取附件失败", e);
        }
    }

    public void deleteAttachment(Long attachmentId) {
        EmployeeAttachment att = attachmentMapper.selectById(attachmentId);
        if (att == null) throw BizException.notFound("附件");
        getAndCheckAccess(att.getEmployeeId());
        try {
            Files.deleteIfExists(storageDir.resolve(att.getStoragePath()).normalize());
        } catch (IOException ignored) {}
        attachmentMapper.deleteById(attachmentId);
    }

    private void ensureUniqueActive(String hashCol, String hashVal, Long excludeId, String message) {
        QueryWrapper<Employee> qw = new QueryWrapper<>();
        qw.eq(hashCol, hashVal).in("status", List.of("PENDING", "PROBATION", "REGULAR"));
        if (excludeId != null) qw.ne("id", excludeId);
        if (employeeMapper.selectCount(qw) > 0) {
            throw BizException.badRequest(message);
        }
    }

    private EmployeeListVO toListVO(Employee e, OrgLookup.Snapshot snap) {
        return new EmployeeListVO(
                e.getId(), e.getEmpNo(), e.getName(), e.getGender(), e.getMobile(), e.getWorkEmail(),
                e.getCompanyId(), snap.company(e.getCompanyId()),
                e.getDeptId(), snap.dept(e.getDeptId()),
                e.getPositionId(), snap.position(e.getPositionId()),
                e.getGradeId(), snap.grade(e.getGradeId()),
                e.getManagerId(), snap.empName(e.getManagerId()),
                e.getStatus(), e.getEmploymentType(),
                e.getHireDate(), e.getProbationEndDate(), e.getRegularDate(), e.getResignDate(), e.getWorkLocation()
        );
    }

    private List<EducationItem> loadEducations(Long empId) {
        return jdbc.query("SELECT * FROM hr_education WHERE employee_id = ? ORDER BY start_date DESC",
                (rs, i) -> new EducationItem(rs.getLong("id"), rs.getString("school"), rs.getString("major"),
                        rs.getString("degree"),
                        rs.getDate("start_date") == null ? null : rs.getDate("start_date").toLocalDate(),
                        rs.getDate("end_date") == null ? null : rs.getDate("end_date").toLocalDate(),
                        rs.getInt("full_time") == 1), empId);
    }

    private List<ExperienceItem> loadExperiences(Long empId) {
        return jdbc.query("SELECT * FROM hr_work_experience WHERE employee_id = ? ORDER BY start_date DESC",
                (rs, i) -> new ExperienceItem(rs.getLong("id"), rs.getString("company"), rs.getString("position"),
                        rs.getDate("start_date") == null ? null : rs.getDate("start_date").toLocalDate(),
                        rs.getDate("end_date") == null ? null : rs.getDate("end_date").toLocalDate(),
                        rs.getString("leave_reason")), empId);
    }

    private List<ContactItem> loadContacts(Long empId) {
        return jdbc.query("SELECT * FROM hr_emergency_contact WHERE employee_id = ? ORDER BY id ASC",
                (rs, i) -> new ContactItem(rs.getLong("id"), rs.getString("name"),
                        rs.getString("relation"), rs.getString("mobile")), empId);
    }

    private List<AssignmentVO> loadAssignments(Long empId, OrgLookup.Snapshot snap) {
        return assignmentMapper.selectList(new LambdaQueryWrapper<JobAssignment>()
                        .eq(JobAssignment::getEmployeeId, empId)
                        .orderByDesc(JobAssignment::getEffectiveFrom, JobAssignment::getId))
                .stream()
                .map(a -> new AssignmentVO(a.getId(), snap.company(a.getCompanyId()), snap.dept(a.getDeptId()),
                        snap.position(a.getPositionId()), snap.grade(a.getGradeId()),
                        snap.empName(a.getManagerId()), a.getEmploymentType(),
                        a.getEffectiveFrom(), a.getEffectiveTo(), a.getChangeType()))
                .toList();
    }

    private List<ChangeBriefVO> loadChanges(Long empId, Employee e, OrgLookup.Snapshot snap) {
        return changeMapper.selectList(new LambdaQueryWrapper<EmployeeChange>()
                        .eq(EmployeeChange::getEmployeeId, empId)
                        .orderByDesc(EmployeeChange::getEffectiveDate, EmployeeChange::getId))
                .stream()
                .map(c -> new ChangeBriefVO(c.getId(), empId, e.getEmpNo(), e.getName(), snap.dept(e.getDeptId()),
                        c.getType(), c.getStatus(), c.getEffectiveDate(), c.getReason(), c.getSummary(),
                        JsonUtil.toMap(c.getBeforeJson()), JsonUtil.toMap(c.getAfterJson()),
                        snap.user(c.getCreatedBy()), c.getCreatedAt(), c.getEffectiveAt(), c.getCancelledAt()))
                .toList();
    }

    private static String nullToEmpty(String s) {
        return s == null ? "" : s;
    }
}
