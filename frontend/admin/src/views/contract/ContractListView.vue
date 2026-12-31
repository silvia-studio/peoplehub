<template>
  <div>
    <div class="page-header">
      <h2 class="page-title">劳动合同</h2>
      <n-button v-if="auth.hasPerm('contract:edit')" type="primary" @click="openCreate">新签合同</n-button>
    </div>

    <div class="filter-bar">
      <n-input v-model:value="query.keyword" placeholder="搜索姓名 / 工号 / 合同号" clearable style="width: 220px" @keyup.enter="search" />
      <n-select v-model:value="query.type" :options="typeOpts" placeholder="合同类型" clearable style="width: 150px" @update:value="search" />
      <n-select v-model:value="query.status" :options="statusOpts" placeholder="状态" clearable style="width: 120px" :disabled="expiringOnly" @update:value="search" />
      <n-checkbox v-model:checked="expiringOnly" @update:checked="search">仅看 60 天内到期</n-checkbox>
      <n-button @click="search">查询</n-button>
    </div>

    <n-data-table remote :columns="columns" :data="rows" :loading="loading" :pagination="pagination" />

    <n-modal v-model:show="modal" preset="card" :title="modalTitle" style="width: 500px">
      <n-form :model="form" label-placement="left" label-width="96">
        <n-form-item label="员工" v-if="mode === 'create'">
          <n-select v-model:value="form.employeeId" :options="empOpts" filterable />
        </n-form-item>
        <n-form-item label="签约主体" v-if="mode !== 'renew'">
          <n-select v-model:value="form.companyId" :options="companyOpts" />
        </n-form-item>
        <n-form-item label="合同类型">
          <n-select v-model:value="form.type" :options="typeOpts" />
        </n-form-item>
        <n-form-item label="合同编号">
          <n-input v-model:value="form.contractNo" placeholder="留空自动生成" />
        </n-form-item>
        <n-form-item label="开始日期">
          <n-date-picker v-model:formatted-value="form.startDate" type="date" value-format="yyyy-MM-dd" style="width: 100%" />
        </n-form-item>
        <n-form-item label="到期日期" v-if="form.type !== 'OPEN_ENDED'">
          <n-date-picker v-model:formatted-value="form.endDate" type="date" value-format="yyyy-MM-dd" style="width: 100%" />
        </n-form-item>
        <n-form-item label="签订日期">
          <n-date-picker v-model:formatted-value="form.signDate" type="date" value-format="yyyy-MM-dd" style="width: 100%" />
        </n-form-item>
        <n-alert v-if="mode === 'renew' && activeRow?.suggestOpenEnded" type="warning" style="margin-bottom: 12px">
          该员工已连续签订两次固定期限合同，按《劳动合同法》第十四条，建议本次续签订立「无固定期限」合同。
        </n-alert>
      </n-form>
      <template #footer>
        <n-space justify="end">
          <n-button @click="modal = false">取消</n-button>
          <n-button type="primary" :loading="saving" @click="submit">保存</n-button>
        </n-space>
      </template>
    </n-modal>
  </div>
</template>

<script setup lang="ts">
import { computed, h, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import {
  NAlert, NButton, NCheckbox, NDataTable, NDatePicker, NForm, NFormItem, NInput, NModal, NPopconfirm, NSelect, NSpace, NTag,
  useMessage, type DataTableColumns
} from 'naive-ui'
import { contractApi, employeeApi, orgApi } from '@/api'
import { useAuthStore } from '@/stores/auth'
import type { Contract } from '@/types/contract'
import { ContractStatusMap, ContractTypeMap } from '@/utils/enums'

const router = useRouter()
const auth = useAuthStore()
const message = useMessage()

const loading = ref(false)
const rows = ref<Contract[]>([])
const total = ref(0)
const expiringOnly = ref(false)
const query = reactive({ keyword: '', type: null as string | null, status: null as string | null, page: 1, size: 20 })

const typeOpts = Object.entries(ContractTypeMap).map(([value, v]) => ({ value, label: v.label }))
const statusOpts = Object.entries(ContractStatusMap).map(([value, v]) => ({ value, label: v.label }))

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
    const res = await contractApi.list({
      ...query,
      status: expiringOnly.value ? undefined : query.status,
      expiringWithinDays: expiringOnly.value ? 60 : undefined
    })
    rows.value = res.records
    total.value = res.total
  } finally {
    loading.value = false
  }
}
function search() { query.page = 1; load() }

