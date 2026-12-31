<template>
  <div>
    <div class="page-header">
      <h2 class="page-title">角色与权限</h2>
      <n-button type="primary" @click="openModal()">新增角色</n-button>
    </div>
    <n-data-table :columns="cols" :data="roles" :pagination="false" />

    <n-modal v-model:show="modal" preset="card" :title="form.id ? '编辑角色' : '新增角色'" style="width: 620px">
      <n-form :model="form" label-placement="left" label-width="96">
        <n-form-item label="角色编码"><n-input v-model:value="form.code" :disabled="!!form.id" /></n-form-item>
        <n-form-item label="角色名称"><n-input v-model:value="form.name" /></n-form-item>
        <n-form-item label="描述"><n-input v-model:value="form.description" /></n-form-item>
        <n-form-item label="数据范围"><n-select v-model:value="form.dataScope" :options="scopeOpts" /></n-form-item>
        <n-form-item label="自定义部门" v-if="form.dataScope === 'CUSTOM'">
          <n-tree-select v-model:value="form.customDeptIds" :options="deptTree as any" key-field="id" label-field="name" children-field="children" multiple checkable />
        </n-form-item>
        <n-form-item label="功能权限">
          <n-checkbox-group v-model:value="form.permissions" style="width: 100%">
            <div v-for="g in permGroups" :key="g.group" style="margin-bottom: 10px">
              <div style="font-weight: 600; font-size: 13px; margin-bottom: 4px">{{ g.group }}</div>
              <n-space>
                <n-checkbox v-for="it in g.items" :key="it.code" :value="it.code" :label="it.name" />
              </n-space>
            </div>
          </n-checkbox-group>
        </n-form-item>
      </n-form>
      <template #footer>
        <n-space justify="end">
          <n-button @click="modal = false">取消</n-button>
          <n-button type="primary" @click="save">保存</n-button>
        </n-space>
      </template>
    </n-modal>
  </div>
</template>

<script setup lang="ts">
import { h, onMounted, reactive, ref } from 'vue'
import {
  NButton, NCheckbox, NCheckboxGroup, NDataTable, NForm, NFormItem, NInput, NModal, NPopconfirm, NSelect, NSpace, NTag, NTreeSelect,
  useMessage, type DataTableColumns
} from 'naive-ui'
import { orgApi, systemApi } from '@/api'
import type { PermissionGroup, Role } from '@/types/system'
import type { DeptNode } from '@/types/org'
import { DataScopeMap } from '@/utils/enums'

const message = useMessage()
const roles = ref<Role[]>([])
const permGroups = ref<PermissionGroup[]>([])
const deptTree = ref<DeptNode[]>([])
const scopeOpts = Object.entries(DataScopeMap).map(([value, v]) => ({ value, label: v.label }))

const cols: DataTableColumns<Role> = [
  { title: '编码', key: 'code', width: 140 },
  { title: '名称', key: 'name', width: 140 },
  { title: '数据范围', key: 'dataScope', width: 140, render: (r) => h(NTag, { size: 'small', type: 'info' }, { default: () => DataScopeMap[r.dataScope]?.label || r.dataScope }) },
  { title: '权限数', key: 'permissions', width: 80, render: (r) => r.permissions.length },
  { title: '用户数', key: 'userCount', width: 80 },
  { title: '描述', key: 'description', ellipsis: { tooltip: true } },
  {
    title: '操作', key: 'actions', width: 150,
    render: (r) => h(NSpace, { size: 6 }, {
      default: () => [
        h(NButton, { size: 'tiny', onClick: () => openModal(r) }, { default: () => '编辑' }),
        !r.builtin ? h(NPopconfirm, { onPositiveClick: async () => { await systemApi.deleteRole(r.id); message.success('已删除'); load() } }, {
          trigger: () => h(NButton, { size: 'tiny', type: 'error' }, { default: () => '删除' }),
          default: () => '确认删除该角色？'
        }) : null
      ]
    })
  }
]

const modal = ref(false)
const form = reactive<any>({ id: null, code: '', name: '', description: '', dataScope: 'SELF', customDeptIds: [], permissions: [] })
function openModal(r?: Role) {
  if (r) Object.assign(form, { ...r, customDeptIds: [...(r.customDeptIds || [])], permissions: [...r.permissions] })
  else Object.assign(form, { id: null, code: '', name: '', description: '', dataScope: 'DEPT_AND_CHILDREN', customDeptIds: [], permissions: [] })
  modal.value = true
}
async function save() {
  if (form.id) await systemApi.updateRole(form.id, form)
  else await systemApi.createRole(form)
  message.success('保存成功')
  modal.value = false
  load()
}
async function load() {
  roles.value = await systemApi.listRoles()
}
onMounted(async () => {
  const [pg, tr] = await Promise.all([systemApi.permissions(), orgApi.deptTree()])
  permGroups.value = pg
  deptTree.value = tr.flatMap((c) => c.children || [])
  await load()
})
</script>
