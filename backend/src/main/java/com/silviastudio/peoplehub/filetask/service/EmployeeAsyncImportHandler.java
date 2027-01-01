package com.silviastudio.peoplehub.filetask.service;

import com.silviastudio.peoplehub.common.util.IdCardUtil;
import com.silviastudio.peoplehub.employee.service.EmployeeService;
import com.silviastudio.peoplehub.filetask.spi.FileImportHandler;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;

@Component
public class EmployeeAsyncImportHandler implements FileImportHandler {

    private final EmployeeService employeeService;
    private final JdbcTemplate jdbc;

    public EmployeeAsyncImportHandler(EmployeeService employeeService, JdbcTemplate jdbc) {
        this.employeeService = employeeService;
        this.jdbc = jdbc;
    }

    @Override public String module() { return "EMPLOYEE"; }
    @Override public String label() { return "员工档案异步导入"; }

    @Override
    public byte[] buildTemplate() {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("员工导入");
            Row h = sheet.createRow(0);
            String[] cols = {"姓名*", "性别(男/女)*", "手机号*", "身份证号*", "法人主体名称*", "部门名称*", "入职日期*(yyyy-MM-dd)", "试用期月数"};
            for (int i = 0; i < cols.length; i++) {
                h.createCell(i).setCellValue(cols[i]);
                sheet.setColumnWidth(i, 20 * 256);
            }
            Row r = sheet.createRow(1);
            r.createCell(0).setCellValue("异步导入示例");
            r.createCell(1).setCellValue("男");
            r.createCell(2).setCellValue("13988887777");
            r.createCell(3).setCellValue(IdCardUtil.withCheckDigit("31010119960308123"));
            r.createCell(4).setCellValue("星河科技有限公司（上海）");
            r.createCell(5).setCellValue("后端研发部");
            r.createCell(6).setCellValue("2027-01-04");
            r.createCell(7).setCellValue("3");
            wb.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @Override
    public void importRow(int rowNo, List<String> cells) {
        String name = get(cells, 0);
        String gender = "女".equals(get(cells, 1)) ? "FEMALE" : "男".equals(get(cells, 1)) ? "MALE" : "";
        String mobile = get(cells, 2);
        String idNumber = get(cells, 3).toUpperCase();
        String compName = get(cells, 4);
        String deptName = get(cells, 5);
        String hireStr = get(cells, 6);
        int prob = get(cells, 7).isEmpty() ? 3 : Integer.parseInt(get(cells, 7));

        if (name.isEmpty()) throw new IllegalArgumentException("姓名不能为空");
        if (gender.isEmpty()) throw new IllegalArgumentException("性别须为男/女");
        if (!IdCardUtil.isValid(idNumber)) throw new IllegalArgumentException("身份证号格式或校验码不正确");

        List<Long> compIds = jdbc.queryForList("SELECT id FROM org_company WHERE name = ?", Long.class, compName);
        if (compIds.isEmpty()) throw new IllegalArgumentException("未找到法人主体：" + compName);
        List<Long> deptIds = jdbc.queryForList("SELECT id FROM org_department WHERE company_id = ? AND name = ?",
                Long.class, compIds.get(0), deptName);
        if (deptIds.isEmpty()) throw new IllegalArgumentException("未找到部门：" + deptName);

        LocalDate hireDate = LocalDate.parse(hireStr);
        employeeService.onboard(new EmployeeService.OnboardReq(
                name, gender, mobile, null, "ID_CARD", idNumber, null,
                compIds.get(0), deptIds.get(0), null, null, null,
                "FULL_TIME", hireDate, prob, "上海", "BACHELOR", "异步任务引擎导入"));
    }

    private String get(List<String> cells, int idx) {
        return idx >= cells.size() ? "" : cells.get(idx).trim();
    }
}
