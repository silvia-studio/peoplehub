package com.silviastudio.peoplehub.workflow.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.silviastudio.peoplehub.common.exception.BizException;
import com.silviastudio.peoplehub.common.security.LoginUser;
import com.silviastudio.peoplehub.common.security.SecurityUtils;
import com.silviastudio.peoplehub.common.util.JsonUtil;
import com.silviastudio.peoplehub.workflow.entity.WfInstance;
import com.silviastudio.peoplehub.workflow.entity.WfTask;
import com.silviastudio.peoplehub.workflow.entity.WfTemplate;
import com.silviastudio.peoplehub.workflow.mapper.WfInstanceMapper;
import com.silviastudio.peoplehub.workflow.mapper.WfTaskMapper;
import com.silviastudio.peoplehub.workflow.mapper.WfTemplateMapper;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class WorkflowService {

    private final WfTemplateMapper tplMapper;
    private final WfInstanceMapper instMapper;
    private final WfTaskMapper taskMapper;
    private final JdbcTemplate jdbc;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    public WorkflowService(WfTemplateMapper tplMapper, WfInstanceMapper instMapper,
                           WfTaskMapper taskMapper, JdbcTemplate jdbc,
                           ApplicationEventPublisher eventPublisher, Clock clock) {
        this.tplMapper = tplMapper;
        this.instMapper = instMapper;
        this.taskMapper = taskMapper;
        this.jdbc = jdbc;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
    }

    public record StepDef(
            String label,
            /** DIRECT_MANAGER | DEPT_MANAGER | ROLE | USER */
            String type,
            String roleCode,
            Long userId,
            /** 可选条件：仅当业务数值 >= minDays 时触发该节点（如请假 >= 3 天加签人事经理） */
            Double minDays
    ) {}

    public record TaskVO(Long id, Long instanceId, String templateCode, String bizType, Long bizId,
                         String title, String applicantName, Integer stepIndex, String stepName,
                         Long assigneeUserId, String assigneeName, String status,
                         String comment, LocalDateTime actedAt, LocalDateTime createdAt,
                         String instanceStatus) {}

    public record InstanceVO(Long id, String templateCode, String bizType, Long bizId, String title,
                             Long applicantId, String applicantName, Integer currentStepIndex,
                             String status, Map<String, Object> payload,
                             LocalDateTime createdAt, LocalDateTime completedAt, List<WfTask> tasks) {}

    @Transactional
    public WfInstance startProcess(String templateCode, String bizType, Long bizId, String title,
                                   Long applicantEmpId, Map<String, Object> payload, double conditionValue) {
        LoginUser me = SecurityUtils.currentUser();
        WfTemplate tpl = tplMapper.selectOne(new LambdaQueryWrapper<WfTemplate>()
                .eq(WfTemplate::getCode, templateCode).eq(WfTemplate::getStatus, 1));
        if (tpl == null) {
            throw BizException.badRequest("未找到启用的审批流程模板：" + templateCode);
        }

        List<StepDef> allSteps = parseSteps(tpl.getStepsJson());
        List<StepDef> activeSteps = allSteps.stream()
                .filter(s -> s.minDays() == null || conditionValue >= s.minDays())
                .toList();
        if (activeSteps.isEmpty()) {
            throw BizException.badRequest("审批流程模板未匹配到任何审批节点");
        }

        WfInstance inst = new WfInstance();
        inst.setTemplateId(tpl.getId());
        inst.setTemplateCode(tpl.getCode());
        inst.setBizType(bizType);
        inst.setBizId(bizId);
        inst.setTitle(title);
        inst.setApplicantId(applicantEmpId);
        inst.setApplicantUserId(me.userId());
        inst.setCurrentStepIndex(0);
        inst.setStatus("PENDING");
        inst.setPayloadJson(JsonUtil.toJson(payload));
        instMapper.insert(inst);

        LocalDateTime now = LocalDateTime.now(clock);
        for (int i = 0; i < activeSteps.size(); i++) {
            StepDef sd = activeSteps.get(i);
            Long assigneeUid = resolveAssignee(sd, applicantEmpId);
            WfTask t = new WfTask();
            t.setInstanceId(inst.getId());
            t.setStepIndex(i);
            t.setStepName(sd.label());
            t.setAssigneeUserId(assigneeUid);
            t.setAssigneeName(userDisplayName(assigneeUid));
            t.setStatus(i == 0 ? "PENDING" : "WAITING");
            t.setCreatedAt(now);
            taskMapper.insert(t);
        }
        return inst;
    }

    @Transactional
    public WfInstance actOnTask(Long taskId, String action, String comment, Long transferToUserId) {
        LoginUser me = SecurityUtils.currentUser();
        WfTask task = taskMapper.selectById(taskId);
        if (task == null) throw BizException.notFound("审批任务");
        if (!"PENDING".equals(task.getStatus())) {
            throw BizException.badRequest("该任务已处理");
        }
        if (!me.superAdmin() && !me.userId().equals(task.getAssigneeUserId())) {
            throw BizException.forbidden("只能处理分配给自己的审批任务");
        }

        WfInstance inst = instMapper.selectById(task.getInstanceId());
        if (inst == null || !"PENDING".equals(inst.getStatus())) {
            throw BizException.badRequest("审批单已结束");
        }

        LocalDateTime now = LocalDateTime.now(clock);
        switch (action.toUpperCase()) {
            case "APPROVE" -> {
                task.setStatus("APPROVED");
                task.setComment(comment);
                task.setActedAt(now);
                taskMapper.updateById(task);

                // 寻找下一步 WAITING 任务
                WfTask next = taskMapper.selectOne(new LambdaQueryWrapper<WfTask>()
                        .eq(WfTask::getInstanceId, inst.getId())
                        .eq(WfTask::getStatus, "WAITING")
                        .orderByAsc(WfTask::getStepIndex)
                        .last("LIMIT 1"));
                if (next != null) {
                    next.setStatus("PENDING");
                    taskMapper.updateById(next);
                    inst.setCurrentStepIndex(next.getStepIndex());
                    instMapper.updateById(inst);
                } else {
                    inst.setStatus("APPROVED");
                    inst.setCompletedAt(now);
                    instMapper.updateById(inst);
                    eventPublisher.publishEvent(new WorkflowCompletedEvent(
                            inst.getId(), inst.getBizType(), inst.getBizId(), "APPROVED"));
                }
            }
            case "REJECT" -> {
                task.setStatus("REJECTED");
                task.setComment(comment);
                task.setActedAt(now);
                taskMapper.updateById(task);
                cancelWaitingTasks(inst.getId(), "SKIPPED");
                inst.setStatus("REJECTED");
                inst.setCompletedAt(now);
                instMapper.updateById(inst);
                eventPublisher.publishEvent(new WorkflowCompletedEvent(
                        inst.getId(), inst.getBizType(), inst.getBizId(), "REJECTED"));
            }
            case "TRANSFER" -> {
                if (transferToUserId == null) throw BizException.badRequest("请选择转交人");
                task.setStatus("TRANSFERRED");
                task.setComment(comment == null ? "转交处理" : comment);
                task.setActedAt(now);
                taskMapper.updateById(task);

                WfTask nt = new WfTask();
                nt.setInstanceId(inst.getId());
                nt.setStepIndex(task.getStepIndex());
                nt.setStepName(task.getStepName() + "（转交）");
                nt.setAssigneeUserId(transferToUserId);
                nt.setAssigneeName(userDisplayName(transferToUserId));
                nt.setStatus("PENDING");
                nt.setCreatedAt(now);
                taskMapper.insert(nt);
            }
            default -> throw BizException.badRequest("不支持的审批操作: " + action);
        }
        return instMapper.selectById(inst.getId());
    }

    @Transactional
    public WfInstance withdraw(Long instanceId) {
        LoginUser me = SecurityUtils.currentUser();
        WfInstance inst = instMapper.selectById(instanceId);
        if (inst == null) throw BizException.notFound("审批单");
        if (!"PENDING".equals(inst.getStatus())) {
            throw BizException.badRequest("仅审批中的单据可撤回");
        }
        if (!me.superAdmin() && !me.userId().equals(inst.getApplicantUserId())) {
            throw BizException.forbidden("仅发起人可撤回");
        }
        List<WfTask> tasks = taskMapper.selectList(new LambdaQueryWrapper<WfTask>()
                .eq(WfTask::getInstanceId, instanceId)
                .in(WfTask::getStatus, List.of("PENDING", "WAITING")));
        for (WfTask t : tasks) {
            t.setStatus("WITHDRAWN");
            t.setActedAt(LocalDateTime.now(clock));
            taskMapper.updateById(t);
        }
        inst.setStatus("WITHDRAWN");
        inst.setCompletedAt(LocalDateTime.now(clock));
        instMapper.updateById(inst);
        eventPublisher.publishEvent(new WorkflowCompletedEvent(
                inst.getId(), inst.getBizType(), inst.getBizId(), "WITHDRAWN"));
        return inst;
    }

    public List<TaskVO> listMyTasks(String mode) {
        LoginUser me = SecurityUtils.currentUser();
        LambdaQueryWrapper<WfTask> qw = new LambdaQueryWrapper<>();
        if ("done".equalsIgnoreCase(mode)) {
            if (!me.superAdmin()) qw.eq(WfTask::getAssigneeUserId, me.userId());
            qw.in(WfTask::getStatus, List.of("APPROVED", "REJECTED", "TRANSFERRED"));
            qw.orderByDesc(WfTask::getActedAt);
        } else {
            if (!me.superAdmin()) qw.eq(WfTask::getAssigneeUserId, me.userId());
            qw.eq(WfTask::getStatus, "PENDING");
            qw.orderByDesc(WfTask::getId);
        }
        List<WfTask> tasks = taskMapper.selectList(qw);
        return tasks.stream().map(this::toTaskVO).toList();
    }

    public List<InstanceVO> listMyInstances() {
        LoginUser me = SecurityUtils.currentUser();
        LambdaQueryWrapper<WfInstance> qw = new LambdaQueryWrapper<>();
        if (!me.superAdmin()) qw.eq(WfInstance::getApplicantUserId, me.userId());
        qw.orderByDesc(WfInstance::getId);
        return instMapper.selectList(qw).stream().map(this::toInstanceVO).toList();
    }

    public InstanceVO getInstanceDetail(Long id) {
        WfInstance inst = instMapper.selectById(id);
        if (inst == null) throw BizException.notFound("审批单");
        return toInstanceVO(inst);
    }

    private void cancelWaitingTasks(Long instanceId, String status) {
        List<WfTask> waiting = taskMapper.selectList(new LambdaQueryWrapper<WfTask>()
                .eq(WfTask::getInstanceId, instanceId).eq(WfTask::getStatus, "WAITING"));
        for (WfTask w : waiting) {
            w.setStatus(status);
            taskMapper.updateById(w);
        }
    }

    private Long resolveAssignee(StepDef step, Long applicantEmpId) {
        Long uid = null;
        if ("USER".equals(step.type()) && step.userId() != null) {
            uid = step.userId();
        } else if ("DIRECT_MANAGER".equals(step.type()) && applicantEmpId != null) {
            List<Long> mgr = jdbc.queryForList(
                    "SELECT u.id FROM hr_employee e JOIN sys_user u ON e.manager_id = u.employee_id " +
                    "WHERE e.id = ? AND u.status = 1 LIMIT 1", Long.class, applicantEmpId);
            if (!mgr.isEmpty()) uid = mgr.get(0);
        } else if ("DEPT_MANAGER".equals(step.type()) && applicantEmpId != null) {
            List<Long> mgr = jdbc.queryForList(
                    "SELECT u.id FROM hr_employee e JOIN org_department d ON e.dept_id = d.id " +
                    "JOIN sys_user u ON d.manager_id = u.employee_id " +
                    "WHERE e.id = ? AND u.status = 1 LIMIT 1", Long.class, applicantEmpId);
            if (!mgr.isEmpty()) uid = mgr.get(0);
        } else if ("ROLE".equals(step.type()) && step.roleCode() != null) {
            List<Long> users = jdbc.queryForList(
                    "SELECT u.id FROM sys_user u JOIN sys_user_role ur ON u.id = ur.user_id " +
                    "JOIN sys_role r ON ur.role_id = r.id WHERE r.code = ? AND u.status = 1 ORDER BY u.id LIMIT 1",
                    Long.class, step.roleCode());
            if (!users.isEmpty()) uid = users.get(0);
        }
        if (uid == null) {
            // 兜底：若组织关系未绑定账号，转给管理员处理，避免流程卡死
            List<Long> admin = jdbc.queryForList(
                    "SELECT id FROM sys_user WHERE username = 'admin' LIMIT 1", Long.class);
            uid = admin.isEmpty() ? 1L : admin.get(0);
        }
        return uid;
    }

    private String userDisplayName(Long userId) {
        List<String> names = jdbc.queryForList(
                "SELECT display_name FROM sys_user WHERE id = ?", String.class, userId);
        return names.isEmpty() ? "用户#" + userId : names.get(0);
    }

    private TaskVO toTaskVO(WfTask t) {
        WfInstance inst = instMapper.selectById(t.getInstanceId());
        String applicant = inst == null ? "-" : userDisplayName(inst.getApplicantUserId());
        return new TaskVO(t.getId(), t.getInstanceId(),
                inst == null ? null : inst.getTemplateCode(),
                inst == null ? null : inst.getBizType(),
                inst == null ? null : inst.getBizId(),
                inst == null ? "-" : inst.getTitle(),
                applicant, t.getStepIndex(), t.getStepName(),
                t.getAssigneeUserId(), t.getAssigneeName(),
                t.getStatus(), t.getComment(), t.getActedAt(), t.getCreatedAt(),
                inst == null ? null : inst.getStatus());
    }

    private InstanceVO toInstanceVO(WfInstance inst) {
        List<WfTask> tasks = taskMapper.selectList(new LambdaQueryWrapper<WfTask>()
                .eq(WfTask::getInstanceId, inst.getId())
                .orderByAsc(WfTask::getStepIndex, WfTask::getId));
        return new InstanceVO(inst.getId(), inst.getTemplateCode(), inst.getBizType(), inst.getBizId(),
                inst.getTitle(), inst.getApplicantId(), userDisplayName(inst.getApplicantUserId()),
                inst.getCurrentStepIndex(), inst.getStatus(), JsonUtil.toMap(inst.getPayloadJson()),
                inst.getCreatedAt(), inst.getCompletedAt(), tasks);
    }

    public List<StepDef> parseSteps(String json) {
        if (json == null || json.isBlank()) return List.of();
        List<?> raw = JsonUtil.fromJson(json, List.class);
        if (raw == null) return List.of();
        return raw.stream().map(o -> JsonUtil.convert(o, StepDef.class)).toList();
    }
}
