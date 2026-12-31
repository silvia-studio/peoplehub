<template>
  <div>
    <div class="page-header">
      <h2 class="page-title">人事异动</h2>
      <n-button v-if="auth.hasPerm('change:create')" type="primary" @click="openCreate">发起异动</n-button>
    </div>

    <div class="filter-bar">
      <n-input v-model:value="query.keyword" placeholder="搜索姓名 / 工号" clearable style="width: 200px" @keyup.enter="search" />
      <n-select v-model:value="query.type" :options="typeOpts" placeholder="异动类型" clearable style="width: 140px" @update:value="search" />
      <n-select v-model:value="query.status" :options="statusOpts" placeholder="状态" clearable style="width: 120px" @update:value="search" />
      <n-button @click="search">查询</n-button>
    </div>

    <n-data-table remote :columns="columns" :data="rows" :loading="loading" :pagination="pagination" />

    <n-modal v-model:show="createModal" preset="card" title="发起人事异动" style="width: 540px">
      <n-form :model="form" label-placement="left" label-width="96">
        <n-form-item label="员工">
          <n-select v-model:value="form.employeeId" :options="empOpts" filterable placeholder="搜索在职员工" />
        </n-form-item>
        <n-form-item label="异动类型">
          <n-select v-model:value="form.type" :options="createTypeOpts" />
        </n-form-item>
        <n-form-item label="生效日期">
          <n-date-picker v-model:formatted-value="form.effectiveDate" type="date" value-format="yyyy-MM-dd" style="width: 100%" />
        </n-form-item>
        <template v-if="form.type === 'TRANSFER'">
          <n-form-item label="目标法人"><n-select v-model:value="form.companyId" :options="companyOpts" /></n-form-item>
          <n-form-item label="目标部门"><n-tree-select v-model:value="form.deptId" :options="deptTree as any" key-field="id" label-field="name" children-field="children" /></n-form-item>
          <n-form-item label="目标岗位"><n-select v-model:value="form.positionId" :options="posOpts" clearable /></n-form-item>
          <n-form-item label="目标职级"><n-select v-model:value="form.gradeId" :options="gradeOpts" clearable /></n-form-item>
        </template>
        <template v-if="form.type === 'PROMOTE'">
          <n-form-item label="新职级"><n-select v-model:value="form.gradeId" :options="gradeOpts" /></n-form-item>
          <n-form-item label="新岗位"><n-select v-model:value="form.positionId" :options="posOpts" clearable /></n-form-item>
        </template>
        <template v-if="form.type === 'RESIGN'">
          <n-form-item label="离职类型"><n-select v-model:value="form.resignType" :options="resignTypeOpts" /></n-form-item>
        </template>
        <template v-if="form.type === 'REGULARIZE'">
          <n-form-item label="转正评价"><n-input v-model:value="form.evaluation" type="textarea" /></n-form-item>
        </template>
        <n-form-item label="异动原因"><n-input v-model:value="form.reason" type="textarea" /></n-form-item>
      </n-form>
      <template #footer>
        <n-space justify="end">
          <n-button @click="createModal = false">取消</n-button>
          <n-button type="primary" :loading="saving" @click="submitCreate">提交</n-button>
        </n-space>
      </template>
    </n-modal>
  </div>
</template>

