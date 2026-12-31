<template>
  <div v-if="emp">
    <n-card size="small" style="margin-bottom: 14px">
      <div style="display: flex; align-items: center; justify-content: space-between; flex-wrap: wrap; gap: 12px">
        <n-space align="center" :size="16">
          <n-avatar round :size="52" :style="{ backgroundColor: '#0e7c86', fontSize: '20px' }">
            {{ emp.name.slice(0, 1) }}
          </n-avatar>
          <div>
            <n-space align="center" :size="8">
              <span style="font-size: 20px; font-weight: 600">{{ emp.name }}</span>
              <n-tag size="small">{{ emp.empNo }}</n-tag>
              <n-tag size="small" :type="EmployeeStatusMap[emp.status]?.type || 'default'">
                {{ EmployeeStatusMap[emp.status]?.label || emp.status }}
              </n-tag>
            </n-space>
            <div style="color: #666; font-size: 13px; margin-top: 4px">
              {{ emp.companyName }} · {{ emp.deptName }} · {{ emp.positionName || '-' }} · 入职 {{ emp.hireDate }}
              <span v-if="emp.companySeniority != null"> · 司龄 {{ emp.companySeniority }} 年</span>
            </div>
          </div>
        </n-space>
        <n-space :size="8">
          <n-button @click="router.back()">返回</n-button>
          <template v-if="auth.hasPerm('change:create')">
            <n-button v-if="emp.status === 'PROBATION'" type="success" @click="quickChange('REGULARIZE')">办理转正</n-button>
            <n-button v-if="emp.status === 'PROBATION' || emp.status === 'REGULAR'" @click="quickChange('TRANSFER')">调岗</n-button>
            <n-button v-if="emp.status === 'PROBATION' || emp.status === 'REGULAR'" @click="quickChange('PROMOTE')">晋升</n-button>
            <n-button v-if="emp.status !== 'RESIGNED'" type="error" @click="quickChange('RESIGN')">办理离职</n-button>
            <n-button v-if="emp.status === 'RESIGNED'" type="primary" @click="quickChange('REHIRE')">再入职</n-button>
          </template>
        </n-space>
      </div>
    </n-card>

    <n-card size="small">
      <n-tabs type="line" animated>
        <n-tab-pane name="profile" tab="基本信息">
          <div style="display: flex; justify-content: flex-end; margin-bottom: 10px" v-if="auth.hasPerm('employee:edit')">
            <n-button size="small" @click="openEdit">编辑信息</n-button>
          </div>
          <n-descriptions :column="3" bordered size="small">
            <n-descriptions-item label="姓名">{{ emp.name }}</n-descriptions-item>
            <n-descriptions-item label="性别">{{ emp.gender === 'FEMALE' ? '女' : '男' }}</n-descriptions-item>
            <n-descriptions-item label="出生日期">{{ emp.birthDate || '-' }} ({{ emp.age ?? '-' }}岁)</n-descriptions-item>
            <n-descriptions-item label="手机号">
              <n-space align="center" :size="6">
                <span>{{ revealed.mobile ?? emp.mobile }}</span>
                <n-button v-if="auth.hasPerm('employee:sensitive')" text size="tiny" type="primary" @click="reveal('mobile')">
                  {{ revealed.mobile ? '隐藏' : '查看明文' }}
                </n-button>
              </n-space>
            </n-descriptions-item>
            <n-descriptions-item label="证件号码">
              <n-space align="center" :size="6">
                <span>{{ revealed.idNumber ?? emp.idNumber }}</span>
                <n-button v-if="auth.hasPerm('employee:sensitive')" text size="tiny" type="primary" @click="reveal('idNumber')">
                  {{ revealed.idNumber ? '隐藏' : '查看明文' }}
                </n-button>
              </n-space>
            </n-descriptions-item>
            <n-descriptions-item label="工作邮箱">{{ emp.workEmail || '-' }}</n-descriptions-item>
            <n-descriptions-item label="开户银行">{{ emp.bankName || '-' }}</n-descriptions-item>
            <n-descriptions-item label="银行卡号">
              <n-space align="center" :size="6">
                <span>{{ revealed.bankAccount ?? (emp.bankAccount || '-') }}</span>
                <n-button v-if="emp.bankAccount && auth.hasPerm('employee:sensitive')" text size="tiny" type="primary" @click="reveal('bankAccount')">
                  {{ revealed.bankAccount ? '隐藏' : '查看明文' }}
                </n-button>
              </n-space>
            </n-descriptions-item>
            <n-descriptions-item label="最高学历">{{ emp.highestEducation ? EducationMap[emp.highestEducation]?.label : '-' }}</n-descriptions-item>
            <n-descriptions-item label="直属上级">{{ emp.managerName || '-' }}</n-descriptions-item>
            <n-descriptions-item label="职级">{{ emp.gradeName || '-' }}</n-descriptions-item>
            <n-descriptions-item label="工作地点">{{ emp.workLocation || '-' }}</n-descriptions-item>
            <n-descriptions-item label="现居住地" :span="3">{{ emp.currentAddress || '-' }}</n-descriptions-item>
          </n-descriptions>
        </n-tab-pane>

        <n-tab-pane name="assignments" tab="任职历史">
          <n-data-table size="small" :columns="assignCols" :data="emp.assignments" :pagination="false" />
        </n-tab-pane>

        <n-tab-pane name="changes" tab="异动时间线">
          <n-timeline>
            <n-timeline-item
              v-for="c in emp.changes"
              :key="c.id"
              :type="c.status === 'EFFECTIVE' ? 'success' : c.status === 'PENDING' ? 'info' : 'default'"
              :title="`${ChangeTypeMap[c.type]?.label || c.type} · ${c.summary || ''}`"
              :content="c.reason || ''"
              :time="`生效日期：${c.effectiveDate}（${ChangeStatusMap[c.status]?.label || c.status}）`"
            />
          </n-timeline>
        </n-tab-pane>

        <n-tab-pane name="attachments" tab="档案附件">
          <div class="filter-bar" v-if="auth.hasPerm('employee:edit')">
            <n-upload :show-file-list="false" :custom-request="uploadAtt">
              <n-button size="small" type="primary">上传附件（≤10MB）</n-button>
            </n-upload>
          </div>
          <n-data-table size="small" :columns="attCols" :data="attachments" :pagination="false" />
        </n-tab-pane>
      </n-tabs>
    </n-card>

    <!-- 编辑资料弹窗 -->
    <n-modal v-model:show="editModal" preset="card" title="编辑基本信息" style="width: 520px">
      <n-form :model="editForm" label-placement="left" label-width="96">
        <n-form-item label="工作邮箱"><n-input v-model:value="editForm.workEmail" /></n-form-item>
        <n-form-item label="个人邮箱"><n-input v-model:value="editForm.personalEmail" /></n-form-item>
        <n-form-item label="开户银行"><n-input v-model:value="editForm.bankName" /></n-form-item>
        <n-form-item label="银行卡号"><n-input v-model:value="editForm.bankAccount" placeholder="留空或含 * 不修改" /></n-form-item>
        <n-form-item label="现居住地"><n-input v-model:value="editForm.currentAddress" /></n-form-item>
        <n-form-item label="备注"><n-input v-model:value="editForm.remark" type="textarea" /></n-form-item>
      </n-form>
      <template #footer>
        <n-space justify="end">
          <n-button @click="editModal = false">取消</n-button>
          <n-button type="primary" @click="saveEdit">保存</n-button>
        </n-space>
      </template>
    </n-modal>

    <!-- 快捷异动弹窗 -->
    <n-modal v-model:show="changeModal" preset="card" :title="ChangeTypeMap[changeForm.type]?.label || '异动'" style="width: 480px">
      <n-form :model="changeForm" label-placement="left" label-width="96">
        <n-form-item label="生效日期">
          <n-date-picker v-model:formatted-value="changeForm.effectiveDate" type="date" value-format="yyyy-MM-dd" style="width: 100%" />
        </n-form-item>
        <template v-if="changeForm.type === 'TRANSFER' || changeForm.type === 'REHIRE'">
          <n-form-item label="目标法人"><n-select v-model:value="changeForm.companyId" :options="companyOpts" /></n-form-item>
          <n-form-item label="目标部门"><n-tree-select v-model:value="changeForm.deptId" :options="deptTree as any" key-field="id" label-field="name" children-field="children" /></n-form-item>
          <n-form-item label="目标岗位"><n-select v-model:value="changeForm.positionId" :options="posOpts" clearable /></n-form-item>
        </template>
        <template v-if="changeForm.type === 'PROMOTE'">
          <n-form-item label="目标职级"><n-select v-model:value="changeForm.gradeId" :options="gradeOpts" /></n-form-item>
        </template>
        <template v-if="changeForm.type === 'RESIGN'">
          <n-form-item label="离职类型"><n-select v-model:value="changeForm.resignType" :options="resignTypeOpts" /></n-form-item>
        </template>
        <n-form-item label="原因说明"><n-input v-model:value="changeForm.reason" type="textarea" /></n-form-item>
      </n-form>
      <template #footer>
        <n-space justify="end">
          <n-button @click="changeModal = false">取消</n-button>
          <n-button type="primary" @click="submitChange">提交</n-button>
        </n-space>
      </template>
    </n-modal>
  </div>