const columns: DataTableColumns<Contract> = [
  { title: '合同编号', key: 'contractNo', width: 140 },
  {
    title: '员工', key: 'employeeName', width: 140,
    render: (r) => h(NButton, { text: true, type: 'primary', onClick: () => router.push(`/employees/${r.employeeId}`) }, { default: () => `${r.employeeName} (${r.empNo})` })
  },
  { title: '签约主体', key: 'companyName', ellipsis: { tooltip: true } },
  { title: '类型', key: 'type', width: 110, render: (r) => ContractTypeMap[r.type]?.label || r.type },
  { title: '起止日期', key: 'range', width: 195, render: (r) => `${r.startDate} ~ ${r.endDate || '无固定期限'}` },
  {
    title: '到期倒计时', key: 'daysToExpire', width: 110,
    render: (r) => {
      if (r.status !== 'ACTIVE' || r.daysToExpire == null) return '-'
      const type = r.daysToExpire <= 15 ? 'error' : r.daysToExpire <= 60 ? 'warning' : 'success'
      return h(NTag, { size: 'small', type }, { default: () => r.daysToExpire! < 0 ? '已超期' : `${r.daysToExpire}天` })
    }
  },
  {
    title: '状态', key: 'status', width: 90,
    render: (r) => h(NSpace, { size: 4 }, {
      default: () => [
        h(NTag, { size: 'small', type: ContractStatusMap[r.status]?.type || 'default' }, { default: () => ContractStatusMap[r.status]?.label || r.status }),
        r.suggestOpenEnded && r.status === 'ACTIVE' ? h(NTag, { size: 'small', type: 'warning' }, { default: () => '建议无固定' }) : null
      ]
    })
  },
  {
    title: '操作', key: 'actions', width: 150,
    render: (r) => auth.hasPerm('contract:edit') && (r.status === 'ACTIVE' || r.status === 'EXPIRED') ? h(NSpace, { size: 6 }, {
      default: () => [
        h(NButton, { size: 'tiny', type: 'primary', onClick: () => openRenew(r) }, { default: () => '续签' }),
        r.status === 'ACTIVE' ? h(NPopconfirm, { onPositiveClick: () => terminate(r.id) }, {
          trigger: () => h(NButton, { size: 'tiny', type: 'error' }, { default: () => '解除' }),
          default: () => '确认解除该劳动合同？'
        }) : null
      ]
    }) : null
  }
]

const modal = ref(false)
const mode = ref<'create' | 'renew'>('create')
const saving = ref(false)
const activeRow = ref<Contract | null>(null)
const empOpts = ref<{ label: string; value: number }[]>([])
const companyOpts = ref<{ label: string; value: number }[]>([])
const form = reactive<any>({ employeeId: null, companyId: null, contractNo: '', type: 'FIXED_TERM', startDate: '', endDate: '', signDate: '' })
const modalTitle = computed(() => mode.value === 'create' ? '新签合同' : `续签合同（${activeRow.value?.employeeName}）`)

async function ensureOpts() {
  const [es, cs] = await Promise.all([employeeApi.options('', 100), orgApi.listCompanies()])
  empOpts.value = es.map((o) => ({ label: `${o.name} (${o.empNo})`, value: o.id }))
  companyOpts.value = cs.map((c) => ({ label: c.name, value: c.id }))
}

async function openCreate() {
  await ensureOpts()
  mode.value = 'create'
  activeRow.value = null
  const today = new Date().toISOString().slice(0, 10)
  Object.assign(form, { employeeId: null, companyId: companyOpts.value[0]?.value ?? null, contractNo: '', type: 'FIXED_TERM', startDate: today, endDate: '', signDate: today })
  modal.value = true
}

function openRenew(r: Contract) {
  mode.value = 'renew'
  activeRow.value = r
  const today = new Date().toISOString().slice(0, 10)
  Object.assign(form, { employeeId: r.employeeId, companyId: r.companyId, contractNo: '', type: r.suggestOpenEnded ? 'OPEN_ENDED' : 'FIXED_TERM', startDate: today, endDate: '', signDate: today })
  modal.value = true
}

async function submit() {
  saving.value = true
  try {
    if (mode.value === 'create') await contractApi.create(form)
    else if (activeRow.value) await contractApi.renew(activeRow.value.id, form)
    message.success('保存成功')
    modal.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function terminate(id: number) {
  await contractApi.terminate(id, { terminateDate: new Date().toISOString().slice(0, 10), reason: '协商解除' })
  message.success('已解除')
  load()
}

onMounted(load)
</script>
