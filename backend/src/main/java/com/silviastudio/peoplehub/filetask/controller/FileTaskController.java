package com.silviastudio.peoplehub.filetask.controller;

import com.silviastudio.peoplehub.common.api.ApiResponse;
import com.silviastudio.peoplehub.common.exception.BizException;
import com.silviastudio.peoplehub.common.security.SecurityUtils;
import com.silviastudio.peoplehub.filetask.service.FileTaskEngine;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
@RequestMapping("/api/file-tasks")
public class FileTaskController {

    private final FileTaskEngine engine;

    public FileTaskController(FileTaskEngine engine) {
        this.engine = engine;
    }

    @GetMapping("/modules")
    public ApiResponse<List<FileTaskEngine.HandlerInfo>> modules() {
        return ApiResponse.ok(engine.listModules());
    }

    @GetMapping("/templates/{module}")
    public ResponseEntity<byte[]> template(@PathVariable String module) {
        byte[] bytes = engine.getHandler(module).buildTemplate();
        return xlsx(bytes, module.toLowerCase() + "-template.xlsx");
    }

    @PostMapping("/import")
    public ApiResponse<FileTaskEngine.TaskVO> submitImport(
            @RequestParam String module,
            @RequestParam("file") MultipartFile file) {
        if (file == null || file.isEmpty()) throw BizException.badRequest("请选择要上传的 Excel 文件");
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw BizException.badRequest("读取上传文件失败");
        }
        Long uid = SecurityUtils.currentUser().userId();
        FileTaskEngine.TaskVO task = engine.createImportTask(uid, module, file.getOriginalFilename());
        engine.runImportAsync(task.id(), uid, module, bytes);
        return ApiResponse.ok(task);
    }

    @GetMapping
    public ApiResponse<List<FileTaskEngine.TaskVO>> list() {
        return ApiResponse.ok(engine.listTasks(SecurityUtils.currentUser().userId()));
    }

    @GetMapping("/{id}")
    public ApiResponse<FileTaskEngine.TaskVO> detail(@PathVariable Long id) {
        return ApiResponse.ok(engine.getTask(id));
    }

    @GetMapping("/{id}/errors")
    public ApiResponse<List<FileTaskEngine.TaskErrorVO>> errors(@PathVariable Long id) {
        return ApiResponse.ok(engine.listErrors(id));
    }

    @GetMapping("/{id}/error-file")
    public ResponseEntity<byte[]> errorFile(@PathVariable Long id) {
        return xlsx(engine.readErrorArtifact(id), "task-" + id + "-errors.xlsx");
    }

    private ResponseEntity<byte[]> xlsx(byte[] bytes, String filename) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(filename, StandardCharsets.UTF_8).build().toString())
                .body(bytes);
    }
}