</template>

<script setup lang="ts">
import { h, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  NAvatar, NButton, NCard, NDataTable, NDatePicker, NDescriptions, NDescriptionsItem, NForm, NFormItem,
  NInput, NModal, NPopconfirm, NSelect, NSpace, NTabPane, NTabs, NTag, NTimeline, NTimelineItem,
  NTreeSelect, NUpload, useMessage, type DataTableColumns, type UploadCustomRequestOptions
} from 'naive-ui'
import { changeApi, employeeApi, orgApi } from '@/api'
import { useAuthStore } from '@/stores/auth'
import type { Attachment, EmployeeDetail, SensitiveField } from '@/types/employee'
import type { DeptNode } from '@/types/org'
import { ChangeStatusMap, ChangeTypeMap, EducationMap, EmployeeStatusMap, ResignTypeMap } from '@/utils/enums'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const message = useMessage()

const empId = Number(route.params.id)
const emp = ref<EmployeeDetail | null>(null)
const attachments = ref<Attachment[]>([])
const revealed = reactive<Partial<Record<SensitiveField, string>>>({})

const companyOpts = ref<{ label: string; value: number }[]>([])
const deptTree = ref<DeptNode[]>([])
const posOpts = ref<{ label: string; value: number }[]>([])
const gradeOpts = ref<{ label: string; value: number }[]>([])
const resignTypeOpts = Object.entries(ResignTypeMap).map(([value, v]) => ({ value, label: v.label }))

