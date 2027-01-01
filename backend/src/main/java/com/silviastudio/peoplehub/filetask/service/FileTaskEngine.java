package com.silviastudio.peoplehub.filetask.service;

import com.silviastudio.peoplehub.common.config.AppProperties;
import com.silviastudio.peoplehub.common.exception.BizException;
import com.silviastudio.peoplehub.common.sse.SseService;
import com.silviastudio.peoplehub.filetask.spi.FileImportHandler;
import com.silviastudio.peoplehub.notification.NotificationService;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.*;

/**
 * 通用异步文件任务引擎：
 * - 任务持久化 + CAS 认领（PENDING -> RUNNING）防重复执行
 * - 逐行回调业务 SPI（FileImportHandler）校验入库
 * - 失败行记录至 file_task_error 并生成可下载的错误明细 Excel
 * - 实时通过 SSE 推送进度，任务终态自动写入站内通知中心
 */
@Service
public class FileTaskEngine {

    private static final Logger log = LoggerFactory.getLogger(FileTaskEngine.class);

    private final Map<String, FileImportHandler> handlers = new LinkedHashMap<>();
    private final JdbcTemplate jdbc;
    private final SseService sseService;
    private final NotificationService notificationService;
    private final Clock clock;
    private final Path errorDir;

    public FileTaskEngine(List<FileImportHandler> handlerList, JdbcTemplate jdbc,
                          SseService sseService, NotificationService notificationService,
                          Clock clock, AppProperties props) {
        for (FileImportHandler h : handlerList) handlers.put(h.module(), h);
        this.jdbc = jdbc;
        this.sseService = sseService;
        this.notificationService = notificationService;
        this.clock = clock;
        String base = props.storage() == null || props.storage().dir() == null ? "./data/attachments" : props.storage().dir();
        this.errorDir = Path.of(base, "task-errors").toAbsolutePath().normalize();
    }

    public record HandlerInfo(String module, String label) {}
    public record TaskVO(Long id, Long userId, String module, String taskType, String status, String fileName,
                         int totalRows, int processedRows, int successRows, int failedRows,
                         String errorMessage, boolean hasErrorFile,
                         LocalDateTime startedAt, LocalDateTime finishedAt, LocalDateTime createdAt) {}
    public record TaskErrorVO(Long id, Long taskId, int rowNo, String rawData, String errorMessage) {}

    public List<HandlerInfo> listModules() {
        return handlers.values().stream().map(h -> new HandlerInfo(h.module(), h.label())).toList();
    }

    public FileImportHandler getHandler(String module) {
        FileImportHandler h = handlers.get(module.toUpperCase());
        if (h == null) throw BizException.badRequest("不支持的导入模块：" + module);
        return h;
    }

