<template>
  <div class="login-page">
    <div class="login-left">
      <div class="left-inner">
        <div class="logo-row">
          <div class="logo-mark">P</div>
          <span class="logo-text">PeopleHub 人事系统</span>
        </div>
        <h1>规范、安全、可追溯的<br />现代企业人事管理平台</h1>
        <p class="subtitle">
          覆盖多法人组织架构、员工全生命周期档案、预约生效异动、劳动合同合规预警、RBAC + 数据范围 + 字段级脱敏与全量审计日志。
        </p>
        <div class="feature-list">
          <div class="feature-item">✓ 有效日期异动引擎，支持预约生效与完整任职历史</div>
          <div class="feature-item">✓ 敏感字段 AES-256-GCM 加密存储，查看明文留痕审计</div>
          <div class="feature-item">✓ 《劳动合同法》第十四条无固定期限续签智能提醒</div>
        </div>
      </div>
    </div>

    <div class="login-right">
      <n-card class="login-card" :bordered="false">
        <h2 style="margin: 0 0 6px; font-size: 22px">欢迎登录</h2>
        <p style="margin: 0 0 24px; color: #888; font-size: 13px">请使用公司账号登录 PeopleHub 管理台</p>
        <n-form :model="form" @submit.prevent="handleSubmit">
          <n-form-item label="账号">
            <n-input v-model:value="form.username" size="large" placeholder="请输入用户名" autocomplete="username" />
          </n-form-item>
          <n-form-item label="密码">
            <n-input
              v-model:value="form.password"
              type="password"
              show-password-on="click"
              size="large"
              placeholder="请输入密码"
              autocomplete="current-password"
              @keyup.enter="handleSubmit"
            />
          </n-form-item>
          <n-button type="primary" size="large" block :loading="loading" @click="handleSubmit" style="margin-top: 8px">
            登 录
          </n-button>
        </n-form>

        <div class="demo-box">
          <div class="demo-title">演示账号（点击快速填充）</div>
          <div class="demo-chips">
            <n-tag clickable size="small" @click="fill('admin', 'Admin1234')">管理员: admin / Admin1234</n-tag>
            <n-tag clickable size="small" @click="fill('hr', 'Hr123456')">HR: hr / Hr123456</n-tag>
            <n-tag clickable size="small" @click="fill('rd_mgr', 'Mgr12345')">研发总监: rd_mgr / Mgr12345</n-tag>
          </div>
        </div>
      </n-card>
    </div>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { NButton, NCard, NForm, NFormItem, NInput, NTag, useMessage } from 'naive-ui'
import { useAuthStore } from '@/stores/auth'

const router = useRouter()
const route = useRoute()
const auth = useAuthStore()
const message = useMessage()

const loading = ref(false)
const form = reactive({ username: '', password: '' })

function fill(u: string, p: string) {
  form.username = u
  form.password = p
}

async function handleSubmit() {
  if (!form.username || !form.password) {
    message.warning('请输入账号和密码')
    return
  }
  loading.value = true
  try {
    await auth.login(form)
    const redirect = (route.query.redirect as string) || '/dashboard'
    router.replace(redirect)
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-page {
  min-height: 100vh;
  display: grid;
  grid-template-columns: 1.1fr 1fr;
}
.login-left {
  background: linear-gradient(145deg, #0b4f56 0%, #0e7c86 55%, #1d5ca8 100%);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 48px;
}
.left-inner {
  max-width: 480px;
}
.logo-row {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 32px;
}
.logo-mark {
  width: 40px;
  height: 40px;
  border-radius: 10px;
  background: rgba(255, 255, 255, 0.2);
  font-size: 22px;
  font-weight: 800;
  display: flex;
  align-items: center;
  justify-content: center;
}
.logo-text {
  font-size: 20px;
  font-weight: 700;
}
.login-left h1 {
  font-size: 32px;
  line-height: 1.3;
  margin: 0 0 18px;
}
.subtitle {
  font-size: 14px;
  line-height: 1.8;
  opacity: 0.88;
  margin-bottom: 28px;
}
.feature-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
  font-size: 13px;
  opacity: 0.92;
}
.login-right {
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 32px;
  background: var(--n-color, #f4f6f8);
}
.login-card {
  width: 100%;
  max-width: 400px;
  padding: 12px;
  border-radius: 12px;
  box-shadow: 0 8px 30px rgba(0, 0, 0, 0.06);
}
.demo-box {
  margin-top: 22px;
  padding-top: 16px;
  border-top: 1px dashed #e5e7eb;
}
.demo-title {
  font-size: 12px;
  color: #888;
  margin-bottom: 8px;
}
.demo-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}
@media (max-width: 860px) {
  .login-page { grid-template-columns: 1fr; }
  .login-left { display: none; }
}
</style>
