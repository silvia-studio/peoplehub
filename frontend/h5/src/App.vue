<template>
  <div class="phone-shell">
    <div v-if="toast" class="toast">{{ toast }}</div>

    <!-- 登录页 -->
    <template v-if="!user">
      <div class="hero" style="padding: 56px 24px 40px">
        <div style="font-size: 26px; font-weight: 800">PeopleHub</div>
        <div style="opacity: 0.9; margin-top: 6px; font-size: 14px">员工自助服务 · 移动端</div>
      </div>
      <div class="card" style="margin-top: -16px">
        <label class="muted">账号</label>
        <input class="input" v-model="loginForm.username" placeholder="如 rd_mgr" />
        <label class="muted">密码</label>
        <input class="input" v-model="loginForm.password" type="password" placeholder="请输入密码" @keyup.enter="doLogin" />
        <button class="btn btn-primary btn-block" @click="doLogin">登 录</button>
        <button class="btn btn-outline btn-block" style="margin-top: 10px" @click="fillDemo">
          填充演示账号（rd_mgr / Mgr12345）
        </button>
      </div>
    </template>

    <!-- 已登录主体 -->
    <template v-else>
      <template v-if="tab === 'home'">
        <div class="hero">
          <div style="font-size: 20px; font-weight: 700">你好，{{ user.displayName }}</div>
          <div style="opacity: 0.85; font-size: 13px; margin-top: 4px">{{ todayStr }}</div>
        </div>
        <div class="card">
          <div style="font-weight: 700; margin-bottom: 10px">快捷打卡</div>
          <div style="display: grid; grid-template-columns: 1fr 1fr; gap: 10px">
            <button class="btn btn-primary" @click="doPunch('IN')">上班打卡</button>
            <button class="btn btn-outline" @click="doPunch('OUT')">下班打卡</button>
          </div>
        </div>
        <div class="card">
          <div style="font-weight: 700; margin-bottom: 6px">我的假期余额</div>
          <div v-if="!balances.length" class="muted">暂无额度记录</div>
          <div v-for="b in balances" :key="b.id" class="row">
            <span>{{ b.leaveTypeName }}</span>
            <strong style="color: #0e7c86">可用 {{ b.availableDays }} 天</strong>
          </div>
        </div>
        <div class="card">
          <div style="font-weight: 700; margin-bottom: 6px">待我审批（{{ todos.length }}）</div>
          <div v-if="!todos.length" class="muted">暂无待办</div>
          <div v-for="t in todos" :key="t.id" class="row">
            <div>
              <div style="font-size: 13px; font-weight: 500">{{ t.title }}</div>
              <div class="muted">{{ t.stepName }}</div>
            </div>
            <div style="display: flex; gap: 6px">
              <button class="btn btn-primary" style="padding: 6px 10px; font-size: 12px" @click="handleApprove(t.id)">同意</button>
              <button class="btn btn-danger" style="padding: 6px 10px; font-size: 12px" @click="handleReject(t.id)">驳回</button>
            </div>
          </div>
        </div>
      </template>

      <template v-if="tab === 'leave'">
        <div class="hero"><div style="font-size: 20px; font-weight: 700">请假申请</div></div>
        <div class="card">
          <label class="muted">假期类型</label>
          <select class="input" v-model="leaveForm.leaveTypeCode">
            <option v-for="t in leaveTypes" :key="t.code" :value="t.code">{{ t.name }}</option>
          </select>
          <label class="muted">开始日期</label>
          <input class="input" type="date" v-model="leaveForm.startDate" />
          <label class="muted">结束日期</label>
          <input class="input" type="date" v-model="leaveForm.endDate" />
          <label class="muted">原因</label>
          <input class="input" v-model="leaveForm.reason" placeholder="填写请假事由" />
          <button class="btn btn-primary btn-block" @click="submitLeave">提交审批</button>
        </div>
        <div class="card">
          <div style="font-weight: 700; margin-bottom: 6px">我的请假记录</div>
          <div v-if="!myLeaves.length" class="muted">暂无记录</div>
          <div v-for="r in myLeaves" :key="r.id" class="row">
            <div>
              <div style="font-size: 13px; font-weight: 500">{{ r.leaveTypeName }} · {{ r.days }}天</div>
              <div class="muted">{{ r.startDate }} ~ {{ r.endDate }}</div>
            </div>
            <span class="badge" :class="r.status === 'APPROVED' ? 'badge-ok' : r.status === 'REJECTED' ? 'badge-err' : 'badge-info'">
              {{ statusText(r.status) }}
            </span>
          </div>
        </div>
      </template>

      <template v-if="tab === 'payslip'">
        <div class="hero">
          <div style="font-size: 20px; font-weight: 700">电子工资条</div>
          <div style="opacity: 0.85; font-size: 12px; margin-top: 4px">薪资属敏感隐私，需二次密码验证后查看</div>
        </div>
        <div class="card" v-if="!slipsUnlocked">
          <label class="muted">请输入登录密码解锁工资条</label>
          <input class="input" type="password" v-model="slipPwd" placeholder="登录密码" @keyup.enter="unlockSlips" />
          <button class="btn btn-primary btn-block" @click="unlockSlips">验证并查看</button>
        </div>
        <template v-else>
          <div class="card" v-if="!slips.length">
            <div class="muted">暂无已发放的电子工资条</div>
          </div>
          <div v-for="s in slips" :key="s.id" class="card">
            <div class="row">
              <strong>{{ s.monthKey }} 工资条</strong>
              <strong style="color: #0e7c86; font-size: 18px">¥{{ fmt(s.netPay) }}</strong>
            </div>
            <div class="row"><span class="muted">应发合计</span><span>¥{{ fmt(s.grossPay) }}</span></div>
            <div class="row"><span class="muted">个人五险</span><span>-¥{{ fmt(s.siEmpTotal) }}</span></div>
            <div class="row"><span class="muted">个人公积金</span><span>-¥{{ fmt(s.hfEmp) }}</span></div>
            <div class="row"><span class="muted">专项附加扣除</span><span>¥{{ fmt(s.specialDeduction) }}</span></div>
            <div class="row"><span class="muted">本期预扣个税</span><span>-¥{{ fmt(s.taxThisMonth) }}</span></div>
            <div class="row"><span class="muted">年度累计收入</span><span>¥{{ fmt(s.cumIncome) }}</span></div>
          </div>
          <div style="padding: 0 14px">
            <button class="btn btn-outline btn-block" @click="slipsUnlocked = false; slips = []; slipPwd = ''">重新锁定</button>
          </div>
        </template>
      </template>

      <template v-if="tab === 'me'">
        <div class="hero"><div style="font-size: 20px; font-weight: 700">我的</div></div>
        <div class="card">
          <div class="row"><span class="muted">姓名</span><span>{{ user.displayName }}</span></div>
          <div class="row"><span class="muted">账号</span><span>{{ user.username }}</span></div>
          <div class="row"><span class="muted">角色</span><span>{{ (user.roles || []).join(', ') }}</span></div>
        </div>
        <div style="padding: 0 14px">
          <button class="btn btn-danger btn-block" @click="logout">退出登录</button>
        </div>
      </template>

      <nav class="tabbar">
        <button class="tab-btn" :class="{ active: tab === 'home' }" @click="tab = 'home'"><span>🏠</span>首页</button>
        <button class="tab-btn" :class="{ active: tab === 'leave' }" @click="tab = 'leave'"><span>📅</span>请假</button>
        <button class="tab-btn" :class="{ active: tab === 'payslip' }" @click="tab = 'payslip'"><span>💰</span>工资条</button>
        <button class="tab-btn" :class="{ active: tab === 'me' }" @click="tab = 'me'"><span>👤</span>我的</button>
      </nav>
    </template>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { api } from './api'

