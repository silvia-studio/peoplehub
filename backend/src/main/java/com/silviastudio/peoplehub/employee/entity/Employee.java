package com.silviastudio.peoplehub.employee.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.silviastudio.peoplehub.common.crypto.EncryptTypeHandler;
import com.silviastudio.peoplehub.common.entity.BaseEntity;

import java.time.LocalDate;

@TableName(value = "hr_employee", autoResultMap = true)
public class Employee extends BaseEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String empNo;
    private String name;
    private String gender;

    @TableField(value = "mobile_enc", typeHandler = EncryptTypeHandler.class)
    private String mobile;
    private String mobileHash;
    private String workEmail;

    private String idType;
    @TableField(value = "id_number_enc", typeHandler = EncryptTypeHandler.class)
    private String idNumber;
    private String idNumberHash;

    private LocalDate birthDate;
    private String nationality;
    private String ethnicity;
    private String maritalStatus;
    private String politicalStatus;
    private String highestEducation;
    private String householdType;
    private String householdAddress;
    private String currentAddress;
    private String personalEmail;
    private String bankName;
    @TableField(value = "bank_account_enc", typeHandler = EncryptTypeHandler.class)
    private String bankAccount;
    private LocalDate firstWorkDate;

    private Long companyId;
    private Long deptId;
    private Long positionId;
    private Long gradeId;
    private Long managerId;
    private String employmentType;
    private String status;
    private String workLocation;
    private LocalDate hireDate;
    private Integer probationMonths;
    private LocalDate probationEndDate;
    private LocalDate regularDate;
    private LocalDate resignDate;
    private String resignType;
    private String resignReason;
    private String remark;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getEmpNo() { return empNo; }
    public void setEmpNo(String empNo) { this.empNo = empNo; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getGender() { return gender; }
    public void setGender(String gender) { this.gender = gender; }
    public String getMobile() { return mobile; }
    public void setMobile(String mobile) { this.mobile = mobile; }
    public String getMobileHash() { return mobileHash; }
    public void setMobileHash(String mobileHash) { this.mobileHash = mobileHash; }
    public String getWorkEmail() { return workEmail; }
    public void setWorkEmail(String workEmail) { this.workEmail = workEmail; }
    public String getIdType() { return idType; }
    public void setIdType(String idType) { this.idType = idType; }
    public String getIdNumber() { return idNumber; }
    public void setIdNumber(String idNumber) { this.idNumber = idNumber; }
    public String getIdNumberHash() { return idNumberHash; }
    public void setIdNumberHash(String idNumberHash) { this.idNumberHash = idNumberHash; }
    public LocalDate getBirthDate() { return birthDate; }
    public void setBirthDate(LocalDate birthDate) { this.birthDate = birthDate; }
    public String getNationality() { return nationality; }
    public void setNationality(String nationality) { this.nationality = nationality; }
    public String getEthnicity() { return ethnicity; }
    public void setEthnicity(String ethnicity) { this.ethnicity = ethnicity; }
    public String getMaritalStatus() { return maritalStatus; }
    public void setMaritalStatus(String maritalStatus) { this.maritalStatus = maritalStatus; }
    public String getPoliticalStatus() { return politicalStatus; }
    public void setPoliticalStatus(String politicalStatus) { this.politicalStatus = politicalStatus; }
    public String getHighestEducation() { return highestEducation; }
    public void setHighestEducation(String highestEducation) { this.highestEducation = highestEducation; }
    public String getHouseholdType() { return householdType; }
    public void setHouseholdType(String householdType) { this.householdType = householdType; }
    public String getHouseholdAddress() { return householdAddress; }
    public void setHouseholdAddress(String householdAddress) { this.householdAddress = householdAddress; }
    public String getCurrentAddress() { return currentAddress; }
    public void setCurrentAddress(String currentAddress) { this.currentAddress = currentAddress; }
    public String getPersonalEmail() { return personalEmail; }
    public void setPersonalEmail(String personalEmail) { this.personalEmail = personalEmail; }
    public String getBankName() { return bankName; }
    public void setBankName(String bankName) { this.bankName = bankName; }
    public String getBankAccount() { return bankAccount; }
    public void setBankAccount(String bankAccount) { this.bankAccount = bankAccount; }
    public LocalDate getFirstWorkDate() { return firstWorkDate; }
    public void setFirstWorkDate(LocalDate firstWorkDate) { this.firstWorkDate = firstWorkDate; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getDeptId() { return deptId; }
    public void setDeptId(Long deptId) { this.deptId = deptId; }
    public Long getPositionId() { return positionId; }
    public void setPositionId(Long positionId) { this.positionId = positionId; }
    public Long getGradeId() { return gradeId; }
    public void setGradeId(Long gradeId) { this.gradeId = gradeId; }
    public Long getManagerId() { return managerId; }
    public void setManagerId(Long managerId) { this.managerId = managerId; }
    public String getEmploymentType() { return employmentType; }
    public void setEmploymentType(String employmentType) { this.employmentType = employmentType; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getWorkLocation() { return workLocation; }
    public void setWorkLocation(String workLocation) { this.workLocation = workLocation; }
    public LocalDate getHireDate() { return hireDate; }
    public void setHireDate(LocalDate hireDate) { this.hireDate = hireDate; }
    public Integer getProbationMonths() { return probationMonths; }
    public void setProbationMonths(Integer probationMonths) { this.probationMonths = probationMonths; }
    public LocalDate getProbationEndDate() { return probationEndDate; }
    public void setProbationEndDate(LocalDate probationEndDate) { this.probationEndDate = probationEndDate; }
    public LocalDate getRegularDate() { return regularDate; }
    public void setRegularDate(LocalDate regularDate) { this.regularDate = regularDate; }
    public LocalDate getResignDate() { return resignDate; }
    public void setResignDate(LocalDate resignDate) { this.resignDate = resignDate; }
    public String getResignType() { return resignType; }
    public void setResignType(String resignType) { this.resignType = resignType; }
    public String getResignReason() { return resignReason; }
    public void setResignReason(String resignReason) { this.resignReason = resignReason; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
