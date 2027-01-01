<template>
  <div>
    <div class="page-header">
      <h2 class="page-title">考勤管理</h2>
      <n-space>
        <n-input v-model:value="month" placeholder="yyyy-MM" style="width: 110px" @keyup.enter="load" />
        <n-button v-if="auth.hasPerm('attendance:punch')" @click="openPunch">模拟打卡</n-button>
        <n-button v-if="auth.hasPerm('attendance:punch')" @click="openOt">申请加班</n-button>
        <n-button v-if="auth.hasPerm('attendance:manage')" type="primary" @click="recalculate">重算月报</n-button>
        <n-button v-if="auth.hasPerm('attendance:manage')" :type="isLocked ? 'warning' : 'default'" @click="toggleLock">
          {{ isLocked ? '解锁月报' : '锁定月报' }}
        </n-button>
      </n-space>
    </div>

    <n-tabs type="line" animated v-model:value="tab">
      <n-tab-pane name="monthly" tab="月度汇总">
        <n-data-table :columns="monthlyCols" :data="monthly" :pagination="false" />
      </n-tab-pane>
      <n-tab-pane name="daily" tab="每日明细">
        <n-data-table :columns="dailyCols" :data="daily" :pagination="{ pageSize: 20 }" />
      </n-tab-pane>
      <n-tab-pane name="overtime" tab="加班记录">
        <n-data-table :columns="otCols" :data="overtimes" :pagination="false" />
      </n-tab-pane>
      <n-tab-pane name="holiday" tab="法定节假日">
        <n-data-table :columns="holidayCols" :data="holidays" :pagination="false" />
      </n-tab-pane>
    </n-tabs>

    <n-modal v-model:show="punchModal" preset="card" title="考勤打卡" style="width: 420px">
      <n-form :model="punchForm" label-placement="left" label-width="80">
        <n-form-item label="员工"><n-select v-model:value="punchForm.employeeId" :options="empOpts" filterable /></n-form-item>
        <n-form-item label="类型"><n-select v-model:value="punchForm.punchType" :options="[{ label: '上班', value: 'IN' }, { label: '下班', value: 'OUT' }]" /></n-form-item>
        <n-form-item label="备注"><n-input v-model:value="punchForm.remark" /></n-form-item>
      </n-form>
      <template #footer>
        <n-space justify="end">
          <n-button @click="punchModal = false">取消</n-button>
          <n-button type="primary" @click="submitPunch">打卡</n-button>
        </n-space>
      </template>
    </n-modal>

    <n-modal v-model:show="otModal" preset="card" title="申请加班" style="width: 440px">
      <n-form :model="otForm" label-placement="left" label-width="90">
        <n-form-item label="员工"><n-select v-model:value="otForm.employeeId" :options="empOpts" filterable /></n-form-item>
        <n-form-item label="加班日期"><n-date-picker v-model:formatted-value="otForm.workDate" type="date" value-format="yyyy-MM-dd" style="width: 100%" /></n-form-item>
        <n-form-item label="时长(小时)"><n-input-number v-model:value="otForm.hours" :min="0.5" :step="0.5" style="width: 100%" /></n-form-item>
        <n-form-item label="补偿方式"><n-select v-model:value="otForm.compType" :options="[{ label: '转调休(8h=1天)', value: 'COMP_OFF' }, { label: '计加班费', value: 'PAY' }]" /></n-form-item>
        <n-form-item label="原因"><n-input v-model:value="otForm.reason" type="textarea" /></n-form-item>
      </n-form>
      <template #footer>
        <n-space justify="end">
          <n-button @click="otModal = false">取消</n-button>
          <n-button type="primary" @click="submitOt">提交审批</n-button>
        </n-space>
      </template>
    </n-modal>
  </div>
</template>

<script setup lang="ts">
import { computed, h, onMounted, reactive, ref } from 'vue'
import {
  NButton, NDataTable, NDatePicker, NForm, NFormItem, NInput, NInputNumber, NModal, NSelect, NSpace, NTabPane, NTabs, NTag,
  useMessage, type DataTableColumns
} from 'naive-ui'
import { attendanceApi, employeeApi } from '@/api'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const message = useMessage()
const tab = ref('monthly')
const month = ref(new Date().toISOString().slice(0, 7))
const monthly = ref<any[]>([])
const daily = ref<any[]>([])
const overtimes = ref<any[]>([])
const holidays = ref<any[]>([])
const empOpts = ref<{ label: string; value: number }[]>([])

const isLocked = computed(() => monthly.value.length > 0 && monthly.value.some((m) => m.locked))

