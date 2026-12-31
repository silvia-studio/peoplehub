<template>
  <div>
    <div class="page-header">
      <h2 class="page-title">员工花名册</h2>
      <n-space>
        <n-button v-if="auth.hasPerm('employee:import')" @click="openImport">批量导入</n-button>
        <n-button v-if="auth.hasPerm('employee:export')" @click="exportXlsx">导出 Excel</n-button>
        <n-button v-if="auth.hasPerm('employee:create')" type="primary" @click="openOnboard">办理入职</n-button>
      </n-space>
    </div>

    <div class="filter-bar">
      <n-input v-model:value="query.keyword" placeholder="搜索姓名 / 工号 / 手机号" clearable style="width: 220px" @keyup.enter="search" />
      <n-select v-model:value="query.companyId" :options="companyOpts" placeholder="法人主体" clearable style="width: 180px" @update:value="search" />
      <n-tree-select v-model:value="query.deptId" :options="deptTree as any" key-field="id" label-field="name" children-field="children" placeholder="部门（含下级）" clearable style="width: 180px" @update:value="search" />
      <n-select v-model:value="query.status" :options="statusOpts" placeholder="状态（默认在职）" multiple clearable style="width: 200px" @update:value="search" />
      <n-select v-model:value="query.employmentType" :options="empTypeOpts" placeholder="用工类型" clearable style="width: 130px" @update:value="search" />
      <n-button @click="search">查询</n-button>
      <n-button quaternary @click="reset">重置</n-button>
    </div>

    <n-data-table remote :columns="columns" :data="rows" :loading="loading" :pagination="pagination" :scroll-x="1200" />

    <!-- 办理入职抽屉 -->
    <n-drawer v-model:show="onboardShow" :width="560">
      <n-drawer-content title="办理新员工入职" closable>
        <n-form :model="form" label-placement="left" label-width="96">
          <n-divider title-placement="left">基本信息</n-divider>
          <n-form-item label="姓名 *"><n-input v-model:value="form.name" /></n-form-item>
          <n-form-item label="证件类型"><n-select v-model:value="form.idType" :options="idTypeOpts" /></n-form-item>
          <n-form-item label="证件号码 *">
            <n-input v-model:value="form.idNumber" placeholder="18 位身份证自动识别出生日期与性别" @blur="autoFillFromId" />
          </n-form-item>
          <n-form-item label="性别 *">
            <n-radio-group v-model:value="form.gender">
              <n-radio value="MALE">男</n-radio>
              <n-radio value="FEMALE">女</n-radio>
            </n-radio-group>
          </n-form-item>
          <n-form-item label="出生日期">
            <n-date-picker v-model:formatted-value="form.birthDate" type="date" value-format="yyyy-MM-dd" style="width: 100%" />
          </n-form-item>
          <n-form-item label="手机号 *"><n-input v-model:value="form.mobile" /></n-form-item>
          <n-form-item label="工作邮箱"><n-input v-model:value="form.workEmail" /></n-form-item>
          <n-form-item label="最高学历"><n-select v-model:value="form.highestEducation" :options="eduOpts" clearable /></n-form-item>

          <n-divider title-placement="left">任职信息</n-divider>
          <n-form-item label="法人主体 *"><n-select v-model:value="form.companyId" :options="companyOpts" /></n-form-item>
          <n-form-item label="部门 *"><n-tree-select v-model:value="form.deptId" :options="deptTree as any" key-field="id" label-field="name" children-field="children" /></n-form-item>
          <n-form-item label="岗位"><n-select v-model:value="form.positionId" :options="posOpts" clearable /></n-form-item>
          <n-form-item label="职级"><n-select v-model:value="form.gradeId" :options="gradeOpts" clearable /></n-form-item>
          <n-form-item label="用工类型"><n-select v-model:value="form.employmentType" :options="empTypeOpts" /></n-form-item>
          <n-form-item label="入职日期 *">
            <n-date-picker v-model:formatted-value="form.hireDate" type="date" value-format="yyyy-MM-dd" style="width: 100%" />
          </n-form-item>
          <n-form-item label="试用期（月）"><n-input-number v-model:value="form.probationMonths" :min="0" :max="6" style="width: 100%" /></n-form-item>
          <n-form-item label="工作地点"><n-input v-model:value="form.workLocation" /></n-form-item>
        </n-form>
        <template #footer>
          <n-space justify="end">
            <n-button @click="onboardShow = false">取消</n-button>
            <n-button type="primary" :loading="saving" @click="submitOnboard">确认入职</n-button>
          </n-space>
        </template>
      </n-drawer-content>
    </n-drawer>

    <!-- 批量导入弹窗 -->
    <n-modal v-model:show="importModal" preset="card" title="批量导入员工" style="width: 680px">
      <n-space vertical :size="12">
        <n-space align="center">
          <n-button @click="employeeApi.importTemplate()">1. 下载导入模板</n-button>
          <n-upload :show-file-list="false" :custom-request="handlePreviewUpload" accept=".xlsx,.xls">
            <n-button type="primary">2. 上传 Excel 预览校验</n-button>
          </n-upload>
        </n-space>
        <template v-if="preview">
          <n-alert :type="preview.invalidCount > 0 ? 'warning' : 'success'">
            共 {{ preview.total }} 行：通过 {{ preview.validCount }} 行，异常 {{ preview.invalidCount }} 行（仅导入校验通过的行）。
          </n-alert>
          <n-data-table size="small" :max-height="260" :columns="previewCols" :data="preview.rows" :pagination="false" />
        </template>
      </n-space>
      <template #footer>
        <n-space justify="end">
          <n-button @click="importModal = false">取消</n-button>
          <n-button type="primary" :disabled="!preview || preview.validCount === 0" :loading="committing" @click="commitImport">
            确认导入 ({{ preview?.validCount ?? 0 }} 人)
          </n-button>
        </n-space>
      </template>
    </n-modal>
  </div>
