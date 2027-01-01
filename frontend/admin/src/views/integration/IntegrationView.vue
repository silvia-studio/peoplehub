<template>
  <div>
    <div class="page-header">
      <h2 class="page-title">飞书 / 钉钉 / 企业微信集成</h2>
      <n-button type="primary" @click="modal = true">新增机器人 Webhook</n-button>
    </div>

    <n-tabs type="line" animated v-model:value="tab">
      <n-tab-pane name="configs" tab="机器人配置">
        <n-data-table :columns="cfgCols" :data="configs" :pagination="false" />
      </n-tab-pane>
      <n-tab-pane name="logs" tab="投递日志">
        <n-data-table :columns="logCols" :data="logs" :pagination="{ pageSize: 20 }" />
      </n-tab-pane>
    </n-tabs>

    <n-modal v-model:show="modal" preset="card" title="新增 IM Webhook" style="width: 480px">
      <n-form :model="form" label-placement="left" label-width="96">
        <n-form-item label="平台"><n-select v-model:value="form.provider" :options="[{ label: '飞书 Feishu', value: 'FEISHU' }, { label: '钉钉 DingTalk', value: 'DINGTALK' }, { label: '企业微信 WeCom', value: 'WECOM' }]" /></n-form-item>
        <n-form-item label="名称"><n-input v-model:value="form.name" /></n-form-item>
        <n-form-item label="Webhook"><n-input v-model:value="form.webhookUrl" placeholder="mock://feishu/test 或真实地址" /></n-form-item>
        <n-form-item label="加签密钥"><n-input v-model:value="form.secret" placeholder="可选，用于 HMAC-SHA256 加签" /></n-form-item>
        <n-form-item label="订阅事件"><n-input v-model:value="form.events" /></n-form-item>
      </n-form>
      <template #footer><n-space justify="end"><n-button @click="modal = false">取消</n-button><n-button type="primary" @click="save">保存</n-button></n-space></template>
    </n-modal>
  </div>
</template>

<script setup lang="ts">
import { h, onMounted, reactive, ref } from 'vue'
import { NButton, NDataTable, NForm, NFormItem, NInput, NModal, NPopconfirm, NSelect, NSpace, NTabPane, NTabs, NTag, useMessage, type DataTableColumns } from 'naive-ui'
import { integrationApi } from '@/api'

const message = useMessage()
const tab = ref('configs')
const configs = ref<any[]>([])
const logs = ref<any[]>([])
const modal = ref(false)
const form = reactive({ provider: 'FEISHU', name: '', webhookUrl: 'mock://feishu/hr-bot', secret: '', events: 'ONBOARD,LEAVE,PAYROLL,CONTRACT' })

const cfgCols: DataTableColumns<any> = [
  { title: '平台', key: 'provider', width: 105, render: (r) => h(NTag, { size: 'small', type: 'info' }, { default: () => r.provider }) },
  { title: '名称', key: 'name', width: 180 },
  { title: 'Webhook 地址', key: 'webhookUrl', ellipsis: { tooltip: true } },
  { title: '加签', key: 'hasSecret', width: 70, render: (r) => r.hasSecret ? '已启用' : '-' },
  { title: '订阅事件', key: 'events', width: 200 },
  {
    title: '操作', key: 'actions', width: 140,
    render: (r) => h(NSpace, { size: 6 }, {
      default: () => [
        h(NButton, { size: 'tiny', type: 'primary', onClick: async () => { const res = await integrationApi.test(r.id); message.success(res.message); load() } }, { default: () => '测试推送' }),
        h(NPopconfirm, { onPositiveClick: async () => { await integrationApi.remove(r.id); load() } }, {
          trigger: () => h(NButton, { size: 'tiny', type: 'error' }, { default: () => '删除' }),
          default: () => '确认删除？'
        })
      ]
    })
  }
]

const logCols: DataTableColumns<any> = [
  { title: '时间', key: 'createdAt', width: 170 },
  { title: '平台', key: 'provider', width: 95 },
  { title: '事件', key: 'eventType', width: 90 },
  { title: '标题', key: 'title' },
  { title: '结果', key: 'success', width: 75, render: (r) => h(NTag, { size: 'small', type: r.success ? 'success' : 'error' }, { default: () => r.success ? '成功' : '失败' }) },
  { title: '回执', key: 'responseMessage', ellipsis: { tooltip: true } }
]

async function load() {
  const [cs, ls] = await Promise.all([integrationApi.list(), integrationApi.logs()])
  configs.value = cs
  logs.value = ls
}
async function save() { await integrationApi.create(form); message.success('已保存'); modal.value = false; load() }
onMounted(load)
</script>
