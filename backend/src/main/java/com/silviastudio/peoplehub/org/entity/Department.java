package com.silviastudio.peoplehub.org.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.silviastudio.peoplehub.common.entity.BaseEntity;

@TableName("org_department")
public class Department extends BaseEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long companyId;
    private Long parentId;
    /** 物化路径：/1/3/12/ */
    private String path;
    private String code;
    private String name;
    private Long managerId;
    private Integer headcountBudget;
    private Integer status;
    private Integer sort;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getParentId() { return parentId; }
    public void setParentId(Long parentId) { this.parentId = parentId; }
    public String getPath() { return path; }
    public void setPath(String path) { this.path = path; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public Long getManagerId() { return managerId; }
    public void setManagerId(Long managerId) { this.managerId = managerId; }
    public Integer getHeadcountBudget() { return headcountBudget; }
    public void setHeadcountBudget(Integer headcountBudget) { this.headcountBudget = headcountBudget; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
    public Integer getSort() { return sort; }
    public void setSort(Integer sort) { this.sort = sort; }
}
