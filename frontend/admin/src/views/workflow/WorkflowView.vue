<template>
  <div>
    <div class="page-header">
      <h2 class="page-title">审批中心</h2>
      <n-button secondary size="small" @click="loadAll">刷新</n-button>
    </div>

    <n-tabs type="line" animated v-model:value="tab">
      <n-tab-pane name="todo" :tab="`我的待办 (${todos.length})`">
        <n-data-table :columns="todoCols" :data="todos" :pagination="false" />
      </n-tab-pane>
      <n-tab-pane name="done" tab="我的已办">
        <n-data-table :columns="doneCols" :data="dones" :pagination="false" />
      </n-tab-pane>
      <n-tab-pane name="mine" tab="我发起的">
        <n-data-table :columns="mineCols" :data="mines" :pagination="false" />
      </n-tab-pane>
      <n-tab-pane v-if="auth.hasPerm('workflow:config')" name="tpl" tab="流程模板配置">
        <n-data-table :columns="tplCols" :data="templates" :pagination="false" />
      </n-tab-pane>
    </n-tabs>

    <n-modal v-model:show="actModal" preset="card" :title="actType === 'APPROVE' ? '同意审批' : '驳回审批'" style="width: 440px">
      <n-form label-placement="top">
        <n-form-item label="审批意见">
          <n-input v-model:value="actComment" type="textarea" placeholder="可选填写审批意见" />
        </n-form-item>
      </n-form>
      <template #footer>
        <n-space justify="end">
          <n-button @click="actModal = false">取消</n-button>
          <n-button :type="actType === 'APPROVE' ? 'primary' : 'error'" @click="submitAct">确认</n-button>
        </n-space>
      </template>
    </n-modal>

    <n-modal v-model:show="tplModal" preset="card" :title="`编辑流程：${editingTpl?.name || ''}`" style="width: 600px">
      <n-space vertical :size="10">
        <div v-for="(s, idx) in tplSteps" :key="idx" style="display: flex; gap: 8px; align-items: center">
          <span style="width: 24px">{{ idx + 1 }}.</span>
          <n-input v-model:value="s.label" placeholder="节点名称" style="width: 150px" />
          <n-select v-model:value="s.type" :options="stepTypeOpts" style="width: 130px" />
          <n-input v-if="s.type === 'ROLE'" v-model:value="s.roleCode" placeholder="角色编码如 HR_MANAGER" style="width: 150px" />
          <n-input-number v-model:value="s.minDays" placeholder="≥天数条件" clearable style="width: 110px" />
          <n-button size="tiny" type="error" @click="tplSteps.splice(idx, 1)">删</n-button>
        </div>
        <n-button size="small" dashed @click="tplSteps.push({ label: '新节点', type: 'ROLE', roleCode: 'HR_MANAGER', minDays: null })">+ 添加审批节点</n-button>
      </n-space>
      <template #footer>
        <n-space justify="end">
          <n-button @click="tplModal = false">取消</n-button>
          <n-button type="primary" @click="saveTpl">保存模板</n-button>
        </n-space>
      </template>
    </n-modal>
  </div>
</template>

<script setup lang="ts">
import { h, onMounted, ref } from 'vue'
import {
  NButton, NDataTable, NForm, NFormItem, NInput, NInputNumber, NModal, NPopconfirm, NSelect, NSpace, NTabPane, NTabs, NTag,
  useMessage, type DataTableColumns
} from 'naive-ui'
import { workflowApi } from '@/api'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const message = useMessage()
const tab = ref('todo')

const todos = ref<any[]>([])
const dones = ref<any[]>([])
const mines = ref<any[]>([])
const templates = ref<any[]>([])

const statusMap: Record<string, { label: string; type: 'info' | 'success' | 'error' | 'default' }> = {
  PENDING: { label: '审批中', type: 'info' },
  APPROVED: { label: '已通过', type: 'success' },
  REJECTED: { label: '已驳回', type: 'error' },
  WITHDRAWN: { label: '已撤回', type: 'default' },
  TRANSFERRED: { label: '已转交', type: 'default' }
}

const stepTypeOpts = [
  { label: '直属上级', value: 'DIRECT_MANAGER' },
  { label: '部门负责人', value: 'DEPT_MANAGER' },
  { label: '指定角色', value: 'ROLE' }
]

