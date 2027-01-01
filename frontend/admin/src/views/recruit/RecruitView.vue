<template>
  <div>
    <div class="page-header">
      <h2 class="page-title">招聘看板</h2>
      <n-space v-if="auth.hasPerm('recruit:edit')">
        <n-button @click="openJob">发布职位</n-button>
        <n-button type="primary" @click="openCand">录入候选人</n-button>
      </n-space>
    </div>

    <n-tabs type="line" animated v-model:value="tab">
      <n-tab-pane name="kanban" tab="候选人看板">
        <div class="kanban">
          <div v-for="col in stages" :key="col.key" class="kanban-col">
            <div class="kanban-head">
              <span>{{ col.label }}</span>
              <n-tag size="small" round>{{ byStage(col.key).length }}</n-tag>
            </div>
            <div v-for="c in byStage(col.key)" :key="c.id" class="kanban-card">
              <div style="font-weight: 600">{{ c.name }}</div>
              <div style="font-size: 12px; color: #666; margin: 4px 0">{{ c.jobTitle }} · {{ c.source }}</div>
              <div v-if="c.interviewTime" style="font-size: 12px; color: #0e7c86">面试：{{ c.interviewTime }}</div>
              <n-space :size="4" style="margin-top: 8px" v-if="auth.hasPerm('recruit:edit')">
                <n-button v-if="col.next" size="tiny" @click="move(c.id, col.next)">→ {{ stageLabel(col.next) }}</n-button>
                <n-button v-if="c.stage === 'OFFER' && !c.employeeId" size="tiny" type="primary" @click="openConvert(c)">一键转入职</n-button>
              </n-space>
            </div>
          </div>
        </div>
      </n-tab-pane>
      <n-tab-pane name="jobs" tab="在招职位">
        <n-data-table :columns="jobCols" :data="jobs" :pagination="false" />
      </n-tab-pane>
    </n-tabs>

    <n-modal v-model:show="jobModal" preset="card" title="发布招聘职位" style="width: 460px">
      <n-form :model="jobForm" label-placement="left" label-width="86">
        <n-form-item label="职位名称"><n-input v-model:value="jobForm.title" /></n-form-item>
        <n-form-item label="招聘人数"><n-input-number v-model:value="jobForm.headcount" :min="1" style="width: 100%" /></n-form-item>
        <n-form-item label="薪资范围"><n-input v-model:value="jobForm.salaryRange" placeholder="如 25K-40K·15薪" /></n-form-item>
        <n-form-item label="城市"><n-input v-model:value="jobForm.city" /></n-form-item>
      </n-form>
      <template #footer><n-space justify="end"><n-button @click="jobModal = false">取消</n-button><n-button type="primary" @click="saveJob">发布</n-button></n-space></template>
    </n-modal>

    <n-modal v-model:show="candModal" preset="card" title="录入候选人" style="width: 460px">
      <n-form :model="candForm" label-placement="left" label-width="86">
        <n-form-item label="应聘职位"><n-select v-model:value="candForm.jobId" :options="jobOpts" /></n-form-item>
        <n-form-item label="姓名"><n-input v-model:value="candForm.name" /></n-form-item>
        <n-form-item label="手机号"><n-input v-model:value="candForm.mobile" /></n-form-item>
        <n-form-item label="来源"><n-input v-model:value="candForm.source" /></n-form-item>
      </n-form>
      <template #footer><n-space justify="end"><n-button @click="candModal = false">取消</n-button><n-button type="primary" @click="saveCand">保存</n-button></n-space></template>
    </n-modal>

    <n-modal v-model:show="convModal" preset="card" :title="`Offer 转入职：${activeCand?.name || ''}`" style="width: 460px">
      <n-form :model="convForm" label-placement="left" label-width="96">
        <n-form-item label="法人主体"><n-select v-model:value="convForm.companyId" :options="companyOpts" /></n-form-item>
        <n-form-item label="入职部门"><n-tree-select v-model:value="convForm.deptId" :options="deptTree as any" key-field="id" label-field="name" children-field="children" /></n-form-item>
        <n-form-item label="18位身份证"><n-input v-model:value="convForm.idNumber" /></n-form-item>
        <n-form-item label="试用期(月)"><n-input-number v-model:value="convForm.probationMonths" :min="0" :max="6" style="width: 100%" /></n-form-item>
      </n-form>
      <template #footer><n-space justify="end"><n-button @click="convModal = false">取消</n-button><n-button type="primary" @click="submitConvert">确认入职</n-button></n-space></template>
    </n-modal>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { NButton, NDataTable, NForm, NFormItem, NInput, NInputNumber, NModal, NSelect, NSpace, NTabPane, NTabs, NTag, NTreeSelect, useMessage, type DataTableColumns } from 'naive-ui'