    public TaskVO createImportTask(Long userId, String module, String fileName) {
        getHandler(module);
        LocalDateTime now = LocalDateTime.now(clock);
        KeyHolder kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO file_task (user_id, module, task_type, status, file_name, created_at) VALUES (?,?, 'IMPORT', 'PENDING', ?, ?)",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, userId);
            ps.setString(2, module.toUpperCase());
            ps.setString(3, fileName);
            ps.setTimestamp(4, Timestamp.valueOf(now));
            return ps;
        }, kh);
        Long id = kh.getKey().longValue();
        TaskVO vo = getTask(id);
        sseService.emit(userId, "file-task", vo);
        return vo;
    }

    @Async("fileTaskExecutor")
    public void runImportAsync(Long taskId, Long userId, String module, byte[] bytes) {
        // CAS 认领：仅 PENDING 状态允许进入 RUNNING
        int claimed = jdbc.update(
                "UPDATE file_task SET status = 'RUNNING', started_at = ? WHERE id = ? AND status = 'PENDING'",
                Timestamp.valueOf(LocalDateTime.now(clock)), taskId);
        if (claimed == 0) return;

        FileImportHandler handler = handlers.get(module.toUpperCase());
        int total = 0, processed = 0, success = 0, failed = 0;
        List<TaskErrorVO> errorList = new ArrayList<>();

        try (Workbook wb = WorkbookFactory.create(new ByteArrayInputStream(bytes))) {
            Sheet sheet = wb.getSheetAt(0);
            DataFormatter fmt = new DataFormatter();
            List<Map.Entry<Integer, List<String>>> rows = new ArrayList<>();
            int maxCols = sheet.getRow(0) == null ? 0 : sheet.getRow(0).getLastCellNum();
            for (int i = 1; i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i);
                if (row == null) continue;
                List<String> cells = new ArrayList<>();
                boolean any = false;
                for (int c = 0; c < Math.max(maxCols, row.getLastCellNum()); c++) {
                    String v = row.getCell(c) == null ? "" : fmt.formatCellValue(row.getCell(c)).trim();
                    if (!v.isEmpty()) any = true;
                    cells.add(v);
                }
                if (any) rows.add(Map.entry(i + 1, cells));
            }
            total = rows.size();
            jdbc.update("UPDATE file_task SET total_rows = ? WHERE id = ?", total, taskId);

            for (var entry : rows) {
                int rowNo = entry.getKey();
                List<String> cells = entry.getValue();
                processed++;
                try {
                    handler.importRow(rowNo, cells);
                    success++;
                } catch (Exception ex) {
                    failed++;
                    String raw = String.join(" | ", cells);
                    String err = ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage();
                    if (raw.length() > 900) raw = raw.substring(0, 900);
                    if (err.length() > 480) err = err.substring(0, 480);
                    jdbc.update("INSERT INTO file_task_error (task_id, row_no, raw_data, error_message) VALUES (?,?,?,?)",
                            taskId, rowNo, raw, err);
                    errorList.add(new TaskErrorVO(null, taskId, rowNo, raw, err));
                }
                if (processed % 10 == 0 || processed == total) {
                    jdbc.update("UPDATE file_task SET processed_rows = ?, success_rows = ?, failed_rows = ? WHERE id = ?",
                            processed, success, failed, taskId);
                    sseService.emit(userId, "file-task", getTask(taskId));
                }
            }

            String errArtifact = null;
            if (!errorList.isEmpty()) {
                errArtifact = writeErrorWorkbook(taskId, errorList);
            }
            String finalStatus = failed == 0 ? "SUCCESS" : (success == 0 ? "FAILED" : "PARTIAL_SUCCESS");
            jdbc.update("UPDATE file_task SET status = ?, total_rows = ?, processed_rows = ?, success_rows = ?, failed_rows = ?, error_artifact_path = ?, finished_at = ? WHERE id = ?",
                    finalStatus, total, processed, success, failed, errArtifact,
                    Timestamp.valueOf(LocalDateTime.now(clock)), taskId);

            TaskVO done = getTask(taskId);
            sseService.emit(userId, "file-task", done);
            notificationService.send(userId, "FILE_TASK",
                    handler.label() + "完成（" + statusLabel(finalStatus) + "）",
                    "共 " + total + " 行：成功 " + success + " 行，失败 " + failed + " 行。",
                    "/file-tasks");
        } catch (Exception e) {
            log.error("Async file task {} failed", taskId, e);
            jdbc.update("UPDATE file_task SET status = 'FAILED', error_message = ?, finished_at = ? WHERE id = ?",
                    truncate(e.getMessage(), 480), Timestamp.valueOf(LocalDateTime.now(clock)), taskId);
            sseService.emit(userId, "file-task", getTask(taskId));
            notificationService.send(userId, "FILE_TASK",
                    handler.label() + "失败", "解析或执行异常：" + truncate(e.getMessage(), 180), "/file-tasks");
        }
    }

    public List<TaskVO> listTasks(Long userId) {
        return jdbc.query("SELECT * FROM file_task WHERE user_id = ? ORDER BY id DESC LIMIT 50",
                (rs, i) -> mapTask(rs), userId);
    }

    public TaskVO getTask(Long taskId) {
        return jdbc.queryForObject("SELECT * FROM file_task WHERE id = ?", (rs, i) -> mapTask(rs), taskId);
    }

    public List<TaskErrorVO> listErrors(Long taskId) {
        return jdbc.query("SELECT * FROM file_task_error WHERE task_id = ? ORDER BY row_no ASC LIMIT 500",
                (rs, i) -> new TaskErrorVO(rs.getLong("id"), rs.getLong("task_id"),
                        rs.getInt("row_no"), rs.getString("raw_data"), rs.getString("error_message")), taskId);
    }

    public byte[] readErrorArtifact(Long taskId) {
        String p = jdbc.queryForObject("SELECT error_artifact_path FROM file_task WHERE id = ?", String.class, taskId);
        if (p == null || p.isBlank()) throw BizException.notFound("错误明细文件");
        try {
            return Files.readAllBytes(errorDir.resolve(p).normalize());
        } catch (IOException e) {
            throw BizException.notFound("错误明细文件");
        }
    }

    private String writeErrorWorkbook(Long taskId, List<TaskErrorVO> errors) throws IOException {
        Files.createDirectories(errorDir);
        String name = "task-" + taskId + "-errors.xlsx";
        Path dest = errorDir.resolve(name);
        try (Workbook wb = new XSSFWorkbook(); FileOutputStream out = new FileOutputStream(dest.toFile())) {
            Sheet s = wb.createSheet("失败明细");
            Row h = s.createRow(0);
            h.createCell(0).setCellValue("原文件行号");
            h.createCell(1).setCellValue("原始数据");
            h.createCell(2).setCellValue("失败原因");
            for (int i = 0; i < errors.size(); i++) {
                TaskErrorVO e = errors.get(i);
                Row r = s.createRow(i + 1);
                r.createCell(0).setCellValue(e.rowNo());
                r.createCell(1).setCellValue(e.rawData());
                r.createCell(2).setCellValue(e.errorMessage());
            }
            s.setColumnWidth(1, 50 * 256);
            s.setColumnWidth(2, 40 * 256);
            wb.write(out);
        }
        return name;
    }

    private TaskVO mapTask(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new TaskVO(
                rs.getLong("id"), rs.getLong("user_id"), rs.getString("module"),
                rs.getString("task_type"), rs.getString("status"), rs.getString("file_name"),
                rs.getInt("total_rows"), rs.getInt("processed_rows"),
                rs.getInt("success_rows"), rs.getInt("failed_rows"),
                rs.getString("error_message"),
                rs.getString("error_artifact_path") != null && !rs.getString("error_artifact_path").isBlank(),
                rs.getTimestamp("started_at") == null ? null : rs.getTimestamp("started_at").toLocalDateTime(),
                rs.getTimestamp("finished_at") == null ? null : rs.getTimestamp("finished_at").toLocalDateTime(),
                rs.getTimestamp("created_at").toLocalDateTime()
        );
    }

    private String statusLabel(String s) {
        return switch (s) {
            case "SUCCESS" -> "全部成功";
            case "PARTIAL_SUCCESS" -> "部分成功";
            default -> "失败";
        };
    }

    private String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max);
    }
}
