<template>
  <div>
    <div class="page-header">
      <h2 class="page-title">组织架构</h2>
    </div>

    <n-tabs type="line" animated v-model:value="tab">
      <n-tab-pane name="dept" tab="部门架构">
        <n-grid :cols="12" :x-gap="14" :y-gap="14" responsive="screen" item-responsive>
          <n-gi span="12 m:4">
            <n-card size="small" title="组织树">
              <template #header-extra>
                <n-button v-if="auth.hasPerm('org:edit')" size="tiny" type="primary" @click="openDeptModal()">新增部门</n-button>
              </template>
              <n-tree
                block-line
                default-expand-all
                :data="treeData"
                key-field="id"
                label-field="label"
                children-field="children"
                :selected-keys="selectedNode ? [selectedNode.id] : []"
                @update:selected-keys="onSelectNode"
              />
            </n-card>
          </n-gi>

          <n-gi span="12 m:8">
            <n-card size="small" :title="selectedNode ? selectedNode.name : '请选择左侧节点'">
              <template #header-extra v-if="selectedNode && selectedNode.type === 'DEPT' && auth.hasPerm('org:edit')">
                <n-space :size="6">
                  <n-button size="tiny" @click="openDeptModal(selectedNode)">编辑</n-button>
                  <n-button size="tiny" @click="openMoveModal(selectedNode)">移动</n-button>
                  <n-popconfirm @positive-click="removeDept(selectedNode.id)">
                    <template #trigger><n-button size="tiny" type="error">删除</n-button></template>
                    确认删除部门「{{ selectedNode.name }}」？
                  </n-popconfirm>
                </n-space>
              </template>
              <n-descriptions v-if="selectedNode" :column="3" size="small" bordered style="margin-bottom: 14px">
                <n-descriptions-item label="编码">{{ selectedNode.code }}</n-descriptions-item>
                <n-descriptions-item label="负责人">{{ selectedNode.managerName || '-' }}</n-descriptions-item>
                <n-descriptions-item label="在职人数 / 编制">
                  {{ selectedNode.employeeCount }} / {{ selectedNode.headcountBudget ?? '-' }}
                </n-descriptions-item>
              </n-descriptions>
              <n-data-table size="small" :columns="deptEmpCols" :data="deptEmps" :loading="deptEmpLoading" :pagination="false" />
            </n-card>
          </n-gi>
        </n-grid>
      </n-tab-pane>

      <n-tab-pane name="company" tab="法人主体">
        <div class="filter-bar" style="justify-content: flex-end">
          <n-button v-if="auth.hasPerm('org:edit')" type="primary" @click="openCompanyModal()">新增法人主体</n-button>
        </div>
        <n-data-table :columns="companyCols" :data="companies" :pagination="false" />
      </n-tab-pane>

      <n-tab-pane name="position" tab="岗位管理">
        <div class="filter-bar">
          <n-input v-model:value="posFilter.keyword" placeholder="搜索岗位名称/编码" clearable style="width: 220px" @keyup.enter="loadPositions" />
          <n-select v-model:value="posFilter.category" :options="categoryOpts" placeholder="岗位序列" clearable style="width: 140px" @update:value="loadPositions" />
          <n-button @click="loadPositions">查询</n-button>
          <n-button v-if="auth.hasPerm('org:edit')" type="primary" style="margin-left: auto" @click="openPosModal()">新增岗位</n-button>
        </div>
        <n-data-table :columns="posCols" :data="positions" :pagination="false" />
      </n-tab-pane>

      <n-tab-pane name="grade" tab="职级体系">
        <div class="filter-bar" style="justify-content: flex-end">
          <n-button v-if="auth.hasPerm('org:edit')" type="primary" @click="openGradeModal()">新增职级</n-button>
        </div>
        <n-data-table :columns="gradeCols" :data="grades" :pagination="false" />
      </n-tab-pane>
    </n-tabs>

    <!-- 法人主体弹窗 -->
    <n-modal v-model:show="companyModal" preset="card" :title="companyForm.id ? '编辑法人主体' : '新增法人主体'" style="width: 520px">
      <n-form :model="companyForm" label-placement="left" label-width="110">
        <n-form-item label="编码"><n-input v-model:value="companyForm.code" /></n-form-item>
        <n-form-item label="名称"><n-input v-model:value="companyForm.name" /></n-form-item>
        <n-form-item label="简称"><n-input v-model:value="companyForm.shortName" /></n-form-item>
        <n-form-item label="统一社会信用代码"><n-input v-model:value="companyForm.creditCode" /></n-form-item>
        <n-form-item label="法定代表人"><n-input v-model:value="companyForm.legalPerson" /></n-form-item>
        <n-form-item label="注册地址"><n-input v-model:value="companyForm.address" /></n-form-item>
        <n-form-item label="排序"><n-input-number v-model:value="companyForm.sort" style="width: 100%" /></n-form-item>
      </n-form>
      <template #footer>
        <n-space justify="end">
          <n-button @click="companyModal = false">取消</n-button>
          <n-button type="primary" @click="saveCompany">保存</n-button>
        </n-space>
      </template>
    </n-modal>

    <!-- 部门弹窗 -->
    <n-modal v-model:show="deptModal" preset="card" :title="deptForm.id ? '编辑部门' : '新增部门'" style="width: 480px">
      <n-form :model="deptForm" label-placement="left" label-width="96">
        <n-form-item label="所属法人">
          <n-select v-model:value="deptForm.companyId" :options="companyOpts" :disabled="!!deptForm.id" />
        </n-form-item>
        <n-form-item label="上级部门" v-if="!deptForm.id">
          <n-tree-select v-model:value="deptForm.parentId" :options="deptOnlyTree(deptForm.companyId) as any" key-field="id" label-field="name" children-field="children" clearable placeholder="不选则为顶级部门" />
        </n-form-item>
        <n-form-item label="部门编码"><n-input v-model:value="deptForm.code" /></n-form-item>
        <n-form-item label="部门名称"><n-input v-model:value="deptForm.name" /></n-form-item>
        <n-form-item label="负责人">
          <n-select v-model:value="deptForm.managerId" :options="empOpts" filterable clearable placeholder="搜索员工" />
        </n-form-item>
        <n-form-item label="编制人数"><n-input-number v-model:value="deptForm.headcountBudget" :min="0" style="width: 100%" /></n-form-item>
        <n-form-item label="排序"><n-input-number v-model:value="deptForm.sort" style="width: 100%" /></n-form-item>
      </n-form>
      <template #footer>
        <n-space justify="end">
          <n-button @click="deptModal = false">取消</n-button>
          <n-button type="primary" @click="saveDept">保存</n-button>
        </n-space>
      </template>
    </n-modal>

    <!-- 移动部门弹窗 -->
    <n-modal v-model:show="moveModal" preset="card" title="移动部门" style="width: 420px">
      <n-form label-placement="left" label-width="96">
        <n-form-item label="新上级部门">
          <n-tree-select v-model:value="moveTarget" :options="deptOnlyTree(selectedNode?.companyId) as any" key-field="id" label-field="name" children-field="children" clearable placeholder="不选则移动到顶级" />
        </n-form-item>
      </n-form>
      <template #footer>
        <n-space justify="end">
          <n-button @click="moveModal = false">取消</n-button>
          <n-button type="primary" @click="submitMove">确认移动</n-button>
        </n-space>
      </template>
    </n-modal>

    <!-- 岗位弹窗 -->
    <n-modal v-model:show="posModal" preset="card" :title="posForm.id ? '编辑岗位' : '新增岗位'" style="width: 460px">
      <n-form :model="posForm" label-placement="left" label-width="86">
        <n-form-item label="编码"><n-input v-model:value="posForm.code" /></n-form-item>
        <n-form-item label="名称"><n-input v-model:value="posForm.name" /></n-form-item>
        <n-form-item label="序列"><n-select v-model:value="posForm.category" :options="categoryOpts" /></n-form-item>
        <n-form-item label="描述"><n-input v-model:value="posForm.description" type="textarea" /></n-form-item>
      </n-form>
      <template #footer>
        <n-space justify="end">
          <n-button @click="posModal = false">取消</n-button>
          <n-button type="primary" @click="savePos">保存</n-button>
        </n-space>
      </template>
    </n-modal>

    <!-- 职级弹窗 -->
    <n-modal v-model:show="gradeModal" preset="card" :title="gradeForm.id ? '编辑职级' : '新增职级'" style="width: 440px">
      <n-form :model="gradeForm" label-placement="left" label-width="86">
        <n-form-item label="编码"><n-input v-model:value="gradeForm.code" placeholder="如 P5" /></n-form-item>
        <n-form-item label="名称"><n-input v-model:value="gradeForm.name" placeholder="如 高级工程师" /></n-form-item>
        <n-form-item label="序列"><n-select v-model:value="gradeForm.sequence" :options="categoryOpts" /></n-form-item>
        <n-form-item label="等级"><n-input-number v-model:value="gradeForm.level" :min="1" style="width: 100%" /></n-form-item>
      </n-form>
      <template #footer>
        <n-space justify="end">
          <n-button @click="gradeModal = false">取消</n-button>
          <n-button type="primary" @click="saveGrade">保存</n-button>
        </n-space>
      </template>
    </n-modal>
  </div>
