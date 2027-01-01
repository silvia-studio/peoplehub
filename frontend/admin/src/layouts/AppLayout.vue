<template>
  <n-layout has-sider style="height: 100vh">
    <n-layout-sider
      bordered
      collapse-mode="width"
      :collapsed-width="64"
      :width="220"
      :collapsed="app.collapsed"
      show-trigger="bar"
      @collapse="app.setCollapsed(true)"
      @expand="app.setCollapsed(false)"
    >
      <div class="brand" @click="router.push('/')">
        <span class="brand-logo">P</span>
        <span v-if="!app.collapsed" class="brand-name">PeopleHub</span>
      </div>
      <n-menu
        :value="activeKey"
        :collapsed="app.collapsed"
        :collapsed-width="64"
        :collapsed-icon-size="20"
        :options="menuOptions"
        @update:value="handleMenu"
      />
    </n-layout-sider>

    <n-layout>
      <n-layout-header bordered class="topbar">
        <n-breadcrumb>
          <n-breadcrumb-item @click="router.push('/')">首页</n-breadcrumb-item>
          <n-breadcrumb-item v-if="route.meta.title">{{ route.meta.title }}</n-breadcrumb-item>
        </n-breadcrumb>
        <n-space align="center" :size="12">
          <NotificationBell />
          <n-button quaternary circle @click="app.toggleTheme()" :title="app.dark ? '切换亮色' : '切换暗色'">
            <template #icon>
              <n-icon><SunnyOutline v-if="app.dark" /><MoonOutline v-else /></n-icon>
            </template>
          </n-button>
          <n-dropdown :options="userMenu" @select="handleUserMenu">
            <n-button quaternary>
              <n-space align="center" :size="6">
                <n-avatar round size="small" :style="{ backgroundColor: '#0e7c86' }">
                  {{ (auth.user?.displayName || 'U').slice(0, 1) }}
                </n-avatar>
                <span>{{ auth.user?.displayName || auth.user?.username }}</span>
              </n-space>
            </n-button>
          </n-dropdown>
        </n-space>
      </n-layout-header>

      <n-layout-content content-style="padding: 20px; min-height: calc(100vh - 56px)" :native-scrollbar="false">
        <router-view />
      </n-layout-content>
    </n-layout>
  </n-layout>

  <n-modal v-model:show="pwdModal" preset="card" title="修改密码" style="width: 420px">
    <n-form ref="pwdFormRef" :model="pwdForm" label-placement="left" label-width="80">
      <n-form-item label="原密码">
        <n-input v-model:value="pwdForm.oldPassword" type="password" show-password-on="click" />
      </n-form-item>
      <n-form-item label="新密码">
        <n-input v-model:value="pwdForm.newPassword" type="password" show-password-on="click" placeholder="至少 8 位，含字母和数字" />
      </n-form-item>
    </n-form>
    <template #footer>
      <n-space justify="end">
        <n-button @click="pwdModal = false">取消</n-button>
        <n-button type="primary" :loading="pwdLoading" @click="submitPwd">确认修改</n-button>
      </n-space>
    </template>
  </n-modal>
</template>

<script setup lang="ts">
import { computed, h, reactive, ref, type Component } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  NAvatar, NBreadcrumb, NBreadcrumbItem, NButton, NDropdown, NForm, NFormItem, NIcon,
  NInput, NLayout, NLayoutContent, NLayoutHeader, NLayoutSider, NMenu, NModal, NSpace,
  useMessage, type MenuOption
} from 'naive-ui'
import {
  BarChartOutline, BusinessOutline, CalendarOutline, CheckmarkDoneOutline, DocumentTextOutline, GitCompareOutline, TimeOutline, WalletOutline, BriefcaseOutline, TrophyOutline, CloudOutline, NotificationsOutline, CloudUploadOutline,
  MoonOutline, PeopleOutline, SettingsOutline, SunnyOutline
} from '@vicons/ionicons5'
import { useAuthStore } from '@/stores/auth'
import { useAppStore } from '@/stores/app'
import { authApi } from '@/api'
import NotificationBell from '@/components/NotificationBell.vue'

const router = useRouter()
const route = useRoute()
const auth = useAuthStore()
const app = useAppStore()
const message = useMessage()

