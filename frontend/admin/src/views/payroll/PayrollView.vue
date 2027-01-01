<template>
  <div>
    <div class="page-header">
      <h2 class="page-title">薪资核算（中国大陆）</h2>
      <n-space>
        <n-input v-model:value="month" placeholder="yyyy-MM" style="width: 110px" />
        <n-button v-if="auth.hasPerm('payroll:run')" type="primary" :loading="running" @click="runPayroll">
          执行月度算薪
        </n-button>
      </n-space>
    </div>

    <n-tabs type="line" animated v-model:value="tab">
      <n-tab-pane name="batches" tab="核算批次">
        <n-data-table :columns="batchCols" :data="batches" :pagination="false" />
      </n-tab-pane>
      <n-tab-pane name="profiles" tab="员工薪资档案">
        <n-data-table :columns="profileCols" :data="profiles" :pagination="false" />
      </n-tab-pane>
      <n-tab-pane name="schemes" tab="城市社保公积金方案">
        <n-data-table :columns="schemeCols" :data="schemes" :pagination="false" />
      </n-tab-pane>
    </n-tabs>

    <n-drawer v-model:show="slipDrawer" :width="960">
      <n-drawer-content :title="`${activeBatch?.monthKey || ''} 工资条明细`" closable>
        <n-data-table size="small" :columns="slipCols" :data="slips" :scroll-x="1100" :pagination="false" />
      </n-drawer-content>
    </n-drawer>

    <n-modal v-model:show="profileModal" preset="card" :title="`编辑薪资：${editingProfile?.employeeName || ''}`" style="width: 480px">
      <n-form :model="profileForm" label-placement="left" label-width="110">
        <n-form-item label="社保方案"><n-select v-model:value="profileForm.schemeId" :options="schemeOpts" /></n-form-item>
        <n-form-item label="基本工资"><n-input-number v-model:value="profileForm.baseSalary" :min="0" style="width: 100%" /></n-form-item>
        <n-form-item label="岗位津贴"><n-input-number v-model:value="profileForm.postAllowance" :min="0" style="width: 100%" /></n-form-item>
        <n-form-item label="餐补"><n-input-number v-model:value="profileForm.mealAllowance" :min="0" style="width: 100%" /></n-form-item>
        <n-form-item label="社保基数"><n-input-number v-model:value="profileForm.siBase" :min="0" style="width: 100%" /></n-form-item>
        <n-form-item label="公积金基数"><n-input-number v-model:value="profileForm.hfBase" :min="0" style="width: 100%" /></n-form-item>
        <n-form-item label="专项附加扣除/月"><n-input-number v-model:value="profileForm.specialDeduction" :min="0" style="width: 100%" /></n-form-item>
      </n-form>
      <template #footer>
        <n-space justify="end">
          <n-button @click="profileModal = false">取消</n-button>
          <n-button type="primary" @click="saveProfile">保存</n-button>
        </n-space>
      </template>
    </n-modal>
  </div>
</template>

<script setup lang="ts">
import { computed, h, onMounted, reactive, ref } from 'vue'
import {
  NButton, NDataTable, NDrawer, NDrawerContent, NForm, NFormItem, NInput, NInputNumber, NModal, NPopconfirm, NSelect, NSpace, NTabPane, NTabs, NTag,
  useMessage, type DataTableColumns
} from 'naive-ui'
import { payrollApi } from '@/api'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const message = useMessage()
const tab = ref('batches')
const month = ref(new Date().toISOString().slice(0, 7))
const running = ref(false)

const batches = ref<any[]>([])
const profiles = ref<any[]>([])
const schemes = ref<any[]>([])
const schemeOpts = computed(() => schemes.value.map((s) => ({ label: s.name, value: s.id })))

const statusMap: Record<string, { label: string; type: 'info' | 'warning' | 'success' }> = {
  DRAFT: { label: '试算中', type: 'info' },
  LOCKED: { label: '已锁定', type: 'warning' },
  PAID: { label: '已发放', type: 'success' }
}

const fmt = (v: any) => v == null ? '-' : Number(v).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })

const batchCols: DataTableColumns<any> = [
  { title: '薪资月份', key: 'monthKey', width: 100 },
  { title: '人数', key: 'empCount', width: 65 },
  { title: '应发合计', key: 'totalGross', render: (r) => `¥${fmt(r.totalGross)}` },
  { title: '个人社保', key: 'totalSiEmp', render: (r) => `¥${fmt(r.totalSiEmp)}` },
  { title: '个人公积金', key: 'totalHfEmp', render: (r) => `¥${fmt(r.totalHfEmp)}` },
  { title: '代扣个税', key: 'totalTax', render: (r) => `¥${fmt(r.totalTax)}` },
  { title: '实发合计', key: 'totalNet', render: (r) => h('strong', { style: 'color:#0e7c86' }, `¥${fmt(r.totalNet)}`) },
  { title: '状态', key: 'status', width: 85, render: (r) => h(NTag, { size: 'small', type: statusMap[r.status]?.type || 'default' }, { default: () => statusMap[r.status]?.label || r.status }) },
  {
    title: '操作', key: 'actions', width: 190,
    render: (r) => h(NSpace, { size: 6 }, {
      default: () => [
        h(NButton, { size: 'tiny', onClick: () => viewSlips(r) }, { default: () => '明细' }),
        r.status === 'DRAFT' && auth.hasPerm('payroll:lock') ? h(NPopconfirm, { onPositiveClick: async () => { await payrollApi.lockBatch(r.id); message.success('已锁定'); load() } }, {
          trigger: () => h(NButton, { size: 'tiny', type: 'warning' }, { default: () => '锁定' }),
          default: () => '锁定后不可重算，确认锁定？'
        }) : null,
        r.status === 'LOCKED' && auth.hasPerm('payroll:lock') ? h(NPopconfirm, { onPositiveClick: async () => { await payrollApi.payBatch(r.id); message.success('已发放，员工可在 H5 端查看工资条'); load() } }, {
          trigger: () => h(NButton, { size: 'tiny', type: 'primary' }, { default: () => '发放' }),
          default: () => '确认发放？员工将可自助查看电子工资条。'
        }) : null
      ]
    })
  }
]