</template>

<script setup lang="ts">
import { computed, h, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import {
  NButton, NCard, NDataTable, NDescriptions, NDescriptionsItem, NForm, NFormItem, NGi, NGrid,
  NInput, NInputNumber, NModal, NPopconfirm, NSelect, NSpace, NTabPane, NTabs, NTag, NTree, NTreeSelect,
  useMessage, type DataTableColumns
} from 'naive-ui'
import { employeeApi, orgApi } from '@/api'
import { useAuthStore } from '@/stores/auth'
import type { Company, DeptNode, Grade, Position } from '@/types/org'
import type { EmployeeRecord } from '@/types/employee'
import { EmployeeStatusMap, PositionCategoryMap } from '@/utils/enums'

const router = useRouter()
const auth = useAuthStore()
const message = useMessage()

const tab = ref('dept')
const companies = ref<Company[]>([])
const forest = ref<DeptNode[]>([])
const positions = ref<Position[]>([])
const grades = ref<Grade[]>([])
const empOpts = ref<{ label: string; value: number }[]>([])

const selectedNode = ref<DeptNode | null>(null)
const deptEmps = ref<EmployeeRecord[]>([])
const deptEmpLoading = ref(false)

const posFilter = reactive({ keyword: '', category: null as string | null })
const categoryOpts = Object.entries(PositionCategoryMap).map(([value, v]) => ({ value, label: `${value} ${v.label}` }))
const companyOpts = computed(() => companies.value.map((c) => ({ label: c.name, value: c.id })))

function decorateTree(nodes: DeptNode[]): any[] {
  return nodes.map((n) => ({
    ...n,
    label: `${n.name} (${n.employeeCount})`,
    children: n.children?.length ? decorateTree(n.children) : undefined
  }))
}
const treeData = computed(() => decorateTree(forest.value))

function findNode(nodes: DeptNode[], id: number): DeptNode | null {
  for (const n of nodes) {
    if (n.id === id) return n
    if (n.children?.length) {
      const f = findNode(n.children, id)
      if (f) return f
    }
  }
  return null
}

function deptOnlyTree(companyId?: number | null): DeptNode[] {
  const root = forest.value.find((c) => c.companyId === companyId)
  return root?.children || []
}

async function onSelectNode(keys: Array<string | number>) {
  if (!keys.length) return
  const node = findNode(forest.value, Number(keys[0]))
  selectedNode.value = node
  if (!node) return
  deptEmpLoading.value = true
  try {
    const params = node.type === 'COMPANY' ? { companyId: node.companyId, size: 100 } : { deptId: node.id, size: 100 }
    const res = await employeeApi.list(params)
    deptEmps.value = res.records
  } finally {
    deptEmpLoading.value = false
  }
}

async function loadAll() {
  const [cs, tr, gr] = await Promise.all([orgApi.listCompanies(), orgApi.deptTree(), orgApi.listGrades()])
  companies.value = cs
  forest.value = tr
  grades.value = gr
  await loadPositions()
  const opts = await employeeApi.options('', 100)
  empOpts.value = opts.map((o) => ({ label: `${o.name} (${o.empNo})`, value: o.id }))
  if (!selectedNode.value && forest.value.length) {
    onSelectNode([forest.value[0].id])
  }
}

async function loadPositions() {
  positions.value = await orgApi.listPositions({
    keyword: posFilter.keyword || undefined,
    category: posFilter.category || undefined
  })
}

onMounted(loadAll)

const deptEmpCols: DataTableColumns<EmployeeRecord> = [
  { title: '工号', key: 'empNo', width: 105 },
  {
    title: '姓名', key: 'name', width: 100,
    render: (r) => h(NButton, { text: true, type: 'primary', onClick: () => router.push(`/employees/${r.id}`) }, { default: () => r.name })
  },
  { title: '部门', key: 'deptName' },
  { title: '岗位', key: 'positionName' },
  { title: '职级', key: 'gradeName' },
  {
    title: '状态', key: 'status', width: 90,
    render: (r) => h(NTag, { size: 'small', type: EmployeeStatusMap[r.status]?.type || 'default' }, { default: () => EmployeeStatusMap[r.status]?.label || r.status })
  }
]

const companyCols: DataTableColumns<Company> = [
  { title: '编码', key: 'code', width: 110 },
  { title: '法人名称', key: 'name' },
  { title: '简称', key: 'shortName', width: 120 },
  { title: '信用代码', key: 'creditCode', width: 190 },
  { title: '法定代表人', key: 'legalPerson', width: 110 },
  { title: '在职人数', key: 'employeeCount', width: 90 },
  {
    title: '操作', key: 'actions', width: 130,
    render: (r) => auth.hasPerm('org:edit') ? h(NSpace, { size: 6 }, {
      default: () => [
        h(NButton, { size: 'tiny', onClick: () => openCompanyModal(r) }, { default: () => '编辑' }),
        h(NPopconfirm, { onPositiveClick: () => deleteCompany(r.id) }, {
          trigger: () => h(NButton, { size: 'tiny', type: 'error' }, { default: () => '删除' }),
          default: () => '确认删除该法人主体？'
        })
      ]
    }) : null
  }
]

const posCols: DataTableColumns<Position> = [
  { title: '编码', key: 'code', width: 120 },
  { title: '岗位名称', key: 'name' },
  { title: '序列', key: 'category', width: 100, render: (r) => `${r.category} ${PositionCategoryMap[r.category]?.label || ''}` },
  { title: '所属部门', key: 'deptName' },
  { title: '描述', key: 'description', ellipsis: { tooltip: true } },
  {
    title: '操作', key: 'actions', width: 130,
    render: (r) => auth.hasPerm('org:edit') ? h(NSpace, { size: 6 }, {
      default: () => [
        h(NButton, { size: 'tiny', onClick: () => openPosModal(r) }, { default: () => '编辑' }),
        h(NPopconfirm, { onPositiveClick: () => deletePos(r.id) }, {
          trigger: () => h(NButton, { size: 'tiny', type: 'error' }, { default: () => '删除' }),
          default: () => '确认删除该岗位？'
        })
      ]
    }) : null
  }
]

const gradeCols: DataTableColumns<Grade> = [
  { title: '编码', key: 'code', width: 100 },
  { title: '名称', key: 'name' },
  { title: '序列', key: 'sequence', width: 120, render: (r) => `${r.sequence} ${PositionCategoryMap[r.sequence]?.label || ''}` },
  { title: '等级', key: 'level', width: 80 },
  {
    title: '操作', key: 'actions', width: 130,
    render: (r) => auth.hasPerm('org:edit') ? h(NSpace, { size: 6 }, {
      default: () => [
        h(NButton, { size: 'tiny', onClick: () => openGradeModal(r) }, { default: () => '编辑' }),
        h(NPopconfirm, { onPositiveClick: () => deleteGrade(r.id) }, {
          trigger: () => h(NButton, { size: 'tiny', type: 'error' }, { default: () => '删除' }),
          default: () => '确认删除该职级？'
        })
      ]
    }) : null
  }
]

// Modals
const companyModal = ref(false)
const companyForm = reactive<any>({ id: null, code: '', name: '', shortName: '', creditCode: '', legalPerson: '', address: '', sort: 0 })
function openCompanyModal(r?: Company) {
  Object.assign(companyForm, r ? { ...r } : { id: null, code: '', name: '', shortName: '', creditCode: '', legalPerson: '', address: '', sort: 0 })
  companyModal.value = true
}
async function saveCompany() {
  if (companyForm.id) await orgApi.updateCompany(companyForm.id, companyForm)
  else await orgApi.createCompany(companyForm)
  message.success('保存成功')
  companyModal.value = false
  await loadAll()
}
async function deleteCompany(id: number) {
  await orgApi.deleteCompany(id)
  message.success('已删除')
  await loadAll()
}

const deptModal = ref(false)
const deptForm = reactive<any>({ id: null, companyId: null, parentId: null, code: '', name: '', managerId: null, headcountBudget: null, sort: 0 })
function openDeptModal(r?: DeptNode) {
  if (r) {
    Object.assign(deptForm, { id: r.id, companyId: r.companyId, parentId: r.parentId, code: r.code, name: r.name, managerId: r.managerId, headcountBudget: r.headcountBudget, sort: r.sort })
  } else {
    Object.assign(deptForm, {
      id: null,
      companyId: selectedNode.value?.companyId ?? companies.value[0]?.id ?? null,
      parentId: selectedNode.value?.type === 'DEPT' ? selectedNode.value.id : null,
      code: '', name: '', managerId: null, headcountBudget: null, sort: 0
    })
  }
  deptModal.value = true
}
async function saveDept() {
  const payload = { ...deptForm, parentId: deptForm.parentId || 0 }
  if (deptForm.id) await orgApi.updateDept(deptForm.id, payload)
  else await orgApi.createDept(payload)
  message.success('保存成功')
  deptModal.value = false
  await loadAll()
}
async function removeDept(id: number) {
  await orgApi.deleteDept(id)
  message.success('已删除')
  selectedNode.value = null
  await loadAll()
}

const moveModal = ref(false)
const moveTarget = ref<number | null>(null)
function openMoveModal(r: DeptNode) {
  moveTarget.value = r.parentId || null
  moveModal.value = true
}
async function submitMove() {
  if (!selectedNode.value) return
  await orgApi.moveDept(selectedNode.value.id, moveTarget.value || 0)
  message.success('移动成功')
  moveModal.value = false
  await loadAll()
}

const posModal = ref(false)
const posForm = reactive<any>({ id: null, code: '', name: '', category: 'P', description: '' })
function openPosModal(r?: Position) {
  Object.assign(posForm, r ? { ...r } : { id: null, code: '', name: '', category: 'P', description: '' })
  posModal.value = true
}
async function savePos() {
  if (posForm.id) await orgApi.updatePosition(posForm.id, posForm)
  else await orgApi.createPosition(posForm)
  message.success('保存成功')
  posModal.value = false
  await loadPositions()
}
async function deletePos(id: number) {
  await orgApi.deletePosition(id)
  message.success('已删除')
  await loadPositions()
}

const gradeModal = ref(false)
const gradeForm = reactive<any>({ id: null, code: '', name: '', sequence: 'P', level: 4 })
function openGradeModal(r?: Grade) {
  Object.assign(gradeForm, r ? { ...r } : { id: null, code: '', name: '', sequence: 'P', level: 4 })
  gradeModal.value = true
}
async function saveGrade() {
  if (gradeForm.id) await orgApi.updateGrade(gradeForm.id, gradeForm)
  else await orgApi.createGrade(gradeForm)
  message.success('保存成功')
  gradeModal.value = false
  grades.value = await orgApi.listGrades()
}
async function deleteGrade(id: number) {
  await orgApi.deleteGrade(id)
  message.success('已删除')
  grades.value = await orgApi.listGrades()
}
</script>