const user = ref<any>(null)
const tab = ref<'home' | 'leave' | 'payslip' | 'me'>('home')
const toast = ref('')
const todayStr = new Date().toLocaleDateString('zh-CN', { year: 'numeric', month: 'long', day: 'numeric', weekday: 'long' })

const loginForm = reactive({ username: '', password: '' })
const balances = ref<any[]>([])
const leaveTypes = ref<any[]>([])
const myLeaves = ref<any[]>([])
const todos = ref<any[]>([])
const leaveForm = reactive({
  leaveTypeCode: 'ANNUAL',
  startDate: new Date().toISOString().slice(0, 10),
  endDate: new Date().toISOString().slice(0, 10),
  reason: ''
})

const slipPwd = ref('')
const slipsUnlocked = ref(false)
const slips = ref<any[]>([])

function showToast(msg: string) {
  toast.value = msg
  setTimeout(() => { if (toast.value === msg) toast.value = '' }, 2500)
}
const fmt = (v: any) => Number(v || 0).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
const statusText = (s: string) => s === 'APPROVED' ? '已通过' : s === 'REJECTED' ? '已驳回' : s === 'WITHDRAWN' ? '已撤回' : '审批中'

function fillDemo() {
  loginForm.username = 'rd_mgr'
  loginForm.password = 'Mgr12345'
}

async function loadWorkspace() {
  try {
    const me = await api.me()
    user.value = me
    const [lt, td] = await Promise.all([api.leaveTypes(), api.todoTasks()])
    leaveTypes.value = lt
    todos.value = td
    if (me.employeeId) {
      const [bs, ls] = await Promise.all([api.myBalances(me.employeeId), api.myLeaves(me.employeeId)])
      balances.value = bs
      myLeaves.value = ls
    }
  } catch {
    localStorage.removeItem('ph-h5-token')
    user.value = null
  }
}

async function doLogin() {
  try {
    const pair = await api.login(loginForm.username, loginForm.password)
    localStorage.setItem('ph-h5-token', pair.accessToken)
    await loadWorkspace()
    showToast('登录成功')
  } catch (e: any) {
    showToast(e.message)
  }
}

async function doPunch(type: 'IN' | 'OUT') {
  try {
    await api.punch(type)
    showToast(type === 'IN' ? '上班打卡成功' : '下班打卡成功')
  } catch (e: any) {
    showToast(e.message)
  }
}

async function submitLeave() {
  try {
    await api.applyLeave({ ...leaveForm, startHalf: 'AM', endHalf: 'PM' })
    showToast('已提交审批')
    leaveForm.reason = ''
    await loadWorkspace()
  } catch (e: any) {
    showToast(e.message)
  }
}

async function handleApprove(id: number) {
  await api.approveTask(id)
  showToast('已同意')
  await loadWorkspace()
}

async function handleReject(id: number) {
  await api.rejectTask(id)
  showToast('已驳回')
  await loadWorkspace()
}

async function unlockSlips() {
  try {
    slips.value = await api.mySlips(slipPwd.value)
    slipsUnlocked.value = true
  } catch (e: any) {
    showToast(e.message)
  }
}

function logout() {
  localStorage.removeItem('ph-h5-token')
  user.value = null
  slipsUnlocked.value = false
  slips.value = []
}

onMounted(() => {
  if (localStorage.getItem('ph-h5-token')) loadWorkspace()
})
</script>