const profileCols: DataTableColumns<any> = [
  { title: '工号', key: 'empNo', width: 100 },
  { title: '员工', key: 'employeeName', width: 95 },
  { title: '部门', key: 'deptName', width: 110 },
  { title: '城市方案', key: 'city', width: 85 },
  { title: '基本工资', key: 'baseSalary', render: (r) => `¥${fmt(r.baseSalary)}` },
  { title: '岗位+餐补', key: 'allow', render: (r) => `¥${fmt(Number(r.postAllowance) + Number(r.mealAllowance))}` },
  { title: '社保基数', key: 'siBase', render: (r) => `¥${fmt(r.siBase)}` },
  { title: '专项附加扣除', key: 'specialDeduction', render: (r) => `¥${fmt(r.specialDeduction)}` },
  {
    title: '操作', key: 'actions', width: 80,
    render: (r) => auth.hasPerm('payroll:config') ? h(NButton, { size: 'tiny', onClick: () => openProfile(r) }, { default: () => '编辑' }) : null
  }
]

const schemeCols: DataTableColumns<any> = [
  { title: '城市', key: 'city', width: 80 },
  { title: '方案名称', key: 'name' },
  { title: '社保基数范围', key: 'siRange', render: (r) => `${r.siBaseMin} ~ ${r.siBaseMax}` },
  { title: '公积金基数范围', key: 'hfRange', render: (r) => `${r.hfBaseMin} ~ ${r.hfBaseMax}` },
  { title: '养老/医疗/失业(个人)', key: 'empRates', render: (r) => `${(r.pensionEmpRate * 100).toFixed(1)}% / ${(r.medicalEmpRate * 100).toFixed(1)}% / ${(r.unempEmpRate * 100).toFixed(1)}%` },
  { title: '公积金比例(个人)', key: 'hfEmpRate', render: (r) => `${(r.hfEmpRate * 100).toFixed(1)}%` }
]

const slipDrawer = ref(false)
const activeBatch = ref<any>(null)
const slips = ref<any[]>([])
const slipCols: DataTableColumns<any> = [
  { title: '员工', key: 'employeeName', width: 90, fixed: 'left' },
  { title: '应发工资', key: 'grossPay', width: 105, render: (r) => `¥${fmt(r.grossPay)}` },
  { title: '个人社保', key: 'siEmpTotal', width: 95, render: (r) => `¥${fmt(r.siEmpTotal)}` },
  { title: '个人公积金', key: 'hfEmp', width: 95, render: (r) => `¥${fmt(r.hfEmp)}` },
  { title: '专项扣除', key: 'specialDeduction', width: 90, render: (r) => `¥${fmt(r.specialDeduction)}` },
  { title: '累计收入', key: 'cumIncome', width: 110, render: (r) => `¥${fmt(r.cumIncome)}` },
  { title: '累计应纳税额', key: 'cumTaxable', width: 110, render: (r) => `¥${fmt(r.cumTaxable)}` },
  { title: '本期个税', key: 'taxThisMonth', width: 95, render: (r) => `¥${fmt(r.taxThisMonth)}` },
  { title: '实发工资', key: 'netPay', width: 110, fixed: 'right', render: (r) => h('strong', { style: 'color:#0e7c86' }, `¥${fmt(r.netPay)}`) }
]

async function load() {
  const [b, p, s] = await Promise.all([payrollApi.batches(), payrollApi.profiles(), payrollApi.schemes()])
  batches.value = b
  profiles.value = p
  schemes.value = s
}

async function runPayroll() {
  running.value = true
  try {
    await payrollApi.runBatch(month.value)
    message.success(`${month.value} 算薪试算完成`)
    load()
  } finally {
    running.value = false
  }
}

async function viewSlips(b: any) {
  activeBatch.value = b
  slips.value = await payrollApi.slips(b.id)
  slipDrawer.value = true
}

const profileModal = ref(false)
const editingProfile = ref<any>(null)
const profileForm = reactive<any>({})
function openProfile(r: any) {
  editingProfile.value = r
  Object.assign(profileForm, { ...r })
  profileModal.value = true
}
async function saveProfile() {
  await payrollApi.saveProfile(profileForm)
  message.success('薪资档案已保存')
  profileModal.value = false
  load()
}

onMounted(load)
</script>
