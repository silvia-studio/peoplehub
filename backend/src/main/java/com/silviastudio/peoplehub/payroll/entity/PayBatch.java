package com.silviastudio.peoplehub.payroll.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.silviastudio.peoplehub.common.entity.BaseEntity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@TableName("pay_batch")
public class PayBatch extends BaseEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String monthKey;
    private Integer taxYear;
    private Integer taxMonth;
    private String status;
    private Integer empCount;
    private BigDecimal totalGross;
    private BigDecimal totalTax;
    private BigDecimal totalSiEmp;
    private BigDecimal totalHfEmp;
    private BigDecimal totalNet;
    private LocalDateTime lockedAt;
    private LocalDateTime paidAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getMonthKey() { return monthKey; }
    public void setMonthKey(String monthKey) { this.monthKey = monthKey; }
    public Integer getTaxYear() { return taxYear; }
    public void setTaxYear(Integer taxYear) { this.taxYear = taxYear; }
    public Integer getTaxMonth() { return taxMonth; }
    public void setTaxMonth(Integer taxMonth) { this.taxMonth = taxMonth; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Integer getEmpCount() { return empCount; }
    public void setEmpCount(Integer empCount) { this.empCount = empCount; }
    public BigDecimal getTotalGross() { return totalGross; }
    public void setTotalGross(BigDecimal totalGross) { this.totalGross = totalGross; }
    public BigDecimal getTotalTax() { return totalTax; }
    public void setTotalTax(BigDecimal totalTax) { this.totalTax = totalTax; }
    public BigDecimal getTotalSiEmp() { return totalSiEmp; }
    public void setTotalSiEmp(BigDecimal totalSiEmp) { this.totalSiEmp = totalSiEmp; }
    public BigDecimal getTotalHfEmp() { return totalHfEmp; }
    public void setTotalHfEmp(BigDecimal totalHfEmp) { this.totalHfEmp = totalHfEmp; }
    public BigDecimal getTotalNet() { return totalNet; }
    public void setTotalNet(BigDecimal totalNet) { this.totalNet = totalNet; }
    public LocalDateTime getLockedAt() { return lockedAt; }
    public void setLockedAt(LocalDateTime lockedAt) { this.lockedAt = lockedAt; }
    public LocalDateTime getPaidAt() { return paidAt; }
    public void setPaidAt(LocalDateTime paidAt) { this.paidAt = paidAt; }
}
