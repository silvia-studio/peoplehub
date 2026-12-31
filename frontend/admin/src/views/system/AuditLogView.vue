<template>
  <div>
    <div class="page-header">
      <h2 class="page-title">审计日志</h2>
    </div>
    <div class="filter-bar">
      <n-input v-model:value="query.username" placeholder="操作人" clearable style="width: 150px" @keyup.enter="search" />
      <n-input v-model:value="query.module" placeholder="模块（如 employee）" clearable style="width: 170px" @keyup.enter="search" />
      <n-input v-model:value="query.action" placeholder="动作（如 viewSensitive）" clearable style="width: 190px" @keyup.enter="search" />
      <n-select v-model:value="query.success" :options="[{ label: '成功', value: 1 }, { label: '失败', value: 0 }]" placeholder="结果" clearable style="width: 100px" @update:value="search" />
      <n-button @click="search">查询</n-button>
    </div>
    <n-data-table remote :columns="cols" :data="rows" :loading="loading" :pagination="pagination" />
  </div>
</template>

<script setup lang="ts">
import { computed, h, onMounted, reactive, ref } from 'vue'
import { NButton, NDataTable, NInput, NSelect, NTag, type DataTableColumns } from 'naive-ui'
import { systemApi } from '@/api'
import type { AuditLog } from '@/types/system'

const loading = ref(false)
const rows = ref<AuditLog[]>([])
const total = ref(0)
const query = reactive({ username: '', module: '', action: '', success: null as number | null, page: 1, size: 20 })

const pagination = computed(() => ({
  page: query.page, pageSize: query.size, itemCount: total.value,
  showSizePicker: true, pageSizes: [20, 50, 100],
  onChange: (p: number) => { query.page = p; load() },
  onUpdatePageSize: (s: number) => { query.size = s; query.page = 1; load() }
}))

const cols: DataTableColumns<AuditLog> = [
  { title: '时间', key: 'createdAt', width: 170 },
  { title: '操作人', key: 'username', width: 110 },
  { title: '模块', key: 'module', width: 95 },
  { title: '动作', key: 'action', width: 140 },
  { title: '目标', key: 'target', ellipsis: { tooltip: true } },
  { title: 'IP', key: 'ip', width: 130 },
  { title: '结果', key: 'success', width: 75, render: (r) => h(NTag, { size: 'small', type: r.success ? 'success' : 'error' }, { default: () => r.success ? '成功' : '失败' }) },
  { title: '耗时(ms)', key: 'durationMs', width: 85 }
]

async function load() {
  loading.value = true
  try {
    const res = await systemApi.listAuditLogs(query)
    rows.value = res.records
    total.value = res.total
  } finally {
    loading.value = false
  }
}
function search() { query.page = 1; load() }
onMounted(load)
</script>
