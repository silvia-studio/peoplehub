package com.silviastudio.peoplehub.filetask.service;

import com.silviastudio.peoplehub.filetask.spi.FileImportHandler;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Component
public class AttendancePunchImportHandler implements FileImportHandler {

    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private final JdbcTemplate jdbc;

    public AttendancePunchImportHandler(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override public String module() { return "ATTENDANCE_PUNCH"; }
    @Override public String label() { return "考勤打卡记录导入"; }

    @Override
    public byte[] buildTemplate() {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("打卡记录");
            Row h = sheet.createRow(0);
            String[] cols = {"工号*", "打卡时间*(yyyy-MM-dd HH:mm)", "类型(IN/OUT)", "备注"};
            for (int i = 0; i < cols.length; i++) {
                h.createCell(i).setCellValue(cols[i]);
                sheet.setColumnWidth(i, 22 * 256);
            }
            Row r = sheet.createRow(1);
            r.createCell(0).setCellValue("PH000001");
            r.createCell(1).setCellValue("2027-01-04 09:00");
            r.createCell(2).setCellValue("IN");
            r.createCell(3).setCellValue("批量导入示例");
            wb.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @Override
    public void importRow(int rowNo, List<String> cells) {
        String empNo = get(cells, 0);
        String timeStr = get(cells, 1);
        String type = get(cells, 2).isEmpty() ? "AUTO" : get(cells, 2).toUpperCase();
        String remark = get(cells, 3);
        if (empNo.isEmpty()) throw new IllegalArgumentException("工号不能为空");
        List<Long> ids = jdbc.queryForList("SELECT id FROM hr_employee WHERE emp_no = ?", Long.class, empNo);
        if (ids.isEmpty()) throw new IllegalArgumentException("未找到工号：" + empNo);
        LocalDateTime punchTime;
        try {
            punchTime = LocalDateTime.parse(timeStr, DT);
        } catch (Exception e) {
            throw new IllegalArgumentException("打卡时间格式须为 yyyy-MM-dd HH:mm：" + timeStr);
        }
        if (!List.of("IN", "OUT", "AUTO").contains(type)) {
            throw new IllegalArgumentException("类型须为 IN / OUT / AUTO");
        }
        jdbc.update("INSERT INTO att_punch (employee_id, punch_time, punch_type, source, remark, created_at) VALUES (?,?,?,?,?,?)",
                ids.get(0), punchTime, type, "IMPORT", remark, LocalDateTime.now());
    }

    private String get(List<String> cells, int idx) {
        return idx >= cells.size() ? "" : cells.get(idx).trim();
    }
}
