package com.silviastudio.peoplehub.employee.controller;

import com.silviastudio.peoplehub.common.api.ApiResponse;
import com.silviastudio.peoplehub.common.api.PageQuery;
import com.silviastudio.peoplehub.common.api.PageResult;
import com.silviastudio.peoplehub.common.audit.Audit;
import com.silviastudio.peoplehub.common.audit.AuditLogService;
import com.silviastudio.peoplehub.common.mask.MaskUtil;
import com.silviastudio.peoplehub.common.mask.SensitiveType;
import com.silviastudio.peoplehub.common.util.OrgLookup;
import com.silviastudio.peoplehub.employee.entity.Employee;
import com.silviastudio.peoplehub.employee.service.EmployeeExcelService;
import com.silviastudio.peoplehub.employee.service.EmployeeService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class EmployeeController {

    private final EmployeeService employeeService;
    private final EmployeeExcelService excelService;
    private final OrgLookup orgLookup;
    private final AuditLogService auditLogService;

    public EmployeeController(EmployeeService employeeService, EmployeeExcelService excelService,
                              OrgLookup orgLookup, AuditLogService auditLogService) {
        this.employeeService = employeeService;
        this.excelService = excelService;
        this.orgLookup = orgLookup;
        this.auditLogService = auditLogService;
    }

    @GetMapping("/employees")
    @PreAuthorize("hasAnyAuthority('employee:view','org:view')")
    public ApiResponse<PageResult<EmployeeService.EmployeeListVO>> list(
            PageQuery pq,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) Long deptId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String employmentType,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hireDateFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hireDateTo) {
        return ApiResponse.ok(employeeService.page(pq, keyword, companyId, deptId, status, employmentType, hireDateFrom, hireDateTo));
    }

    @GetMapping("/employees/options")
    public ApiResponse<List<EmployeeService.OptionVO>> options(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "20") int limit) {
        return ApiResponse.ok(employeeService.options(keyword, limit));
    }

    @GetMapping("/employees/export")
    @PreAuthorize("hasAuthority('employee:export')")
    public ResponseEntity<byte[]> export(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) Long deptId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String employmentType,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hireDateFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hireDateTo) {
        List<Employee> list = employeeService.listForExport(keyword, companyId, deptId, status, employmentType, hireDateFrom, hireDateTo);
        OrgLookup.Snapshot snap = orgLookup.load();
        List<EmployeeExcelService.ExportRow> rows = list.stream()
                .map(e -> new EmployeeExcelService.ExportRow(
                        e.getEmpNo(), e.getName(), "FEMALE".equals(e.getGender()) ? "女" : "男",
                        MaskUtil.mask(e.getMobile(), SensitiveType.MOBILE), e.getWorkEmail(),
                        snap.company(e.getCompanyId()), snap.dept(e.getDeptId()),
                        snap.position(e.getPositionId()), snap.grade(e.getGradeId()),
                        snap.empName(e.getManagerId()), e.getStatus(), e.getEmploymentType(),
                        e.getHireDate() == null ? "" : e.getHireDate().toString(),
                        e.getRegularDate() == null ? "" : e.getRegularDate().toString(),
                        e.getResignDate() == null ? "" : e.getResignDate().toString(),
                        e.getWorkLocation()))
                .toList();
        byte[] bytes = excelService.exportEmployees(rows);
        auditLogService.record("employee", "export", "count=" + rows.size(), true, null, 0);
        return xlsxResponse(bytes, "employees.xlsx");
    }

    @GetMapping("/employees/import/template")
    @PreAuthorize("hasAuthority('employee:import')")
    public ResponseEntity<byte[]> importTemplate() {
        return xlsxResponse(excelService.buildTemplate(), "employee-import-template.xlsx");
    }

    @PostMapping("/employees/import/preview")
    @PreAuthorize("hasAuthority('employee:import')")
    public ApiResponse<EmployeeExcelService.PreviewResult> importPreview(@RequestParam("file") MultipartFile file) {
        return ApiResponse.ok(excelService.preview(file));
    }

    public record CommitReq(String token) {}

    @PostMapping("/employees/import/commit")
    @PreAuthorize("hasAuthority('employee:import')")
    @Audit(module = "employee", action = "importCommit")
    public ApiResponse<Map<String, Integer>> importCommit(@RequestBody CommitReq req) {
        List<EmployeeExcelService.ParsedRow> rows = excelService.consumeValidRows(req.token());
        int count = 0;
        for (EmployeeExcelService.ParsedRow r : rows) {
            employeeService.onboard(new EmployeeService.OnboardReq(
                    r.name(), r.gender(), r.mobile(), r.workEmail(), "ID_CARD", r.idNumber(), null,
                    r.companyId(), r.deptId(), r.positionId(), r.gradeId(), null,
                    r.employmentType(), r.hireDate(), r.probationMonths(),
                    r.workLocation(), r.highestEducation(), "Excel 批量导入"
            ));
            count++;
        }
        return ApiResponse.ok(Map.of("imported", count));
    }

    @GetMapping("/employees/{id}")
    @PreAuthorize("hasAuthority('employee:view')")
    public ApiResponse<EmployeeService.EmployeeDetailVO> detail(@PathVariable Long id) {
        return ApiResponse.ok(employeeService.getDetail(id));
    }

    @PostMapping("/employees")
    @PreAuthorize("hasAuthority('employee:create')")
    @Audit(module = "employee", action = "onboard")
    public ApiResponse<EmployeeService.EmployeeDetailVO> onboard(@RequestBody EmployeeService.OnboardReq req) {
        return ApiResponse.ok(employeeService.onboard(req));
    }

    @PutMapping("/employees/{id}")
    @PreAuthorize("hasAuthority('employee:edit')")
    @Audit(module = "employee", action = "updateProfile")
    public ApiResponse<EmployeeService.EmployeeDetailVO> update(@PathVariable Long id,
                                                                @RequestBody EmployeeService.UpdateProfileReq req) {
        return ApiResponse.ok(employeeService.updateProfile(id, req));
    }

    @GetMapping("/employees/{id}/sensitive")
    @PreAuthorize("hasAuthority('employee:sensitive')")
    public ApiResponse<String> sensitive(@PathVariable Long id, @RequestParam String field) {
        return ApiResponse.ok(employeeService.revealSensitive(id, field));
    }

    @PutMapping("/employees/{id}/educations")
    @PreAuthorize("hasAuthority('employee:edit')")
    public ApiResponse<Void> saveEducations(@PathVariable Long id,
                                            @RequestBody List<EmployeeService.EducationItem> items) {
        employeeService.replaceEducations(id, items);
        return ApiResponse.ok();
    }

    @PutMapping("/employees/{id}/experiences")
    @PreAuthorize("hasAuthority('employee:edit')")
    public ApiResponse<Void> saveExperiences(@PathVariable Long id,
                                             @RequestBody List<EmployeeService.ExperienceItem> items) {
        employeeService.replaceExperiences(id, items);
        return ApiResponse.ok();
    }

    @PutMapping("/employees/{id}/contacts")
    @PreAuthorize("hasAuthority('employee:edit')")
    public ApiResponse<Void> saveContacts(@PathVariable Long id,
                                          @RequestBody List<EmployeeService.ContactItem> items) {
        employeeService.replaceContacts(id, items);
        return ApiResponse.ok();
    }

    @GetMapping("/employees/{id}/attachments")
    @PreAuthorize("hasAuthority('employee:view')")
    public ApiResponse<List<EmployeeService.AttachmentVO>> listAttachments(@PathVariable Long id) {
        return ApiResponse.ok(employeeService.listAttachments(id));
    }

    @PostMapping("/employees/{id}/attachments")
    @PreAuthorize("hasAuthority('employee:edit')")
    public ApiResponse<EmployeeService.AttachmentVO> uploadAttachment(
            @PathVariable Long id,
            @RequestParam("file") MultipartFile file,
            @RequestParam(defaultValue = "OTHER") String category) {
        return ApiResponse.ok(employeeService.uploadAttachment(id, file, category));
    }

    @GetMapping("/attachments/{id}/download")
    @PreAuthorize("hasAuthority('employee:view')")
    public ResponseEntity<byte[]> downloadAttachment(@PathVariable Long id) {
        EmployeeService.DownloadFile f = employeeService.downloadAttachment(id);
        MediaType mt = f.contentType() == null ? MediaType.APPLICATION_OCTET_STREAM : MediaType.parseMediaType(f.contentType());
        return ResponseEntity.ok()
                .contentType(mt)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(f.fileName(), StandardCharsets.UTF_8).build().toString())
                .body(f.bytes());
    }

    @DeleteMapping("/attachments/{id}")
    @PreAuthorize("hasAuthority('employee:edit')")
    public ApiResponse<Void> deleteAttachment(@PathVariable Long id) {
        employeeService.deleteAttachment(id);
        return ApiResponse.ok();
    }

    private ResponseEntity<byte[]> xlsxResponse(byte[] bytes, String filename) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(filename, StandardCharsets.UTF_8).build().toString())
                .body(bytes);
    }
}
