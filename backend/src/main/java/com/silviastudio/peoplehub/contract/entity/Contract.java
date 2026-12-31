package com.silviastudio.peoplehub.contract.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.silviastudio.peoplehub.common.entity.BaseEntity;

import java.time.LocalDate;

@TableName("hr_contract")
public class Contract extends BaseEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long employeeId;
    private Long companyId;
    private String contractNo;
    private String type;
    private String status;
    private LocalDate startDate;
    private LocalDate endDate;
    private LocalDate signDate;
    private Integer signSeq;
    private Long previousId;
    private LocalDate terminateDate;
    private String terminateReason;
    private String remark;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getEmployeeId() { return employeeId; }
    public void setEmployeeId(Long employeeId) { this.employeeId = employeeId; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getContractNo() { return contractNo; }
    public void setContractNo(String contractNo) { this.contractNo = contractNo; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }
    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }
    public LocalDate getSignDate() { return signDate; }
    public void setSignDate(LocalDate signDate) { this.signDate = signDate; }
    public Integer getSignSeq() { return signSeq; }
    public void setSignSeq(Integer signSeq) { this.signSeq = signSeq; }
    public Long getPreviousId() { return previousId; }
    public void setPreviousId(Long previousId) { this.previousId = previousId; }
    public LocalDate getTerminateDate() { return terminateDate; }
    public void setTerminateDate(LocalDate terminateDate) { this.terminateDate = terminateDate; }
    public String getTerminateReason() { return terminateReason; }
    public void setTerminateReason(String terminateReason) { this.terminateReason = terminateReason; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
