import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { tokenStorage } from '@/utils/token'
import AppLayout from '@/layouts/AppLayout.vue'

const routes: RouteRecordRaw[] = [
  { path: '/login', name: 'Login', component: () => import('@/views/login/LoginView.vue'), meta: { public: true, title: '登录' } },
  {
    path: '/',
    component: AppLayout,
    redirect: '/dashboard',
    children: [
      { path: 'dashboard', name: 'Dashboard', component: () => import('@/views/dashboard/DashboardView.vue'), meta: { title: '工作台', perm: 'dashboard:view' } },
      { path: 'org', name: 'Org', component: () => import('@/views/org/OrgView.vue'), meta: { title: '组织架构', perm: 'org:view' } },
      { path: 'employees', name: 'Employees', component: () => import('@/views/employee/EmployeeListView.vue'), meta: { title: '员工花名册', perm: 'employee:view' } },
      { path: 'employees/:id', name: 'EmployeeDetail', component: () => import('@/views/employee/EmployeeDetailView.vue'), meta: { title: '员工详情', perm: 'employee:view' } },
      { path: 'changes', name: 'Changes', component: () => import('@/views/change/ChangeListView.vue'), meta: { title: '人事异动', perm: 'change:view' } },
      { path: 'contracts', name: 'Contracts', component: () => import('@/views/contract/ContractListView.vue'), meta: { title: '劳动合同', perm: 'contract:view' } },
      { path: 'workflow', name: 'Workflow', component: () => import('@/views/workflow/WorkflowView.vue'), meta: { title: '审批中心', perm: 'workflow:view' } },
      { path: 'leave', name: 'Leave', component: () => import('@/views/leave/LeaveView.vue'), meta: { title: '假期管理', perm: 'leave:view' } },
      { path: 'attendance', name: 'Attendance', component: () => import('@/views/attendance/AttendanceView.vue'), meta: { title: '考勤管理', perm: 'attendance:view' } },
      { path: 'payroll', name: 'Payroll', component: () => import('@/views/payroll/PayrollView.vue'), meta: { title: '薪资核算', perm: 'payroll:view' } },
      { path: 'recruit', name: 'Recruit', component: () => import('@/views/recruit/RecruitView.vue'), meta: { title: '招聘看板', perm: 'recruit:view' } },
      { path: 'perf', name: 'Perf', component: () => import('@/views/perf/PerfView.vue'), meta: { title: '绩效考核', perm: 'perf:view' } },
      { path: 'tenants', name: 'Tenants', component: () => import('@/views/tenant/TenantView.vue'), meta: { title: '多租户管理', perm: 'tenant:manage' } },
      { path: 'integrations', name: 'Integrations', component: () => import('@/views/integration/IntegrationView.vue'), meta: { title: '消息集成', perm: 'integration:manage' } },
      { path: 'file-tasks', name: 'FileTasks', component: () => import('@/views/filetask/FileTaskView.vue'), meta: { title: '任务中心' } },
      { path: 'system/users', name: 'SysUsers', component: () => import('@/views/system/UserView.vue'), meta: { title: '用户管理', perm: 'system:user' } },
      { path: 'system/roles', name: 'SysRoles', component: () => import('@/views/system/RoleView.vue'), meta: { title: '角色与权限', perm: 'system:role' } },
      { path: 'system/audit', name: 'SysAudit', component: () => import('@/views/system/AuditLogView.vue'), meta: { title: '审计日志', perm: 'system:audit' } },
      { path: '403', name: 'Forbidden', component: () => import('@/views/system/ForbiddenView.vue'), meta: { title: '无权限' } }
    ]
  },
  { path: '/:pathMatch(.*)*', redirect: '/' }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

router.beforeEach(async (to) => {
  document.title = `${(to.meta.title as string) || 'PeopleHub'} · PeopleHub 人事系统`
  if (to.meta.public) return true
  if (!tokenStorage.getAccess()) return { path: '/login', query: { redirect: to.fullPath } }
  const auth = useAuthStore()
  if (!auth.loaded) {
    try {
      await auth.fetchMe()
    } catch {
      auth.clearSession()
      return { path: '/login', query: { redirect: to.fullPath } }
    }
  }
  const perm = to.meta.perm as string | undefined
  if (perm && !auth.hasPerm(perm)) {
    if (to.path === '/dashboard' && auth.hasPerm('employee:view')) return '/employees'
    return '/403'
  }
  return true
})

export default router
