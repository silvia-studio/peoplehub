package com.silviastudio.peoplehub.workflow.service;

/** 审批流终态事件：供请假/加班等业务模块解耦监听。 */
public record WorkflowCompletedEvent(
        Long instanceId,
        String bizType,
        Long bizId,
        String status
) {}