</template>

<script setup lang="ts">
import { computed, h, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import {
  NAlert, NButton, NDataTable, NDatePicker, NDivider, NDrawer, NDrawerContent, NForm, NFormItem,
  NInput, NInputNumber, NModal, NRadio, NRadioGroup, NSelect, NSpace, NTag, NTreeSelect, NUpload,
  useMessage, type DataTableColumns, type UploadCustomRequestOptions
} from 'naive-ui'
import { employeeApi, orgApi } from '@/api'
import { useAuthStore } from '@/stores/auth'
import type { EmployeeRecord, ImportPreview } from '@/types/employee'
import type { DeptNode } from '@/types/org'
import { EducationMap, EmployeeStatusMap, EmploymentTypeMap, IdTypeMap } from '@/utils/enums'
import { parseIdCard } from '@/utils/validators'

const router = useRouter()
const auth = useAuthStore()
const message = useMessage()

const loading = ref(false)
const rows = ref<EmployeeRecord[]>([])
const total = ref(0)
const query = reactive({
  keyword: '', companyId: null as number | null, deptId: null as number | null,
  status: [] as string[], employmentType: null as string | null, page: 1, size: 20
})

const companyOpts = ref<{ label: string; value: number }[]>([])
const deptTree = ref<DeptNode[]>([])
const posOpts = ref<{ label: string; value: number }[]>([])
const gradeOpts = ref<{ label: string; value: number }[]>([])

const statusOpts = Object.entries(EmployeeStatusMap).map(([value, v]) => ({ value, label: v.label }))
const empTypeOpts = Object.entries(EmploymentTypeMap).map(([value, v]) => ({ value, label: v.label }))
const idTypeOpts = Object.entries(IdTypeMap).map(([value, v]) => ({ value, label: v.label }))
const eduOpts = Object.entries(EducationMap).map(([value, v]) => ({ value, label: v.label }))

const pagination = computed(() => ({
  page: query.page, pageSize: query.size, itemCount: total.value,
  showSizePicker: true, pageSizes: [10, 20, 50],
  onChange: (p: number) => { query.page = p; load() },
  onUpdatePageSize: (s: number) => { query.size = s; query.page = 1; load() }
}))

async function load() {
  loading.value = true
  try {
    const res = await employeeApi.list(query)
    rows.value = res.records
    total.value = res.total
  } finally {
    loading.value = false
  }
}
function search() { query.page = 1; load() }
function reset() {
  Object.assign(query, { keyword: '', companyId: null, deptId: null, status: [], employmentType: null, page: 1 })
  load()
}
function exportXlsx() {
  employeeApi.exportExcel(query)
}

const columns: DataTableColumns<EmployeeRecord> = [
  { title: '工号', key: 'empNo', width: 105, fixed: 'left' },
  {
    title: '姓名', key: 'name', width: 100, fixed: 'left',
    render: (r) => h(NButton, { text: true, type: 'primary', onClick: () => router.push(`/employees/${r.id}`) }, { default: () => r.name })
  },
  { title: '性别', key: 'gender', width: 65, render: (r) => r.gender === 'FEMALE' ? '女' : '男' },
  { title: '手机号', key: 'mobile', width: 125 },
  { title: '法人主体', key: 'companyName', width: 180, ellipsis: { tooltip: true } },
  { title: '部门', key: 'deptName', width: 120 },
  { title: '岗位', key: 'positionName', width: 120 },
  { title: '职级', key: 'gradeName', width: 120 },
  {
    title: '状态', key: 'status', width: 90,
    render: (r) => h(NTag, { size: 'small', type: EmployeeStatusMap[r.status]?.type || 'default' }, { default: () => EmployeeStatusMap[r.status]?.label || r.status })
  },
  { title: '用工类型', key: 'employmentType', width: 95, render: (r) => EmploymentTypeMap[r.employmentType]?.label || r.employmentType },
  { title: '入职日期', key: 'hireDate', width: 110 },
  { title: '工作地点', key: 'workLocation', width: 90 }
]

// Onboard
const onboardShow = ref(false)
const saving = ref(false)
const form = reactive<any>({
  name: '', idType: 'ID_CARD', idNumber: '', gender: 'MALE', birthDate: null, mobile: '', workEmail: '',
  highestEducation: 'BACHELOR', companyId: null, deptId: null, positionId: null, gradeId: null,
  employmentType: 'FULL_TIME', hireDate: new Date().toISOString().slice(0, 10), probationMonths: 3, workLocation: '上海'
})

function openOnboard() {
  Object.assign(form, {
    name: '', idType: 'ID_CARD', idNumber: '', gender: 'MALE', birthDate: null, mobile: '', workEmail: '',
    highestEducation: 'BACHELOR', companyId: companyOpts.value[0]?.value ?? null, deptId: null,
    positionId: null, gradeId: null, employmentType: 'FULL_TIME',
    hireDate: new Date().toISOString().slice(0, 10), probationMonths: 3, workLocation: '上海'
  })
  onboardShow.value = true
}
function autoFillFromId() {
  if (form.idType === 'ID_CARD' && form.idNumber) {
    const parsed = parseIdCard(form.idNumber)
    if (parsed) {
      form.birthDate = parsed.birthDate
      form.gender = parsed.gender
    }
  }
}
async function submitOnboard() {
  saving.value = true
  try {
    const detail = await employeeApi.onboard(form)
    message.success(`已办理入职，工号 ${detail.empNo}`)
    onboardShow.value = false
    load()
  } finally {
    saving.value = false
  }
}

// Import
const importModal = ref(false)
const preview = ref<ImportPreview | null>(null)
const committing = ref(false)
const previewCols: DataTableColumns<any> = [
  { title: '行号', key: 'rowNo', width: 65 },
  { title: '姓名', key: 'name', width: 90 },
  { title: '手机号', key: 'mobile', width: 120 },
  { title: '部门', key: 'deptName', width: 120 },
  {
    title: '校验结果', key: 'errors',
    render: (r) => r.errors?.length
      ? h('span', { style: 'color: #d9363e; font-size: 12px' }, r.errors.join('；'))
      : h(NTag, { size: 'small', type: 'success' }, { default: () => '通过' })
  }
]
function openImport() { preview.value = null; importModal.value = true }
async function handlePreviewUpload(opt: UploadCustomRequestOptions) {
  if (!opt.file.file) return
  preview.value = await employeeApi.importPreview(opt.file.file)
  opt.onFinish()
}
async function commitImport() {
  if (!preview.value) return
  committing.value = true
  try {
    const res = await employeeApi.importCommit(preview.value.token)
    message.success(`成功导入 ${res.imported} 名员工`)
    importModal.value = false
    load()
  } finally {
    committing.value = false
  }
}

onMounted(async () => {
  const [cs, tr, ps, gs] = await Promise.all([
    orgApi.listCompanies(), orgApi.deptTree(), orgApi.listPositions(), orgApi.listGrades()
  ])
  companyOpts.value = cs.map((c) => ({ label: c.name, value: c.id }))
  deptTree.value = tr.flatMap((c) => c.children || [])
  posOpts.value = ps.map((p) => ({ label: p.name, value: p.id }))
  gradeOpts.value = gs.map((g) => ({ label: `${g.code} ${g.name}`, value: g.id }))
  await load()
})
</script>