const dailyStatusMap: Record<string, { label: string; type: 'success' | 'warning' | 'error' | 'info' | 'default' }> = {
  NORMAL: { label: '正常', type: 'success' },
  LATE: { label: '迟到', type: 'warning' },
  EARLY: { label: '早退', type: 'warning' },
  ABSENT: { label: '缺勤', type: 'error' },
  LEAVE: { label: '请假', type: 'info' },
  REST: { label: '休息日', type: 'default' },
  HOLIDAY: { label: '节假日', type: 'default' }
}

const monthlyCols: DataTableColumns<any> = [
  { title: '工号', key: 'empNo', width: 105 },
  { title: '员工', key: 'employeeName', width: 105 },
  { title: '部门', key: 'deptName', width: 120 },
  { title: '应出勤(天)', key: 'shouldDays', width: 95 },
  { title: '实出勤', key: 'actualDays', width: 80 },
  { title: '迟到(次)', key: 'lateCount', width: 85 },
  { title: '缺勤(天)', key: 'absentDays', width: 85 },
  { title: '请假(天)', key: 'leaveDays', width: 85 },
  { title: '加班(h)', key: 'overtimeHours', width: 85 },
  { title: '状态', key: 'locked', width: 85, render: (r) => h(NTag, { size: 'small', type: r.locked ? 'warning' : 'success' }, { default: () => r.locked ? '已锁定' : '待锁定' }) }
]

const dailyCols: DataTableColumns<any> = [
  { title: '日期', key: 'workDate', width: 110 },
  { title: '员工', key: 'employeeName', width: 100 },
  { title: '部门', key: 'deptName', width: 110 },
  { title: '签到', key: 'firstIn', width: 80, render: (r) => r.firstIn || '-' },
  { title: '签退', key: 'lastOut', width: 80, render: (r) => r.lastOut || '-' },
  { title: '状态', key: 'status', width: 85, render: (r) => h(NTag, { size: 'small', type: dailyStatusMap[r.status]?.type || 'default' }, { default: () => dailyStatusMap[r.status]?.label || r.status }) },
  { title: '迟到(分)', key: 'lateMinutes', width: 80 },
  { title: '加班(h)', key: 'overtimeHours', width: 80 }
]

const otCols: DataTableColumns<any> = [
  { title: '员工', key: 'employeeName', width: 110 },
  { title: '日期', key: 'workDate', width: 110 },
  { title: '时长(h)', key: 'hours', width: 85 },
  { title: '补偿方式', key: 'compType', width: 110, render: (r) => r.compType === 'COMP_OFF' ? '转调休' : '加班费' },
  { title: '原因', key: 'reason', ellipsis: { tooltip: true } },
  { title: '状态', key: 'status', width: 90 }
]

const holidayCols: DataTableColumns<any> = [
  { title: '日期', key: 'holidayDate', width: 130 },
  { title: '名称', key: 'name', width: 140 },
  { title: '类型', key: 'type', render: (r) => r.type === 'HOLIDAY' ? '法定节假日' : '调休上班' }
]

async function load() {
  const [m, d, o, h] = await Promise.all([
    attendanceApi.monthly(month.value),
    attendanceApi.daily(month.value),
    attendanceApi.overtimes(),
    attendanceApi.holidays(Number(month.value.slice(0, 4)))
  ])
  monthly.value = m
  daily.value = d
  overtimes.value = o
  holidays.value = h
}

async function recalculate() {
  const res = await attendanceApi.recalculate(month.value)
  message.success(`已完成 ${res.processed} 名员工的月度考勤核算`)
  load()
}

async function toggleLock() {
  await attendanceApi.lockMonthly(month.value, !isLocked.value)
  message.success(isLocked.value ? '已解锁月报' : '已锁定月报，可供算薪使用')
  load()
}

const punchModal = ref(false)
const punchForm = reactive<any>({ employeeId: null, punchType: 'IN', remark: '' })
async function openPunch() {
  const es = await employeeApi.options('', 100)
  empOpts.value = es.map((o) => ({ label: `${o.name} (${o.empNo})`, value: o.id }))
  punchForm.employeeId = empOpts.value[0]?.value ?? null
  punchModal.value = true
}
async function submitPunch() {
  await attendanceApi.punch(punchForm)
  message.success('打卡成功')
  punchModal.value = false
}

const otModal = ref(false)
const otForm = reactive<any>({ employeeId: null, workDate: new Date().toISOString().slice(0, 10), hours: 2, compType: 'COMP_OFF', reason: '' })
async function openOt() {
  const es = await employeeApi.options('', 100)
  empOpts.value = es.map((o) => ({ label: `${o.name} (${o.empNo})`, value: o.id }))
  otForm.employeeId = empOpts.value[0]?.value ?? null
  otModal.value = true
}
async function submitOt() {
  await attendanceApi.applyOvertime(otForm)
  message.success('加班申请已提交审批')
  otModal.value = false
  load()
}

onMounted(load)
</script>