function icon(c: Component) {
  return () => h(NIcon, null, { default: () => h(c) })
}

const menuOptions = computed<MenuOption[]>(() => {
  const items: MenuOption[] = []
  if (auth.hasPerm('dashboard:view')) items.push({ label: '工作台', key: '/dashboard', icon: icon(BarChartOutline) })
  if (auth.hasPerm('org:view')) items.push({ label: '组织架构', key: '/org', icon: icon(BusinessOutline) })
  if (auth.hasPerm('employee:view')) items.push({ label: '员工花名册', key: '/employees', icon: icon(PeopleOutline) })
  if (auth.hasPerm('change:view')) items.push({ label: '人事异动', key: '/changes', icon: icon(GitCompareOutline) })
  if (auth.hasPerm('contract:view')) items.push({ label: '劳动合同', key: '/contracts', icon: icon(DocumentTextOutline) })
  if (auth.hasPerm('workflow:view')) items.push({ label: '审批中心', key: '/workflow', icon: icon(CheckmarkDoneOutline) })
  if (auth.hasPerm('leave:view')) items.push({ label: '假期管理', key: '/leave', icon: icon(CalendarOutline) })
  if (auth.hasPerm('attendance:view')) items.push({ label: '考勤管理', key: '/attendance', icon: icon(TimeOutline) })
  if (auth.hasPerm('payroll:view')) items.push({ label: '薪资核算', key: '/payroll', icon: icon(WalletOutline) })
  if (auth.hasPerm('recruit:view')) items.push({ label: '招聘看板', key: '/recruit', icon: icon(BriefcaseOutline) })
  if (auth.hasPerm('perf:view')) items.push({ label: '绩效考核', key: '/perf', icon: icon(TrophyOutline) })
  if (auth.hasPerm('tenant:manage')) items.push({ label: '多租户', key: '/tenants', icon: icon(CloudOutline) })
  if (auth.hasPerm('integration:manage')) items.push({ label: '消息集成', key: '/integrations', icon: icon(NotificationsOutline) })
  items.push({ label: '任务中心', key: '/file-tasks', icon: icon(CloudUploadOutline) })

  const sysChildren: MenuOption[] = []
  if (auth.hasPerm('system:user')) sysChildren.push({ label: '用户管理', key: '/system/users' })
  if (auth.hasPerm('system:role')) sysChildren.push({ label: '角色与权限', key: '/system/roles' })
  if (auth.hasPerm('system:audit')) sysChildren.push({ label: '审计日志', key: '/system/audit' })
  if (sysChildren.length) items.push({ label: '系统管理', key: 'system', icon: icon(SettingsOutline), children: sysChildren })
  return items
})

const activeKey = computed(() => {
  if (route.path.startsWith('/employees/')) return '/employees'
  return route.path
})

function handleMenu(key: string) {
  if (key.startsWith('/')) router.push(key)
}

const userMenu = [
  { label: '修改密码', key: 'password' },
  { label: '退出登录', key: 'logout' }
]

const pwdModal = ref(false)
const pwdLoading = ref(false)
const pwdForm = reactive({ oldPassword: '', newPassword: '' })

async function handleUserMenu(key: string) {
  if (key === 'password') {
    pwdForm.oldPassword = ''
    pwdForm.newPassword = ''
    pwdModal.value = true
  } else if (key === 'logout') {
    await auth.logout()
    router.replace('/login')
  }
}

async function submitPwd() {
  pwdLoading.value = true
  try {
    await authApi.changePassword(pwdForm)
    message.success('密码修改成功，请重新登录')
    pwdModal.value = false
    await auth.logout()
    router.replace('/login')
  } finally {
    pwdLoading.value = false
  }
}
</script>

<style scoped>
.brand {
  height: 56px;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10px;
  cursor: pointer;
  border-bottom: 1px solid var(--n-border-color);
  user-select: none;
}
.brand-logo {
  width: 28px;
  height: 28px;
  border-radius: 7px;
  background: linear-gradient(135deg, #0e7c86, #2f6fed);
  color: #fff;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
}
.brand-name {
  font-size: 16px;
  font-weight: 700;
  letter-spacing: 0.3px;
}
.topbar {
  height: 56px;
  padding: 0 20px;
  display: flex;
  align-items: center;
  justify-content: space-between;
}
</style>