import { orgApi, recruitApi } from '@/api'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const message = useMessage()
const tab = ref('kanban')
const jobs = ref<any[]>([])
const candidates = ref<any[]>([])
const companyOpts = ref<any[]>([])
const deptTree = ref<any[]>([])
const jobOpts = computed(() => jobs.value.map((j) => ({ label: j.title, value: j.id })))

const stages = [
  { key: 'APPLIED', label: '新投递', next: 'SCREENING' },
  { key: 'SCREENING', label: '初筛', next: 'INTERVIEW' },
  { key: 'INTERVIEW', label: '面试中', next: 'OFFER' },
  { key: 'OFFER', label: '待入职 Offer', next: '' },
  { key: 'HIRED', label: '已入职', next: '' }
]
const stageLabel = (k: string) => stages.find((s) => s.key === k)?.label || k
const byStage = (k: string) => candidates.value.filter((c) => c.stage === k)

const jobCols: DataTableColumns<any> = [
  { title: '职位名称', key: 'title' },
  { title: '城市', key: 'city', width: 90 },
  { title: '薪资范围', key: 'salaryRange', width: 150 },
  { title: '招聘人数', key: 'headcount', width: 90 },
  { title: '候选人数', key: 'candidateCount', width: 90 },
  { title: '状态', key: 'status', width: 90 }
]

async function load() {
  const [js, cs] = await Promise.all([recruitApi.jobs(), recruitApi.candidates()])
  jobs.value = js
  candidates.value = cs
}
async function move(id: number, stage: string) {
  await recruitApi.moveStage(id, stage)
  message.success('已更新阶段')
  load()
}

const jobModal = ref(false)
const jobForm = reactive({ title: '', headcount: 1, salaryRange: '', city: '上海' })
function openJob() { jobModal.value = true }
async function saveJob() { await recruitApi.createJob(jobForm); message.success('已发布'); jobModal.value = false; load() }

const candModal = ref(false)
const candForm = reactive<any>({ jobId: null, name: '', mobile: '', source: 'BOSS' })
function openCand() { candForm.jobId = jobs.value[0]?.id ?? null; candModal.value = true }
async function saveCand() { await recruitApi.createCandidate(candForm); message.success('已录入'); candModal.value = false; load() }

const convModal = ref(false)
const activeCand = ref<any>(null)
const convForm = reactive<any>({ companyId: null, deptId: null, idNumber: '', probationMonths: 3 })
async function openConvert(c: any) {
  activeCand.value = c
  const [cs, tr] = await Promise.all([orgApi.listCompanies(), orgApi.deptTree()])
  companyOpts.value = cs.map((x: any) => ({ label: x.name, value: x.id }))
  deptTree.value = tr.flatMap((x: any) => x.children || [])
  convForm.companyId = companyOpts.value[0]?.value ?? null
  convModal.value = true
}
async function submitConvert() {
  const res = await recruitApi.convertOnboard(activeCand.value.id, convForm)
  message.success(`已一键入职，工号 ${res.empNo}`)
  convModal.value = false
  load()
}

onMounted(load)
</script>

<style scoped>
.kanban { display: grid; grid-template-columns: repeat(5, minmax(180px, 1fr)); gap: 12px; overflow-x: auto; }
.kanban-col { background: rgba(14, 124, 134, 0.05); border-radius: 10px; padding: 10px; min-height: 260px; }
.kanban-head { display: flex; justify-content: space-between; align-items: center; font-weight: 600; font-size: 13px; margin-bottom: 10px; }
.kanban-card { background: var(--n-color, #fff); border-radius: 8px; padding: 10px; margin-bottom: 8px; box-shadow: 0 1px 4px rgba(0,0,0,0.06); }
</style>
