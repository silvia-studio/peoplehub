package com.silviastudio.peoplehub.common.security;

import java.util.List;

/** 权限码常量与分组定义。 */
public final class Permissions {

    public static final String DASHBOARD_VIEW = "dashboard:view";

    public static final String ORG_VIEW = "org:view";
    public static final String ORG_EDIT = "org:edit";

    public static final String EMPLOYEE_VIEW = "employee:view";
    public static final String EMPLOYEE_CREATE = "employee:create";
    public static final String EMPLOYEE_EDIT = "employee:edit";
    public static final String EMPLOYEE_EXPORT = "employee:export";
    public static final String EMPLOYEE_IMPORT = "employee:import";
    public static final String EMPLOYEE_SENSITIVE = "employee:sensitive";

    public static final String CHANGE_VIEW = "change:view";
    public static final String CHANGE_CREATE = "change:create";
    public static final String CHANGE_CANCEL = "change:cancel";

    public static final String CONTRACT_VIEW = "contract:view";
    public static final String CONTRACT_EDIT = "contract:edit";

    public static final String WORKFLOW_VIEW = "workflow:view";
    public static final String WORKFLOW_CONFIG = "workflow:config";

    public static final String LEAVE_VIEW = "leave:view";
    public static final String LEAVE_APPLY = "leave:apply";
    public static final String LEAVE_MANAGE = "leave:manage";

    public static final String ATTENDANCE_VIEW = "attendance:view";
    public static final String ATTENDANCE_PUNCH = "attendance:punch";
    public static final String ATTENDANCE_MANAGE = "attendance:manage";

    public static final String PAYROLL_VIEW = "payroll:view";
    public static final String PAYROLL_CONFIG = "payroll:config";
    public static final String PAYROLL_RUN = "payroll:run";
    public static final String PAYROLL_LOCK = "payroll:lock";

    public static final String TENANT_MANAGE = "tenant:manage";
    public static final String RECRUIT_VIEW = "recruit:view";
    public static final String RECRUIT_EDIT = "recruit:edit";
    public static final String PERF_VIEW = "perf:view";
    public static final String PERF_MANAGE = "perf:manage";
    public static final String INTEGRATION_MANAGE = "integration:manage";

    public static final String SYSTEM_USER = "system:user";
    public static final String SYSTEM_ROLE = "system:role";
    public static final String SYSTEM_AUDIT = "system:audit";

    public record Item(String code, String name) {}
    public record Group(String group, List<Item> items) {}

    public static final List<Group> ALL_GROUPS = List.of(
            new Group("首页", List.of(
                    new Item(DASHBOARD_VIEW, "查看工作台")
            )),
            new Group("组织", List.of(
                    new Item(ORG_VIEW, "查看组织架构"),
                    new Item(ORG_EDIT, "维护组织架构")
            )),
            new Group("员工", List.of(
                    new Item(EMPLOYEE_VIEW, "查看员工档案"),
                    new Item(EMPLOYEE_CREATE, "办理入职"),
                    new Item(EMPLOYEE_EDIT, "编辑员工档案"),
                    new Item(EMPLOYEE_EXPORT, "导出花名册"),
                    new Item(EMPLOYEE_IMPORT, "批量导入员工"),
                    new Item(EMPLOYEE_SENSITIVE, "查看敏感字段明文")
            )),
            new Group("异动", List.of(
                    new Item(CHANGE_VIEW, "查看人事异动"),
                    new Item(CHANGE_CREATE, "发起人事异动"),
                    new Item(CHANGE_CANCEL, "撤销待生效异动")
            )),
            new Group("合同", List.of(
                    new Item(CONTRACT_VIEW, "查看劳动合同"),
                    new Item(CONTRACT_EDIT, "维护劳动合同")
            )),
            new Group("审批", List.of(
                    new Item(WORKFLOW_VIEW, "查看与处理审批"),
                    new Item(WORKFLOW_CONFIG, "配置审批流程模板")
            )),
            new Group("假期", List.of(
                    new Item(LEAVE_VIEW, "查看假期与申请"),
                    new Item(LEAVE_APPLY, "发起请假申请"),
                    new Item(LEAVE_MANAGE, "管理假期类型与额度")
            )),
            new Group("考勤", List.of(
                    new Item(ATTENDANCE_VIEW, "查看考勤与月报"),
                    new Item(ATTENDANCE_PUNCH, "打卡与申请加班"),
                    new Item(ATTENDANCE_MANAGE, "排班/重算/锁定月报")
            )),
            new Group("薪资", List.of(
                    new Item(PAYROLL_VIEW, "查看薪资批次与工资条"),
                    new Item(PAYROLL_CONFIG, "配置社保方案与薪资档案"),
                    new Item(PAYROLL_RUN, "执行月度算薪"),
                    new Item(PAYROLL_LOCK, "锁定与发放薪资")
            )),
            new Group("招聘", List.of(
                    new Item(RECRUIT_VIEW, "查看招聘看板"),
                    new Item(RECRUIT_EDIT, "管理职位与候选人")
            )),
            new Group("绩效", List.of(
                    new Item(PERF_VIEW, "查看绩效考核"),
                    new Item(PERF_MANAGE, "管理考核周期与评分")
            )),
            new Group("平台", List.of(
                    new Item(TENANT_MANAGE, "多租户管理"),
                    new Item(INTEGRATION_MANAGE, "IM 消息集成配置")
            )),
            new Group("系统", List.of(
                    new Item(SYSTEM_USER, "用户管理"),
                    new Item(SYSTEM_ROLE, "角色与权限"),
                    new Item(SYSTEM_AUDIT, "审计日志")
            ))
    );

    public static final List<String> ALL_CODES = ALL_GROUPS.stream()
            .flatMap(g -> g.items().stream())
            .map(Item::code)
            .toList();

    private Permissions() {}
}
