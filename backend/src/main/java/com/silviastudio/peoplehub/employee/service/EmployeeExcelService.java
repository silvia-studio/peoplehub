package com.silviastudio.peoplehub.employee.service;

import com.silviastudio.peoplehub.common.exception.BizException;
import com.silviastudio.peoplehub.common.util.IdCardUtil;
import com.silviastudio.peoplehub.employee.entity.Employee;
import com.silviastudio.peoplehub.org.entity.Company;
import com.silviastudio.peoplehub.org.entity.Department;
import com.silviastudio.peoplehub.org.entity.Grade;
import com.silviastudio.peoplehub.org.entity.Position;
import com.silviastudio.peoplehub.org.mapper.CompanyMapper;
import com.silviastudio.peoplehub.org.mapper.DepartmentMapper;
import com.silviastudio.peoplehub.org.mapper.GradeMapper;
import com.silviastudio.peoplehub.org.mapper.PositionMapper;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class EmployeeExcelService {

    private static final String[] TEMPLATE_HEADERS = {
            "姓名*", "性别*(男/女)", "手机号*", "工作邮箱", "证件号码*(18位身份证)",
            "法人主体名称*", "部门名称*", "岗位名称", "职级编码", "用工类型(全职/兼职/实习/劳务派遣/退休返聘)",
            "入职日期*(yyyy-MM-dd)", "试用期月数(0-6)", "工作地点", "最高学历"
    };

    private static final String[] EXPORT_HEADERS = {
            "工号", "姓名", "性别", "手机号", "工作邮箱", "法人主体", "部门",
            "岗位", "职级", "直属上级", "状态", "用工类型", "入职日期", "转正日期", "离职日期", "工作地点"
    };

    private final CompanyMapper companyMapper;
    private final DepartmentMapper deptMapper;
    private final PositionMapper positionMapper;
    private final GradeMapper gradeMapper;

    private final Map<String, CachedImport> cache = new ConcurrentHashMap<>();

    public record ParsedRow(
            int rowNo, String name, String gender, String mobile, String workEmail,
            String idNumber, Long companyId, Long deptId, String deptName,
            Long positionId, Long gradeId, String employmentType,
            LocalDate hireDate, int probationMonths, String workLocation, String highestEducation,
            List<String> errors) {
        public boolean valid() { return errors.isEmpty(); }
    }

    public record PreviewRow(int rowNo, String name, String empNo, String mobile, String deptName, List<String> errors) {}
    public record PreviewResult(String token, int total, int validCount, int invalidCount, List<PreviewRow> rows) {}
    private record CachedImport(Instant expiresAt, List<ParsedRow> rows) {}

    public EmployeeExcelService(CompanyMapper companyMapper, DepartmentMapper deptMapper,
                                PositionMapper positionMapper, GradeMapper gradeMapper) {
        this.companyMapper = companyMapper;
        this.deptMapper = deptMapper;
        this.positionMapper = positionMapper;
        this.gradeMapper = gradeMapper;
    }

    public byte[] buildTemplate() {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("员工导入模板");
            Row header = sheet.createRow(0);
            CellStyle style = headerStyle(wb);
            for (int i = 0; i < TEMPLATE_HEADERS.length; i++) {
                Cell c = header.createCell(i);
                c.setCellValue(TEMPLATE_HEADERS[i]);
                c.setCellStyle(style);
                sheet.setColumnWidth(i, 20 * 256);
            }
            Row sample = sheet.createRow(1);
            String sampleId = IdCardUtil.withCheckDigit("31010119950512123");
            String[] vals = {"示例张三", "男", "13900001111", "demo@example.com", sampleId,
                    "", "", "", "P5", "全职", "2027-01-04", "3", "上海", "本科"};
            for (int i = 0; i < vals.length; i++) sample.createCell(i).setCellValue(vals[i]);
            wb.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("生成模板失败", e);
        }
    }

    public byte[] exportEmployees(List<ExportRow> rows) {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("员工花名册");
            CellStyle style = headerStyle(wb);
            Row header = sheet.createRow(0);
            for (int i = 0; i < EXPORT_HEADERS.length; i++) {
                Cell c = header.createCell(i);
                c.setCellValue(EXPORT_HEADERS[i]);
                c.setCellStyle(style);
                sheet.setColumnWidth(i, 16 * 256);
            }
            for (int r = 0; r < rows.size(); r++) {
                ExportRow er = rows.get(r);
                Row row = sheet.createRow(r + 1);
                String[] cells = {er.empNo, er.name, er.gender, er.mobile, er.workEmail, er.companyName,
                        er.deptName, er.positionName, er.gradeName, er.managerName, er.status,
                        er.employmentType, er.hireDate, er.regularDate, er.resignDate, er.workLocation};
                for (int i = 0; i < cells.length; i++) {
                    row.createCell(i).setCellValue(cells[i] == null ? "" : cells[i]);
                }
            }
            wb.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("导出失败", e);
        }
    }

    public record ExportRow(String empNo, String name, String gender, String mobile, String workEmail,
                            String companyName, String deptName, String positionName, String gradeName,
                            String managerName, String status, String employmentType,
                            String hireDate, String regularDate, String resignDate, String workLocation) {}

    public PreviewResult preview(MultipartFile file) {
        if (file == null || file.isEmpty()) throw BizException.badRequest("请选择要上传的 Excel 文件");

        Map<String, Company> companies = new HashMap<>();
        for (Company c : companyMapper.selectList(null)) companies.put(c.getName(), c);
        Map<String, List<Department>> depts = new HashMap<>();
        for (Department d : deptMapper.selectList(null)) {
            depts.computeIfAbsent(d.getName(), k -> new ArrayList<>()).add(d);
        }
        Map<String, Position> positions = new HashMap<>();
        for (Position p : positionMapper.selectList(null)) positions.put(p.getName(), p);
        Map<String, Grade> grades = new HashMap<>();
        for (Grade g : gradeMapper.selectList(null)) grades.put(g.getCode().toUpperCase(), g);

        DataFormatter fmt = new DataFormatter();
        List<ParsedRow> parsed = new ArrayList<>();
        try (Workbook wb = WorkbookFactory.create(file.getInputStream())) {
            Sheet sheet = wb.getSheetAt(0);
            for (int i = 1; i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i);
                if (row == null) continue;
                String name = cell(row, 0, fmt);
                if (name.isEmpty() && cell(row, 2, fmt).isEmpty()) continue;

                List<String> errs = new ArrayList<>();
                if (name.isEmpty()) errs.add("姓名不能为空");

                String genderRaw = cell(row, 1, fmt);
                String gender = "女".equals(genderRaw) ? "FEMALE" : "男".equals(genderRaw) ? "MALE" : null;
                if (gender == null) errs.add("性别须为 男/女");

                String mobile = cell(row, 2, fmt);
                if (mobile.isEmpty()) errs.add("手机号不能为空");

                String workEmail = cell(row, 3, fmt);
                String idNumber = cell(row, 4, fmt).toUpperCase();
                if (!IdCardUtil.isValid(idNumber)) errs.add("身份证号格式或校验码不正确");

                String compName = cell(row, 5, fmt);
                Company comp = companies.get(compName);
                if (comp == null) errs.add("未找到法人主体: " + compName);

                String deptName = cell(row, 6, fmt);
                Long deptId = null;
                if (comp != null) {
                    deptId = depts.getOrDefault(deptName, List.of()).stream()
                            .filter(d -> d.getCompanyId().equals(comp.getId()))
                            .map(Department::getId).findFirst().orElse(null);
                }
                if (deptId == null) errs.add("未找到部门: " + deptName);

                String posName = cell(row, 7, fmt);
                Long posId = posName.isEmpty() ? null : Optional.ofNullable(positions.get(posName)).map(Position::getId).orElse(null);
                String gradeCode = cell(row, 8, fmt).toUpperCase();
                Long gradeId = gradeCode.isEmpty() ? null : Optional.ofNullable(grades.get(gradeCode)).map(Grade::getId).orElse(null);

                String empType = mapEmploymentType(cell(row, 9, fmt));
                LocalDate hireDate = null;
                String hireStr = cell(row, 10, fmt);
                try {
                    hireDate = LocalDate.parse(hireStr);
                } catch (DateTimeParseException e) {
                    errs.add("入职日期格式须为 yyyy-MM-dd");
                }

                int probMonths = 3;
                String probStr = cell(row, 11, fmt);
                if (!probStr.isEmpty()) {
                    try {
                        probMonths = Integer.parseInt(probStr);
                    } catch (NumberFormatException e) {
                        errs.add("试用期月数须为数字");
                    }
                }
                String workLocation = cell(row, 12, fmt);
                String highestEdu = mapEducation(cell(row, 13, fmt));

                parsed.add(new ParsedRow(i + 1, name, gender, mobile, workEmail, idNumber,
                        comp == null ? null : comp.getId(), deptId, deptName,
                        posId, gradeId, empType, hireDate, probMonths, workLocation, highestEdu, errs));
            }
        } catch (IOException e) {
            throw BizException.badRequest("无法解析 Excel 文件");
        }

        // 清理过期缓存
        Instant now = Instant.now();
        cache.entrySet().removeIf(e -> e.getValue().expiresAt().isBefore(now));

        String token = UUID.randomUUID().toString();
        cache.put(token, new CachedImport(now.plusSeconds(1800), parsed));

        List<PreviewRow> previewRows = parsed.stream()
                .map(r -> new PreviewRow(r.rowNo(), r.name(), null, r.mobile(), r.deptName(), r.errors()))
                .toList();
        int valid = (int) parsed.stream().filter(ParsedRow::valid).count();
        return new PreviewResult(token, parsed.size(), valid, parsed.size() - valid, previewRows);
    }

    public List<ParsedRow> consumeValidRows(String token) {
        CachedImport ci = cache.remove(token);
        if (ci == null || ci.expiresAt().isBefore(Instant.now())) {
            throw BizException.badRequest("导入会话已过期，请重新上传文件预览");
        }
        return ci.rows().stream().filter(ParsedRow::valid).toList();
    }

    private CellStyle headerStyle(Workbook wb) {
        CellStyle style = wb.createCellStyle();
        Font font = wb.createFont();
        font.setBold(true);
        style.setFont(font);
        style.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        return style;
    }

    private String cell(Row row, int idx, DataFormatter fmt) {
        Cell c = row.getCell(idx);
        return c == null ? "" : fmt.formatCellValue(c).trim();
    }

    private String mapEmploymentType(String raw) {
        return switch (raw) {
            case "兼职" -> "PART_TIME";
            case "实习" -> "INTERN";
            case "劳务派遣" -> "OUTSOURCED";
            case "退休返聘" -> "REHIRED_RETIREE";
            default -> "FULL_TIME";
        };
    }

    private String mapEducation(String raw) {
        return switch (raw) {
            case "初中及以下" -> "JUNIOR_HIGH";
            case "高中", "中专", "高中/中专" -> "HIGH_SCHOOL";
            case "大专" -> "ASSOCIATE";
            case "硕士" -> "MASTER";
            case "博士" -> "DOCTOR";
            default -> "BACHELOR";
        };
    }
}