<script setup lang="ts">
import { computed, h, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import {
  NButton, NDataTable, NDatePicker, NForm, NFormItem, NInput, NModal, NPopconfirm, NSelect, NSpace, NTag, NTreeSelect,
  useMessage, type DataTableColumns
} from 'naive-ui'
import { changeApi, employeeApi, orgApi } from '@/api'
import { useAuthStore } from '@/stores/auth'
import type { ChangeRecord } from '@/types/change'
import { ChangeStatusMap, ChangeTypeMap, ResignTypeMap } from '@/utils/enums'
import type { DeptNode } from '@/types/org'

const router = useRouter()
const auth = useAuthStore()
const message = useMessage()

const loading = ref(false)
const rows = ref<ChangeRecord[]>([])
const query = reactive({ keyword: '', type: null as string | null, status: null as string | null, page: 1, size: 20 })
const total = ref(0)

const typeOpts = Object.entries(ChangeTypeMap).map(([value, v]) => ({ value, label: v.label }))
const createTypeOpts = typeOpts.filter((o) => o.value !== 'ONBOARD')
const statusOpts = Object.entries(ChangeStatusMap).map(([value, v]) => ({ value, label: v.label }))
const resignTypeOpts = Object.entries(ResignTypeMap).map(([value, v]) => ({ value, label: v.label }))

const pagination = computed(() => ({
  page: query.page,
  pageSize: query.size,
  itemCount: total.value,
  showSizePicker: true,
  pageSizes: [10, 20, 50],
  onChange: (p: number) => { query.page = p; load() },
  onUpdatePageSize: (s: number) => { query.size = s; query.page = 1; load() }
}))

async function load() {
  loading.value = true
  try {
    const res = await changeApi.list(query)
    rows.value = res.records
    total.value = res.total
  } finally {
    loading.value = false
  }
}
function search() { query.page = 1; load() }

const columns: DataTableColumns<ChangeRecord> = [
  {
    title: '员工', key: 'employeeName', width: 140,
    render: (r) => h(NButton, { text: true, type: 'primary', onClick: () => router.push(`/employees/${r.employeeId}`) }, { default: () => `${r.employeeName} (${r.empNo})` })
  },
  { title: '部门', key: 'deptName', width: 120 },
  {
    title: '类型', key: 'type', width: 100,
    render: (r) => h(NTag, { size: 'small', type: ChangeTypeMap[r.type]?.type || 'default' }, { default: () => ChangeTypeMap[r.type]?.label || r.type })
  },
  { title: '变更摘要', key: 'summary', ellipsis: { tooltip: true } },
  { title: '生效日期', key: 'effectiveDate', width: 110 },
  {
    title: '状态', key: 'status', width: 90,
    render: (r) => h(NTag, { size: 'small', type: ChangeStatusMap[r.status]?.type || 'default' }, { default: () => ChangeStatusMap[r.status]?.label || r.status })
  },
  { title: '经办人', key: 'createdByName', width: 100 },
  {
    title: '操作', key: 'actions', width: 90,
    render: (r) => r.status === 'PENDING' && auth.hasPerm('change:cancel')
      ? h(NPopconfirm, { onPositiveClick: () => cancelChange(r.id) }, {
          trigger: () => h(NButton, { size: 'tiny', type: 'warning' }, { default: () => '撤销' }),
          default: () => '确认撤销该待生效异动？'
        })
      : null
  }
]

async function cancelChange(id: number) {
  await changeApi.cancel(id, '管理员撤销')
  message.success('已撤销')
  load()
}

// Create modal
const createModal = ref(false)
const saving = ref(false)
const empOpts = ref<{ label: string; value: number }[]>([])
const companyOpts = ref<{ label: string; value: number }[]>([])
const deptTree = ref<DeptNode[]>([])
const posOpts = ref<{ label: string; value: number }[]>([])
const gradeOpts = ref<{ label: string; value: number }[]>([])
const form = reactive<any>({
  employeeId: null, type: 'TRANSFER', effectiveDate: new Date().toISOString().slice(0, 10),
  reason: '', companyId: null, deptId: null, positionId: null, gradeId: null,
  resignType: 'VOLUNTARY', evaluation: ''
})

async function openCreate() {
  const [emps, cs, tr, ps, gs] = await Promise.all([
    employeeApi.options('', 100), orgApi.listCompanies(), orgApi.deptTree(), orgApi.listPositions(), orgApi.listGrades()
  ])
  empOpts.value = emps.map((o) => ({ label: `${o.name} (${o.empNo}) · ${o.deptName}`, value: o.id }))
  companyOpts.value = cs.map((c) => ({ label: c.name, value: c.id }))
  deptTree.value = tr.flatMap((c) => c.children || [])
  posOpts.value = ps.map((p) => ({ label: p.name, value: p.id }))
  gradeOpts.value = gs.map((g) => ({ label: `${g.code} ${g.name}`, value: g.id }))
  createModal.value = true
}

async function submitCreate() {
  saving.value = true
  try {
    const payload: Record<string, unknown> = {}
    if (form.type === 'TRANSFER') Object.assign(payload, { companyId: form.companyId, deptId: form.deptId, positionId: form.positionId, gradeId: form.gradeId })
    if (form.type === 'PROMOTE') Object.assign(payload, { gradeId: form.gradeId, positionId: form.positionId })
    if (form.type === 'RESIGN') Object.assign(payload, { resignType: form.resignType, resignReason: form.reason })
    if (form.type === 'REGULARIZE') Object.assign(payload, { evaluation: form.evaluation })
    await changeApi.create({ employeeId: form.employeeId, type: form.type, effectiveDate: form.effectiveDate, reason: form.reason, payload })
    message.success('异动已提交')
    createModal.value = false
    load()
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>
