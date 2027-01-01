<template>
  <div>
    <div class="page-header">
      <h2 class="page-title">绩效考核</h2>
      <n-button v-if="auth.hasPerm('perf:manage')" type="primary" @click="cycleModal = true">发起新考核周期</n-button>
    </div>

    <n-tabs type="line" animated v-model:value="tab">
      <n-tab-pane name="reviews" tab="考核评审单">
        <n-data-table :columns="reviewCols" :data="reviews" :pagination="false" />
      </n-tab-pane>
      <n-tab-pane name="cycles" tab="考核周期">
        <n-data-table :columns="cycleCols" :data="cycles" :pagination="false" />
      </n-tab-pane>
    </n-tabs>

    <n-modal v-model:show="cycleModal" preset="card" title="发起绩效考核周期" style="width: 440px">
      <n-form :model="cycleForm" label-placement="left" label-width="86">
        <n-form-item label="周期名称"><n-input v-model:value="cycleForm.name" placeholder="如 2027 Q1 季度绩效" /></n-form-item>
        <n-form-item label="类型"><n-select v-model:value="cycleForm.period" :options="[{ label: '季度', value: '季度' }, { label: '半年度', value: '半年度' }, { label: '年度', value: '年度' }]" /></n-form-item>
      </n-form>
      <template #footer><n-space justify="end"><n-button @click="cycleModal = false">取消</n-button><n-button type="primary" @click="saveCycle">创建并生成考核单</n-button></n-space></template>
    </n-modal>

    <n-modal v-model:show="evalModal" preset="card" :title="`${evalMode === 'self' ? '员工自评' : '上级评分'}：${activeRev?.employeeName || ''}`" style="width: 460px">
      <n-form :model="evalForm" label-placement="left" label-width="86">
        <template v-if="evalMode === 'self'">
          <n-form-item label="自评总结"><n-input v-model:value="evalForm.selfSummary" type="textarea" /></n-form-item>
          <n-form-item label="自评得分"><n-input-number v-model:value="evalForm.selfScore" :min="0" :max="100" style="width: 100%" /></n-form-item>
        </template>
        <template v-else>
          <n-form-item label="上级评语"><n-input v-model:value="evalForm.managerComment" type="textarea" /></n-form-item>
          <n-form-item label="上级得分"><n-input-number v-model:value="evalForm.managerScore" :min="0" :max="100" style="width: 100%" /></n-form-item>
          <n-form-item label="绩效等级"><n-select v-model:value="evalForm.finalGrade" :options="['S','A','B','C','D'].map(g => ({ label: g, value: g }))" /></n-form-item>
        </template>
      </n-form>
      <template #footer><n-space justify="end"><n-button @click="evalModal = false">取消</n-button><n-button type="primary" @click="submitEval">提交</n-button></n-space></template>
    </n-modal>
  </div>
</template>

<script setup lang="ts">
import { h, onMounted, reactive, ref } from 'vue'
import { NButton, NDataTable, NForm, NFormItem, NInput, NInputNumber, NModal, NSelect, NSpace, NTabPane, NTabs, NTag, useMessage, type DataTableColumns } from 'naive-ui'
import { perfApi } from '@/api'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const message = useMessage()
const tab = ref('reviews')
const cycles = ref<any[]>([])
const reviews = ref<any[]>([])

const statusMap: Record<string, { label: string; type: 'info' | 'warning' | 'success' }> = {
  SELF_EVAL: { label: '待自评', type: 'info' },
  MANAGER_EVAL: { label: '待上级评', type: 'warning' },
  DONE: { label: '已完成', type: 'success' }
}

const cycleCols: DataTableColumns<any> = [
  { title: '考核周期', key: 'name' },
  { title: '类型', key: 'period', width: 90 },
  { title: '考核单数', key: 'reviewCount', width: 95 },
  { title: '状态', key: 'status', width: 90 }
]

const reviewCols: DataTableColumns<any> = [
  { title: '周期', key: 'cycleName', width: 150 },
  { title: '员工', key: 'employeeName', width: 100 },
  { title: '部门', key: 'deptName', width: 110 },
  { title: '自评得分', key: 'selfScore', width: 85, render: (r) => r.selfScore ?? '-' },
  { title: '上级得分', key: 'managerScore', width: 85, render: (r) => r.managerScore ?? '-' },
  { title: '等级', key: 'finalGrade', width: 70, render: (r) => r.finalGrade ? h(NTag, { size: 'small', type: r.finalGrade === 'S' || r.finalGrade === 'A' ? 'success' : 'info' }, { default: () => r.finalGrade }) : '-' },
  { title: '状态', key: 'status', width: 95, render: (r) => h(NTag, { size: 'small', type: statusMap[r.status]?.type || 'default' }, { default: () => statusMap[r.status]?.label || r.status }) },
  {
    title: '操作', key: 'actions', width: 150,
    render: (r) => h(NSpace, { size: 6 }, {
      default: () => [
        r.status === 'SELF_EVAL' ? h(NButton, { size: 'tiny', onClick: () => openEval(r, 'self') }, { default: () => '自评' }) : null,
        r.status === 'MANAGER_EVAL' && auth.hasPerm('perf:manage') ? h(NButton, { size: 'tiny', type: 'primary', onClick: () => openEval(r, 'manager') }, { default: () => '评分' }) : null
      ]
    })
  }
]

const cycleModal = ref(false)
const cycleForm = reactive({ name: '', period: '季度' })
async function saveCycle() { await perfApi.createCycle(cycleForm); message.success('已创建'); cycleModal.value = false; load() }

const evalModal = ref(false)
const evalMode = ref<'self' | 'manager'>('self')
const activeRev = ref<any>(null)
const evalForm = reactive<any>({ selfSummary: '', selfScore: 85, managerComment: '', managerScore: 88, finalGrade: 'B' })
function openEval(r: any, m: 'self' | 'manager') { activeRev.value = r; evalMode.value = m; evalModal.value = true }
async function submitEval() {
  if (evalMode.value === 'self') await perfApi.selfEval(activeRev.value.id, evalForm)
  else await perfApi.managerEval(activeRev.value.id, evalForm)
  message.success('提交成功')
  evalModal.value = false
  load()
}

async function load() {
  const [cs, rs] = await Promise.all([perfApi.cycles(), perfApi.reviews()])
  cycles.value = cs
  reviews.value = rs
}
onMounted(load)
</script>
