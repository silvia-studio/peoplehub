<template>
  <div>
    <div class="page-header">
      <h2 class="page-title">假期管理</h2>
      <n-space>
        <n-button v-if="auth.hasPerm('leave:manage')" @click="grantAnnual">一键发放本年法定年假</n-button>
        <n-button v-if="auth.hasPerm('leave:apply')" type="primary" @click="openApply">发起请假</n-button>
      </n-space>
    </div>

    <n-tabs type="line" animated v-model:value="tab">
      <n-tab-pane name="requests" tab="请假记录">
        <n-data-table :columns="reqCols" :data="requests" :pagination="false" />
      </n-tab-pane>
      <n-tab-pane name="balances" tab="假期余额">
        <n-data-table :columns="balCols" :data="balances" :pagination="false" />
      </n-tab-pane>
    </n-tabs>

    <n-modal v-model:show="applyModal" preset="card" title="发起请假申请" style="width: 480px">
      <n-form :model="form" label-placement="left" label-width="96">
        <n-form-item label="请假员工"><n-select v-model:value="form.employeeId" :options="empOpts" filterable /></n-form-item>
        <n-form-item label="假期类型"><n-select v-model:value="form.leaveTypeCode" :options="typeOpts" /></n-form-item>
        <n-form-item label="开始日期">
          <n-date-picker v-model:formatted-value="form.startDate" type="date" value-format="yyyy-MM-dd" style="width: 65%" />
          <n-select v-model:value="form.startHalf" :options="halfOpts" style="width: 35%; margin-left: 6px" />
        </n-form-item>
        <n-form-item label="结束日期">
          <n-date-picker v-model:formatted-value="form.endDate" type="date" value-format="yyyy-MM-dd" style="width: 65%" />
          <n-select v-model:value="form.endHalf" :options="halfOpts" style="width: 35%; margin-left: 6px" />
        </n-form-item>
        <n-form-item label="请假原因"><n-input v-model:value="form.reason" type="textarea" /></n-form-item>
      </n-form>
      <template #footer>
        <n-space justify="end">
          <n-button @click="applyModal = false">取消</n-button>
          <n-button type="primary" @click="submitApply">提交审批</n-button>
        </n-space>
      </template>
    </n-modal>
  </div>
</template>

<script setup lang="ts">
import { h, onMounted, reactive, ref } from 'vue'
import {
  NButton, NDataTable, NDatePicker, NForm, NFormItem, NInput, NModal, NSelect, NSpace, NTabPane, NTabs, NTag,
  useMessage, type DataTableColumns
} from 'naive-ui'
import { employeeApi, leaveApi } from '@/api'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const message = useMessage()
const tab = ref('requests')
const requests = ref<any[]>([])
const balances = ref<any[]>([])
const typeOpts = ref<{ label: string; value: string }[]>([])
const empOpts = ref<{ label: string; value: number }[]>([])
const halfOpts = [{ label: '上午', value: 'AM' }, { label: '下午', value: 'PM' }]

const statusMap: Record<string, { label: string; type: 'info' | 'success' | 'error' | 'default' }> = {
  PENDING: { label: '审批中', type: 'info' },
  APPROVED: { label: '已通过', type: 'success' },
  REJECTED: { label: '已驳回', type: 'error' },
  WITHDRAWN: { label: '已撤回', type: 'default' }
}

const reqCols: DataTableColumns<any> = [
  { title: '员工', key: 'employeeName', width: 120 },
  { title: '部门', key: 'deptName', width: 120 },
  { title: '假期类型', key: 'leaveTypeName', width: 95 },
  { title: '起止日期', key: 'range', width: 220, render: (r) => `${r.startDate}(${r.startHalf === 'AM' ? '上' : '下'}) ~ ${r.endDate}(${r.endHalf === 'AM' ? '上' : '下'})` },
  { title: '天数', key: 'days', width: 70 },
  { title: '原因', key: 'reason', ellipsis: { tooltip: true } },
  { title: '状态', key: 'status', width: 90, render: (r) => h(NTag, { size: 'small', type: statusMap[r.status]?.type || 'default' }, { default: () => statusMap[r.status]?.label || r.status }) }
]

const balCols: DataTableColumns<any> = [
  { title: '工号', key: 'empNo', width: 105 },
  { title: '员工', key: 'employeeName', width: 110 },
  { title: '部门', key: 'deptName', width: 120 },
  { title: '假期类型', key: 'leaveTypeName', width: 100 },
  { title: '年度', key: 'year', width: 75 },
  { title: '总额度(天)', key: 'totalDays', width: 100 },
  { title: '已用', key: 'usedDays', width: 75 },
  { title: '冻结(审批中)', key: 'frozenDays', width: 110 },
  { title: '可用余额', key: 'availableDays', width: 90, render: (r) => h('strong', { style: 'color:#0e7c86' }, r.availableDays) }
]

async function load() {
  const [rs, bs, ts] = await Promise.all([leaveApi.requests(), leaveApi.balances(), leaveApi.types()])
  requests.value = rs
  balances.value = bs
  typeOpts.value = ts.map((t: any) => ({ label: t.name, value: t.code }))
}

async function grantAnnual() {
  const res = await leaveApi.grantAnnual()
  message.success(`已为 ${res.granted} 名员工发放法定年假`)
  load()
}

const applyModal = ref(false)
const form = reactive<any>({ employeeId: null, leaveTypeCode: 'ANNUAL', startDate: '', endDate: '', startHalf: 'AM', endHalf: 'PM', reason: '' })
async function openApply() {
  const es = await employeeApi.options('', 100)
  empOpts.value = es.map((o) => ({ label: `${o.name} (${o.empNo})`, value: o.id }))
  const today = new Date().toISOString().slice(0, 10)
  Object.assign(form, { employeeId: empOpts.value[0]?.value ?? null, leaveTypeCode: 'ANNUAL', startDate: today, endDate: today, startHalf: 'AM', endHalf: 'PM', reason: '' })
  applyModal.value = true
}
async function submitApply() {
  await leaveApi.apply(form)
  message.success('请假申请已提交，进入审批流')
  applyModal.value = false
  load()
}

onMounted(load)
</script>
