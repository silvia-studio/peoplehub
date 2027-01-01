package com.silviastudio.peoplehub.payroll.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@TableName("pay_slip")
public class PaySlip {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long batchId;
    private String monthKey;
    private Long employeeId;
    private BigDecimal baseSalary;
    private BigDecimal postAllowance;
    private BigDecimal mealAllowance;
    private BigDecimal overtimePay;
    private BigDecimal attendanceDeduction;
    private BigDecimal grossPay;
    private BigDecimal pensionEmp;
    private BigDecimal medicalEmp;
    private BigDecimal unempEmp;
    private BigDecimal siEmpTotal;
    private BigDecimal hfEmp;
    private BigDecimal siCorpTotal;
    private BigDecimal hfCorp;
    private BigDecimal specialDeduction;
    private BigDecimal cumIncome;
    private BigDecimal cumStdDeduction;
    private BigDecimal cumSiHf;
    private BigDecimal cumSpecialDeduction;
    private BigDecimal cumTaxable;
    private BigDecimal cumTax;
    private BigDecimal taxThisMonth;
    private BigDecimal netPay;
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getBatchId() { return batchId; }
    public void setBatchId(Long batchId) { this.batchId = batchId; }
    public String getMonthKey() { return monthKey; }
    public void setMonthKey(String monthKey) { this.monthKey = monthKey; }
    public Long getEmployeeId() { return employeeId; }
    public void setEmployeeId(Long employeeId) { this.employeeId = employeeId; }
    public BigDecimal getBaseSalary() { return baseSalary; }
    public void setBaseSalary(BigDecimal baseSalary) { this.baseSalary = baseSalary; }
    public BigDecimal getPostAllowance() { return postAllowance; }
    public void setPostAllowance(BigDecimal postAllowance) { this.postAllowance = postAllowance; }
    public BigDecimal getMealAllowance() { return mealAllowance; }
    public void setMealAllowance(BigDecimal mealAllowance) { this.mealAllowance = mealAllowance; }
    public BigDecimal getOvertimePay() { return overtimePay; }
    public void setOvertimePay(BigDecimal overtimePay) { this.overtimePay = overtimePay; }
    public BigDecimal getAttendanceDeduction() { return attendanceDeduction; }
    public void setAttendanceDeduction(BigDecimal attendanceDeduction) { this.attendanceDeduction = attendanceDeduction; }
    public BigDecimal getGrossPay() { return grossPay; }
    public void setGrossPay(BigDecimal grossPay) { this.grossPay = grossPay; }
    public BigDecimal getPensionEmp() { return pensionEmp; }
    public void setPensionEmp(BigDecimal pensionEmp) { this.pensionEmp = pensionEmp; }
    public BigDecimal getMedicalEmp() { return medicalEmp; }
    public void setMedicalEmp(BigDecimal medicalEmp) { this.medicalEmp = medicalEmp; }
    public BigDecimal getUnempEmp() { return unempEmp; }
    public void setUnempEmp(BigDecimal unempEmp) { this.unempEmp = unempEmp; }
    public BigDecimal getSiEmpTotal() { return siEmpTotal; }
    public void setSiEmpTotal(BigDecimal siEmpTotal) { this.siEmpTotal = siEmpTotal; }
    public BigDecimal getHfEmp() { return hfEmp; }
    public void setHfEmp(BigDecimal hfEmp) { this.hfEmp = hfEmp; }
    public BigDecimal getSiCorpTotal() { return siCorpTotal; }
    public void setSiCorpTotal(BigDecimal siCorpTotal) { this.siCorpTotal = siCorpTotal; }
    public BigDecimal getHfCorp() { return hfCorp; }
    public void setHfCorp(BigDecimal hfCorp) { this.hfCorp = hfCorp; }
    public BigDecimal getSpecialDeduction() { return specialDeduction; }
    public void setSpecialDeduction(BigDecimal specialDeduction) { this.specialDeduction = specialDeduction; }
    public BigDecimal getCumIncome() { return cumIncome; }
    public void setCumIncome(BigDecimal cumIncome) { this.cumIncome = cumIncome; }
    public BigDecimal getCumStdDeduction() { return cumStdDeduction; }
    public void setCumStdDeduction(BigDecimal cumStdDeduction) { this.cumStdDeduction = cumStdDeduction; }
    public BigDecimal getCumSiHf() { return cumSiHf; }
    public void setCumSiHf(BigDecimal cumSiHf) { this.cumSiHf = cumSiHf; }
    public BigDecimal getCumSpecialDeduction() { return cumSpecialDeduction; }
    public void setCumSpecialDeduction(BigDecimal cumSpecialDeduction) { this.cumSpecialDeduction = cumSpecialDeduction; }
    public BigDecimal getCumTaxable() { return cumTaxable; }
    public void setCumTaxable(BigDecimal cumTaxable) { this.cumTaxable = cumTaxable; }
    public BigDecimal getCumTax() { return cumTax; }
    public void setCumTax(BigDecimal cumTax) { this.cumTax = cumTax; }
    public BigDecimal getTaxThisMonth() { return taxThisMonth; }
    public void setTaxThisMonth(BigDecimal taxThisMonth) { this.taxThisMonth = taxThisMonth; }
    public BigDecimal getNetPay() { return netPay; }
    public void setNetPay(BigDecimal netPay) { this.netPay = netPay; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