async function load() {
  emp.value = await employeeApi.detail(empId)
  attachments.value = await employeeApi.listAttachments(empId)
}

async function reveal(field: SensitiveField) {
  if (revealed[field]) {
    delete revealed[field]
    return
  }
  revealed[field] = await employeeApi.sensitive(empId, field)
  message.info('已记录查看审计日志')
}

const assignCols: DataTableColumns<any> = [
  { title: '法人主体', key: 'companyName' },
  { title: '部门', key: 'deptName' },
  { title: '岗位', key: 'positionName' },
  { title: '职级', key: 'gradeName' },
  { title: '类型', key: 'changeType', render: (r) => ChangeTypeMap[r.changeType as keyof typeof ChangeTypeMap]?.label || r.changeType },
  { title: '生效起', key: 'effectiveFrom', width: 110 },
  { title: '生效止', key: 'effectiveTo', width: 110, render: (r) => r.effectiveTo || '至今' }
]

const attCols: DataTableColumns<Attachment> = [
  { title: '文件名', key: 'fileName' },
  { title: '类别', key: 'category', width: 130 },
  { title: '大小', key: 'size', width: 100, render: (r) => `${(r.size / 1024).toFixed(1)} KB` },
  { title: '上传人', key: 'uploadedByName', width: 100 },
  {
    title: '操作', key: 'actions', width: 140,
    render: (r) => h(NSpace, { size: 6 }, {
      default: () => [
        h(NButton, { size: 'tiny', onClick: () => employeeApi.downloadAttachment(r.id, r.fileName) }, { default: () => '下载' }),
        auth.hasPerm('employee:edit') ? h(NPopconfirm, { onPositiveClick: async () => { await employeeApi.deleteAttachment(r.id); load() } }, {
          trigger: () => h(NButton, { size: 'tiny', type: 'error' }, { default: () => '删除' }),
          default: () => '确认删除该附件？'
        }) : null
      ]
    })
  }
]