async function loadAll() {
  const [td, dn, mn, tp] = await Promise.all([
    workflowApi.tasks('todo'),
    workflowApi.tasks('done'),
    workflowApi.myInstances(),
    workflowApi.templates()
  ])
  todos.value = td
  dones.value = dn
  mines.value = mn
  templates.value = tp
}

const actModal = ref(false)
const actType = ref<'APPROVE' | 'REJECT'>('APPROVE')
const actTaskId = ref<number | null>(null)
const actComment = ref('')
function openAct(id: number, type: 'APPROVE' | 'REJECT') {
  actTaskId.value = id
  actType.value = type
  actComment.value = ''
  actModal.value = true
}
async function submitAct() {
  if (!actTaskId.value) return
  if (actType.value === 'APPROVE') await workflowApi.approve(actTaskId.value, actComment.value)
  else await workflowApi.reject(actTaskId.value, actComment.value)
  message.success('处理完成')
  actModal.value = false
  loadAll()
}

const todoCols: DataTableColumns<any> = [
  { title: '审批标题', key: 'title' },
  { title: '发起人', key: 'applicantName', width: 120 },
  { title: '当前节点', key: 'stepName', width: 140 },
  { title: '创建时间', key: 'createdAt', width: 165 },
  {
    title: '操作', key: 'actions', width: 150,
    render: (r) => h(NSpace, { size: 6 }, {
      default: () => [
        h(NButton, { size: 'tiny', type: 'primary', onClick: () => openAct(r.id, 'APPROVE') }, { default: () => '同意' }),
        h(NButton, { size: 'tiny', type: 'error', onClick: () => openAct(r.id, 'REJECT') }, { default: () => '驳回' })
      ]
    })
  }
]

const doneCols: DataTableColumns<any> = [
  { title: '审批标题', key: 'title' },
  { title: '节点', key: 'stepName', width: 130 },
  { title: '结果', key: 'status', width: 90, render: (r) => h(NTag, { size: 'small', type: statusMap[r.status]?.type || 'default' }, { default: () => statusMap[r.status]?.label || r.status }) },
  { title: '意见', key: 'comment', ellipsis: { tooltip: true } },
  { title: '处理时间', key: 'actedAt', width: 165 }
]

const mineCols: DataTableColumns<any> = [
  { title: '审批标题', key: 'title' },
  { title: '类型', key: 'templateCode', width: 110 },
  { title: '状态', key: 'status', width: 90, render: (r) => h(NTag, { size: 'small', type: statusMap[r.status]?.type || 'default' }, { default: () => statusMap[r.status]?.label || r.status }) },
  { title: '发起时间', key: 'createdAt', width: 165 },
  {
    title: '操作', key: 'actions', width: 90,
    render: (r) => r.status === 'PENDING' ? h(NPopconfirm, { onPositiveClick: async () => { await workflowApi.withdraw(r.id); message.success('已撤回'); loadAll() } }, {
      trigger: () => h(NButton, { size: 'tiny', type: 'warning' }, { default: () => '撤回' }),
      default: () => '确认撤回该审批单？'
    }) : null
  }
]

const tplModal = ref(false)
const editingTpl = ref<any>(null)
const tplSteps = ref<any[]>([])
const tplCols: DataTableColumns<any> = [
  { title: '编码', key: 'code', width: 110 },
  { title: '名称', key: 'name', width: 140 },
  { title: '说明', key: 'description' },
  { title: '节点数', key: 'steps', width: 80, render: (r) => r.steps?.length || 0 },
  {
    title: '操作', key: 'actions', width: 90,
    render: (r) => h(NButton, { size: 'tiny', onClick: () => { editingTpl.value = r; tplSteps.value = JSON.parse(JSON.stringify(r.steps || [])); tplModal.value = true } }, { default: () => '配置' })
  }
]
async function saveTpl() {
  if (!editingTpl.value) return
  await workflowApi.updateTemplate(editingTpl.value.id, { ...editingTpl.value, steps: tplSteps.value })
  message.success('模板已保存')
  tplModal.value = false
  loadAll()
}

onMounted(loadAll)
</script>
