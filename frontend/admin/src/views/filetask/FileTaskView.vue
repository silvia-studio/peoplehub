<template>
  <div>
    <div class="page-header">
      <h2 class="page-title">异步文件任务中心</h2>
      <n-button secondary size="small" @click="load">刷新</n-button>
    </div>

    <n-card size="small" style="margin-bottom: 14px" title="发起异步 Excel 导入">
      <n-space align="center" wrap>
        <n-select v-model:value="selectedModule" :options="moduleOpts" style="width: 200px" />
        <n-button @click="fileTaskApi.downloadTemplate(selectedModule)">下载模板</n-button>
        <n-upload :show-file-list="false" :custom-request="handleUpload" accept=".xlsx,.xls">
          <n-button type="primary">上传并异步导入</n-button>
        </n-upload>
      </n-space>
    </n-card>

    <n-data-table :columns="cols" :data="tasks" :pagination="false" />

    <n-drawer v-model:show="errDrawer" :width="680">
      <n-drawer-content :title="`任务 #${activeTask?.id} 失败明细`" closable>
        <div style="margin-bottom: 10px" v-if="activeTask?.hasErrorFile">
          <n-button size="small" type="primary" @click="fileTaskApi.downloadErrorFile(activeTask.id)">下载错误 Excel</n-button>
        </div>
        <n-data-table size="small" :columns="errCols" :data="errors" :pagination="{ pageSize: 20 }" />
      </n-drawer-content>
    </n-drawer>
  </div>
</template>

<script setup lang="ts">
import { computed, h, onMounted, onUnmounted, ref } from 'vue'
import {
  NButton, NCard, NDataTable, NDrawer, NDrawerContent, NProgress, NSelect, NSpace, NTag, NUpload,
  useMessage, type DataTableColumns, type UploadCustomRequestOptions
} from 'naive-ui'
import { fileTaskApi } from '@/api'
import { connectSse, onSseEvent } from '@/utils/sse'

const message = useMessage()
const modules = ref<Array<{ module: string; label: string }>>([])
const selectedModule = ref('ATTENDANCE_PUNCH')
const moduleOpts = computed(() => modules.value.map((m) => ({ label: m.label, value: m.module })))
const tasks = ref<any[]>([])
const errDrawer = ref(false)
const activeTask = ref<any>(null)
const errors = ref<any[]>([])
let unsub: (() => void) | null = null

const statusMap: Record<string, { label: string; type: 'info' | 'warning' | 'success' | 'error' }> = {
  PENDING: { label: '排队中', type: 'info' },
  RUNNING: { label: '处理中', type: 'info' },
  SUCCESS: { label: '全部成功', type: 'success' },
  PARTIAL_SUCCESS: { label: '部分成功', type: 'warning' },
  FAILED: { label: '失败', type: 'error' }
}

const cols: DataTableColumns<any> = [
  { title: 'ID', key: 'id', width: 65 },
  { title: '模块', key: 'module', width: 150 },
  { title: '文件名', key: 'fileName', ellipsis: { tooltip: true } },
  {
    title: '进度', key: 'progress', width: 160,
    render: (r) => {
      const pct = r.totalRows > 0 ? Math.round((r.processedRows / r.totalRows) * 100) : (r.status === 'SUCCESS' ? 100 : 0)
      return h(NProgress, { type: 'line', percentage: pct, processing: r.status === 'RUNNING' })
    }
  },
  { title: '成功/失败/总计', key: 'counts', width: 120, render: (r) => `${r.successRows} / ${r.failedRows} / ${r.totalRows}` },
  { title: '状态', key: 'status', width: 95, render: (r) => h(NTag, { size: 'small', type: statusMap[r.status]?.type || 'default' }, { default: () => statusMap[r.status]?.label || r.status }) },
  { title: '创建时间', key: 'createdAt', width: 165 },
  {
    title: '操作', key: 'actions', width: 160,
    render: (r) => h(NSpace, { size: 6 }, {
      default: () => [
        r.failedRows > 0 ? h(NButton, { size: 'tiny', onClick: () => openErrors(r) }, { default: () => '失败明细' }) : null,
        r.hasErrorFile ? h(NButton, { size: 'tiny', type: 'warning', onClick: () => fileTaskApi.downloadErrorFile(r.id) }, { default: () => '下载错误' }) : null
      ]
    })
  }
]

const errCols: DataTableColumns<any> = [
  { title: '行号', key: 'rowNo', width: 65 },
  { title: '原始数据', key: 'rawData', ellipsis: { tooltip: true } },
  { title: '失败原因', key: 'errorMessage' }
]

async function load() {
  const [ms, ts] = await Promise.all([fileTaskApi.modules(), fileTaskApi.list()])
  modules.value = ms
  tasks.value = ts
}

async function handleUpload(opt: UploadCustomRequestOptions) {
  if (!opt.file.file) return
  const task = await fileTaskApi.submitImport(selectedModule.value, opt.file.file)
  tasks.value.unshift(task)
  message.info('已提交异步任务，可在列表实时查看进度')
  opt.onFinish()
}

async function openErrors(t: any) {
  activeTask.value = t
  errors.value = await fileTaskApi.errors(t.id)
  errDrawer.value = true
}

onMounted(() => {
  load()
  connectSse()
  unsub = onSseEvent('file-task', (updated) => {
    const idx = tasks.value.findIndex((x) => x.id === updated.id)
    if (idx >= 0) tasks.value[idx] = updated
    else tasks.value.unshift(updated)
  })
})

onUnmounted(() => {
  unsub?.()
})
</script>