async function uploadAtt(opt: UploadCustomRequestOptions) {
  if (!opt.file.file) return
  await employeeApi.uploadAttachment(empId, opt.file.file, 'OTHER')
  message.success('上传成功')
  opt.onFinish()
  attachments.value = await employeeApi.listAttachments(empId)
}

const editModal = ref(false)
const editForm = reactive<any>({})
function openEdit() {
  if (!emp.value) return
  Object.assign(editForm, {
    workEmail: emp.value.workEmail, personalEmail: emp.value.personalEmail,
    bankName: emp.value.bankName, bankAccount: '', currentAddress: emp.value.currentAddress, remark: emp.value.remark
  })
  editModal.value = true
}
async function saveEdit() {
  await employeeApi.update(empId, editForm)
  message.success('保存成功')
  editModal.value = false
  load()
}

const changeModal = ref(false)
const changeForm = reactive<any>({ type: 'REGULARIZE', effectiveDate: '', reason: '', companyId: null, deptId: null, positionId: null, gradeId: null, resignType: 'VOLUNTARY' })
async function quickChange(type: string) {
  const [cs, tr, ps, gs] = await Promise.all([
    orgApi.listCompanies(), orgApi.deptTree(), orgApi.listPositions(), orgApi.listGrades()
  ])
  companyOpts.value = cs.map((c) => ({ label: c.name, value: c.id }))
  deptTree.value = tr.flatMap((c) => c.children || [])
  posOpts.value = ps.map((p) => ({ label: p.name, value: p.id }))
  gradeOpts.value = gs.map((g) => ({ label: `${g.code} ${g.name}`, value: g.id }))
  Object.assign(changeForm, {
    type, effectiveDate: new Date().toISOString().slice(0, 10), reason: '',
    companyId: emp.value?.companyId ?? null, deptId: emp.value?.deptId ?? null,
    positionId: emp.value?.positionId ?? null, gradeId: emp.value?.gradeId ?? null, resignType: 'VOLUNTARY'
  })
  changeModal.value = true
}
async function submitChange() {
  const payload: Record<string, unknown> = {}
  if (changeForm.type === 'TRANSFER' || changeForm.type === 'REHIRE') {
    Object.assign(payload, { companyId: changeForm.companyId, deptId: changeForm.deptId, positionId: changeForm.positionId, gradeId: changeForm.gradeId, employmentType: 'FULL_TIME', probationMonths: 0 })
  } else if (changeForm.type === 'PROMOTE') {
    Object.assign(payload, { gradeId: changeForm.gradeId })
  } else if (changeForm.type === 'RESIGN') {
    Object.assign(payload, { resignType: changeForm.resignType, resignReason: changeForm.reason })
  }
  await changeApi.create({ employeeId: empId, type: changeForm.type, effectiveDate: changeForm.effectiveDate, reason: changeForm.reason, payload })
  message.success('异动已提交')
  changeModal.value = false
  load()
}

onMounted(load)
</script>
