package com.silviastudio.peoplehub.payroll.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.silviastudio.peoplehub.common.entity.BaseEntity;

import java.math.BigDecimal;
import java.time.LocalDate;

@TableName("pay_salary_profile")
public class PaySalaryProfile extends BaseEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long employeeId;
    private Long schemeId;
    private BigDecimal baseSalary;
    private BigDecimal postAllowance;
    private BigDecimal mealAllowance;
    private BigDecimal siBase;
    private BigDecimal hfBase;
    private BigDecimal specialDeduction;
    private LocalDate effectiveFrom;
    private String remark;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getEmployeeId() { return employeeId; }
    public void setEmployeeId(Long employeeId) { this.employeeId = employeeId; }
    public Long getSchemeId() { return schemeId; }
    public void setSchemeId(Long schemeId) { this.schemeId = schemeId; }
    public BigDecimal getBaseSalary() { return baseSalary; }
    public void setBaseSalary(BigDecimal baseSalary) { this.baseSalary = baseSalary; }
    public BigDecimal getPostAllowance() { return postAllowance; }
    public void setPostAllowance(BigDecimal postAllowance) { this.postAllowance = postAllowance; }
    public BigDecimal getMealAllowance() { return mealAllowance; }
    public void setMealAllowance(BigDecimal mealAllowance) { this.mealAllowance = mealAllowance; }
    public BigDecimal getSiBase() { return siBase; }
    public void setSiBase(BigDecimal siBase) { this.siBase = siBase; }
    public BigDecimal getHfBase() { return hfBase; }
    public void setHfBase(BigDecimal hfBase) { this.hfBase = hfBase; }
    public BigDecimal getSpecialDeduction() { return specialDeduction; }
    public void setSpecialDeduction(BigDecimal specialDeduction) { this.specialDeduction = specialDeduction; }
    public LocalDate getEffectiveFrom() { return effectiveFrom; }
    public void setEffectiveFrom(LocalDate effectiveFrom) { this.effectiveFrom = effectiveFrom; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
