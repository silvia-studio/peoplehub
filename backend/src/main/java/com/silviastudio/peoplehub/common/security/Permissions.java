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
