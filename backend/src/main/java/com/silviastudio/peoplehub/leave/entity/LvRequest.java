package com.silviastudio.peoplehub.leave.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.silviastudio.peoplehub.common.entity.BaseEntity;

import java.math.BigDecimal;
import java.time.LocalDate;

@TableName("lv_request")
public class LvRequest extends BaseEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long employeeId;
    private String leaveTypeCode;
    private LocalDate startDate;
    private LocalDate endDate;
    private String startHalf;
    private String endHalf;
    private BigDecimal days;
    private String reason;
    private String status;
    private Long workflowInstanceId;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getEmployeeId() { return employeeId; }
    public void setEmployeeId(Long employeeId) { this.employeeId = employeeId; }
    public String getLeaveTypeCode() { return leaveTypeCode; }
    public void setLeaveTypeCode(String leaveTypeCode) { this.leaveTypeCode = leaveTypeCode; }
    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }
    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }
    public String getStartHalf() { return startHalf; }
    public void setStartHalf(String startHalf) { this.startHalf = startHalf; }
    public String getEndHalf() { return endHalf; }
    public void setEndHalf(String endHalf) { this.endHalf = endHalf; }
    public BigDecimal getDays() { return days; }
    public void setDays(BigDecimal days) { this.days = days; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Long getWorkflowInstanceId() { return workflowInstanceId; }
    public void setWorkflowInstanceId(Long workflowInstanceId) { this.workflowInstanceId = workflowInstanceId; }
}
