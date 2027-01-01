package com.silviastudio.peoplehub.workflow.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.silviastudio.peoplehub.common.api.ApiResponse;
import com.silviastudio.peoplehub.common.audit.Audit;
import com.silviastudio.peoplehub.common.exception.BizException;
import com.silviastudio.peoplehub.common.util.JsonUtil;
import com.silviastudio.peoplehub.workflow.entity.WfInstance;
import com.silviastudio.peoplehub.workflow.entity.WfTemplate;
import com.silviastudio.peoplehub.workflow.mapper.WfTemplateMapper;
import com.silviastudio.peoplehub.workflow.service.WorkflowService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/workflow")
public class WorkflowController {

    private final WorkflowService workflowService;
    private final WfTemplateMapper tplMapper;

    public WorkflowController(WorkflowService workflowService, WfTemplateMapper tplMapper) {
        this.workflowService = workflowService;
        this.tplMapper = tplMapper;
    }

    public record TemplateVO(Long id, String code, String name, String description, Integer status,
                             List<WorkflowService.StepDef> steps) {}
    public record TemplateReq(String code, String name, String description, Integer status,
                              List<WorkflowService.StepDef> steps) {}
    public record ActionReq(String comment, Long transferToUserId) {}

    @GetMapping("/templates")
    @PreAuthorize("hasAuthority('workflow:view')")
    public ApiResponse<List<TemplateVO>> listTemplates() {
        List<WfTemplate> list = tplMapper.selectList(new LambdaQueryWrapper<WfTemplate>().orderByAsc(WfTemplate::getId));
        return ApiResponse.ok(list.stream().map(t -> new TemplateVO(
                t.getId(), t.getCode(), t.getName(), t.getDescription(), t.getStatus(),
                workflowService.parseSteps(t.getStepsJson()))).toList());
    }

    @PutMapping("/templates/{id}")
    @PreAuthorize("hasAuthority('workflow:config')")
    @Audit(module = "workflow", action = "updateTemplate")
    public ApiResponse<TemplateVO> updateTemplate(@PathVariable Long id, @RequestBody TemplateReq req) {
        WfTemplate t = tplMapper.selectById(id);
        if (t == null) throw BizException.notFound("流程模板");
        if (req.name() != null && !req.name().isBlank()) t.setName(req.name().trim());
        t.setDescription(req.description());
        if (req.status() != null) t.setStatus(req.status());
        if (req.steps() != null && !req.steps().isEmpty()) {
            t.setStepsJson(JsonUtil.toJson(req.steps()));
        }
        tplMapper.updateById(t);
        return ApiResponse.ok(new TemplateVO(t.getId(), t.getCode(), t.getName(), t.getDescription(),
                t.getStatus(), workflowService.parseSteps(t.getStepsJson())));
    }

    @GetMapping("/tasks")
    @PreAuthorize("hasAuthority('workflow:view')")
    public ApiResponse<List<WorkflowService.TaskVO>> tasks(@RequestParam(defaultValue = "todo") String mode) {
        return ApiResponse.ok(workflowService.listMyTasks(mode));
    }

    @PostMapping("/tasks/{id}/approve")
    @PreAuthorize("hasAuthority('workflow:view')")
    @Audit(module = "workflow", action = "approve")
    public ApiResponse<WfInstance> approve(@PathVariable Long id, @RequestBody(required = false) ActionReq req) {
        return ApiResponse.ok(workflowService.actOnTask(id, "APPROVE", req == null ? null : req.comment(), null));
    }

    @PostMapping("/tasks/{id}/reject")
    @PreAuthorize("hasAuthority('workflow:view')")
    @Audit(module = "workflow", action = "reject")
    public ApiResponse<WfInstance> reject(@PathVariable Long id, @RequestBody(required = false) ActionReq req) {
        return ApiResponse.ok(workflowService.actOnTask(id, "REJECT", req == null ? null : req.comment(), null));
    }

    @PostMapping("/tasks/{id}/transfer")
    @PreAuthorize("hasAuthority('workflow:view')")
    @Audit(module = "workflow", action = "transfer")
    public ApiResponse<WfInstance> transfer(@PathVariable Long id, @RequestBody ActionReq req) {
        return ApiResponse.ok(workflowService.actOnTask(id, "TRANSFER", req.comment(), req.transferToUserId()));
    }

    @GetMapping("/instances/mine")
    @PreAuthorize("hasAuthority('workflow:view')")
    public ApiResponse<List<WorkflowService.InstanceVO>> myInstances() {
        return ApiResponse.ok(workflowService.listMyInstances());
    }

    @GetMapping("/instances/{id}")
    @PreAuthorize("hasAuthority('workflow:view')")
    public ApiResponse<WorkflowService.InstanceVO> detail(@PathVariable Long id) {
        return ApiResponse.ok(workflowService.getInstanceDetail(id));
    }

    @PostMapping("/instances/{id}/withdraw")
    @PreAuthorize("hasAuthority('workflow:view')")
    @Audit(module = "workflow", action = "withdraw")
    public ApiResponse<WfInstance> withdraw(@PathVariable Long id) {
        return ApiResponse.ok(workflowService.withdraw(id));
    }
}
