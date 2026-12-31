<template>
  <div>
    <div class="page-header">
      <h2 class="page-title">用户管理</h2>
      <n-button type="primary" @click="openModal()">新增用户</n-button>
    </div>
    <div class="filter-bar">
      <n-input v-model:value="query.keyword" placeholder="搜索用户名 / 显示名" clearable style="width: 220px" @keyup.enter="load" />
      <n-button @click="load">查询</n-button>
    </div>
    <n-data-table remote :columns="cols" :data="rows" :loading="loading" :pagination="pagination" />

    <n-modal v-model:show="modal" preset="card" :title="form.id ? '编辑用户' : '新增用户'" style="width: 480px">
      <n-form :model="form" label-placement="left" label-width="86">
        <n-form-item label="用户名"><n-input v-model:value="form.username" :disabled="!!form.id" /></n-form-item>
        <n-form-item label="显示名"><n-input v-model:value="form.displayName" /></n-form-item>
        <n-form-item label="初始密码" v-if="!form.id"><n-input v-model:value="form.password" type="password" placeholder="至少 8 位" /></n-form-item>
        <n-form-item label="绑定员工"><n-select v-model:value="form.employeeId" :options="empOpts" filterable clearable placeholder="数据范围依赖所绑定的员工部门" /></n-form-item>
        <n-form-item label="角色"><n-select v-model:value="form.roleIds" :options="roleOpts" multiple /></n-form-item>
        <n-form-item label="状态">
          <n-switch v-model:value="form.enabled" />
        </n-form-item>
      </n-form>
      <template #footer>
        <n-space justify="end">
          <n-button @click="modal = false">取消</n-button>
          <n-button type="primary" @click="save">保存</n-button>
        </n-space>
      </template>
    </n-modal>
  </div>
</template>

<script setup lang="ts">
import { computed, h, onMounted, reactive, ref } from 'vue'
import {
  NButton, NDataTable, NForm, NFormItem, NInput, NModal, NPopconfirm, NSelect, NSpace, NSwitch, NTag,
  useMessage, type DataTableColumns
} from 'naive-ui'
import { employeeApi, systemApi } from '@/api'
import type { Role, SysUser } from '@/types/system'

const message = useMessage()
const loading = ref(false)
const rows = ref<SysUser[]>([])
const total = ref(0)
const query = reactive({ keyword: '', page: 1, size: 20 })
const roles = ref<Role[]>([])
const empOpts = ref<{ label: string; value: number }[]>([])
const roleOpts = computed(() => roles.value.map((r) => ({ label: r.name, value: r.id })))

const pagination = computed(() => ({
  page: query.page, pageSize: query.size, itemCount: total.value,
  onChange: (p: number) => { query.page = p; load() }
}))

async function load() {
  loading.value = true
  try {
    const res = await systemApi.listUsers(query)
    rows.value = res.records
    total.value = res.total
  } finally {
    loading.value = false
  }
}

const cols: DataTableColumns<SysUser> = [
  { title: '用户名', key: 'username', width: 120 },
  { title: '显示名', key: 'displayName', width: 140 },
  { title: '绑定员工', key: 'employeeName', width: 110, render: (r) => r.employeeName || '-' },
  { title: '角色', key: 'roles', render: (r) => h(NSpace, { size: 4 }, { default: () => r.roles.map((rl) => h(NTag, { size: 'small' }, { default: () => rl.name })) }) },
  { title: '状态', key: 'status', width: 80, render: (r) => h(NTag, { size: 'small', type: r.status === 1 ? 'success' : 'error' }, { default: () => r.status === 1 ? '启用' : '停用' }) },
  { title: '最近登录', key: 'lastLoginAt', width: 170 },
  {
    title: '操作', key: 'actions', width: 150,
    render: (r) => h(NSpace, { size: 6 }, {
      default: () => [
        h(NButton, { size: 'tiny', onClick: () => openModal(r) }, { default: () => '编辑' }),
        h(NPopconfirm, { onPositiveClick: async () => { await systemApi.deleteUser(r.id); message.success('已删除'); load() } }, {
          trigger: () => h(NButton, { size: 'tiny', type: 'error' }, { default: () => '删除' }),
          default: () => '确认删除该用户？'
        })
      ]
    })
  }
]

const modal = ref(false)
const form = reactive<any>({ id: null, username: '', displayName: '', password: '', employeeId: null, roleIds: [], enabled: true })
function openModal(r?: SysUser) {
  if (r) Object.assign(form, { id: r.id, username: r.username, displayName: r.displayName, password: '', employeeId: r.employeeId, roleIds: r.roles.map((x) => x.id), enabled: r.status === 1 })
  else Object.assign(form, { id: null, username: '', displayName: '', password: '', employeeId: null, roleIds: [], enabled: true })
  modal.value = true
}
async function save() {
  const payload = { ...form, status: form.enabled ? 1 : 0 }
  if (form.id) await systemApi.updateUser(form.id, payload)
  else await systemApi.createUser(payload)
  message.success('保存成功')
  modal.value = false
  load()
}

onMounted(async () => {
  const [rs, es] = await Promise.all([systemApi.listRoles(), employeeApi.options('', 100)])
  roles.value = rs
  empOpts.value = es.map((o) => ({ label: `${o.name} (${o.empNo})`, value: o.id }))
  await load()
})
</script>
