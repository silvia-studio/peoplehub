package com.silviastudio.peoplehub.payroll.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.silviastudio.peoplehub.common.entity.BaseEntity;

import java.math.BigDecimal;

@TableName("pay_si_scheme")
public class PaySiScheme extends BaseEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String city;
    private String name;
    private BigDecimal siBaseMin;
    private BigDecimal siBaseMax;
    private BigDecimal hfBaseMin;
    private BigDecimal hfBaseMax;
    private BigDecimal pensionEmpRate;
    private BigDecimal medicalEmpRate;
    private BigDecimal medicalEmpFixed;
    private BigDecimal unempEmpRate;
    private BigDecimal hfEmpRate;
    private BigDecimal pensionCorpRate;
    private BigDecimal medicalCorpRate;
    private BigDecimal unempCorpRate;
    private BigDecimal injuryCorpRate;
    private BigDecimal hfCorpRate;
    private Integer status;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public BigDecimal getSiBaseMin() { return siBaseMin; }
    public void setSiBaseMin(BigDecimal siBaseMin) { this.siBaseMin = siBaseMin; }
    public BigDecimal getSiBaseMax() { return siBaseMax; }
    public void setSiBaseMax(BigDecimal siBaseMax) { this.siBaseMax = siBaseMax; }
    public BigDecimal getHfBaseMin() { return hfBaseMin; }
    public void setHfBaseMin(BigDecimal hfBaseMin) { this.hfBaseMin = hfBaseMin; }
    public BigDecimal getHfBaseMax() { return hfBaseMax; }
    public void setHfBaseMax(BigDecimal hfBaseMax) { this.hfBaseMax = hfBaseMax; }
    public BigDecimal getPensionEmpRate() { return pensionEmpRate; }
    public void setPensionEmpRate(BigDecimal pensionEmpRate) { this.pensionEmpRate = pensionEmpRate; }
    public BigDecimal getMedicalEmpRate() { return medicalEmpRate; }
    public void setMedicalEmpRate(BigDecimal medicalEmpRate) { this.medicalEmpRate = medicalEmpRate; }
    public BigDecimal getMedicalEmpFixed() { return medicalEmpFixed; }
    public void setMedicalEmpFixed(BigDecimal medicalEmpFixed) { this.medicalEmpFixed = medicalEmpFixed; }
    public BigDecimal getUnempEmpRate() { return unempEmpRate; }
    public void setUnempEmpRate(BigDecimal unempEmpRate) { this.unempEmpRate = unempEmpRate; }
    public BigDecimal getHfEmpRate() { return hfEmpRate; }
    public void setHfEmpRate(BigDecimal hfEmpRate) { this.hfEmpRate = hfEmpRate; }
    public BigDecimal getPensionCorpRate() { return pensionCorpRate; }
    public void setPensionCorpRate(BigDecimal pensionCorpRate) { this.pensionCorpRate = pensionCorpRate; }
    public BigDecimal getMedicalCorpRate() { return medicalCorpRate; }
    public void setMedicalCorpRate(BigDecimal medicalCorpRate) { this.medicalCorpRate = medicalCorpRate; }
    public BigDecimal getUnempCorpRate() { return unempCorpRate; }
    public void setUnempCorpRate(BigDecimal unempCorpRate) { this.unempCorpRate = unempCorpRate; }
    public BigDecimal getInjuryCorpRate() { return injuryCorpRate; }
    public void setInjuryCorpRate(BigDecimal injuryCorpRate) { this.injuryCorpRate = injuryCorpRate; }
    public BigDecimal getHfCorpRate() { return hfCorpRate; }
    public void setHfCorpRate(BigDecimal hfCorpRate) { this.hfCorpRate = hfCorpRate; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
}
