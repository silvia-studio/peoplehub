<template>
  <div>
    <div class="page-header">
      <h2 class="page-title">多租户管理（SaaS）</h2>
      <n-button type="primary" @click="modal = true">新增租户</n-button>
    </div>
    <n-data-table :columns="cols" :data="rows" :pagination="false" />

    <n-modal v-model:show="modal" preset="card" title="开通新租户" style="width: 460px">
      <n-form :model="form" label-placement="left" label-width="96">
        <n-form-item label="租户编码"><n-input v-model:value="form.code" placeholder="如 ACME" /></n-form-item>
        <n-form-item label="企业名称"><n-input v-model:value="form.name" /></n-form-item>
        <n-form-item label="套餐"><n-select v-model:value="form.planCode" :options="[{ label: 'FREE 免费版', value: 'FREE' }, { label: 'PRO 专业版', value: 'PRO' }, { label: 'ENTERPRISE 企业版', value: 'ENTERPRISE' }]" /></n-form-item>
        <n-form-item label="人数配额"><n-input-number v-model:value="form.maxEmployees" :min="10" style="width: 100%" /></n-form-item>
        <n-form-item label="联系人"><n-input v-model:value="form.contactName" /></n-form-item>
      </n-form>
      <template #footer><n-space justify="end"><n-button @click="modal = false">取消</n-button><n-button type="primary" @click="save">开通</n-button></n-space></template>
    </n-modal>
  </div>
</template>

<script setup lang="ts">
import { h, onMounted, reactive, ref } from 'vue'
import { NButton, NDataTable, NForm, NFormItem, NInput, NInputNumber, NModal, NSelect, NSpace, NTag, useMessage, type DataTableColumns } from 'naive-ui'
import { tenantApi } from '@/api'

const message = useMessage()
const rows = ref<any[]>([])
const modal = ref(false)
const form = reactive({ code: '', name: '', planCode: 'PRO', maxEmployees: 200, contactName: '' })

const cols: DataTableColumns<any> = [
  { title: '编码', key: 'code', width: 110 },
  { title: '企业名称', key: 'name' },
  { title: '套餐', key: 'planCode', width: 120, render: (r) => h(NTag, { size: 'small', type: r.planCode === 'ENTERPRISE' ? 'success' : 'info' }, { default: () => r.planCode }) },
  { title: '人数配额', key: 'quota', width: 140, render: (r) => `${r.activeEmployees} / ${r.maxEmployees}` },
  { title: '联系人', key: 'contactName', width: 110 },
  { title: '到期日', key: 'expireDate', width: 120 },
  { title: '状态', key: 'status', width: 80, render: (r) => h(NTag, { size: 'small', type: r.status === 1 ? 'success' : 'error' }, { default: () => r.status === 1 ? '正常' : '停用' }) }
]

async function load() { rows.value = await tenantApi.list() }
async function save() { await tenantApi.create(form); message.success('租户已开通'); modal.value = false; load() }
onMounted(load)
</script>
