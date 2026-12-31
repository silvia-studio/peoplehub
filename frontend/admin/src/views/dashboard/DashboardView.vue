<template>
  <div>
    <div class="page-header">
      <h2 class="page-title">工作台</h2>
      <n-button secondary size="small" :loading="loading" @click="load">刷新数据</n-button>
    </div>

    <n-grid :cols="6" :x-gap="14" :y-gap="14" responsive="screen" item-responsive>
      <n-gi span="3 s:2 m:1">
        <n-card size="small"><n-statistic label="在职人数" :value="summary?.activeCount ?? 0" /></n-card>
      </n-gi>
      <n-gi span="3 s:2 m:1">
        <n-card size="small"><n-statistic label="试用期" :value="summary?.probationCount ?? 0" /></n-card>
      </n-gi>
      <n-gi span="3 s:2 m:1">
        <n-card size="small"><n-statistic label="待入职" :value="summary?.pendingOnboardCount ?? 0" /></n-card>
      </n-gi>
      <n-gi span="3 s:2 m:1">
        <n-card size="small"><n-statistic label="本月入职" :value="summary?.monthOnboard ?? 0" /></n-card>
      </n-gi>
      <n-gi span="3 s:2 m:1">
        <n-card size="small"><n-statistic label="本月离职" :value="summary?.monthResign ?? 0" /></n-card>
      </n-gi>
      <n-gi span="3 s:2 m:1">
        <n-card size="small">
          <n-statistic label="月离职率" :value="summary?.monthTurnoverRate ?? 0">
            <template #suffix>%</template>
          </n-statistic>
        </n-card>
      </n-gi>
    </n-grid>

    <n-grid :cols="2" :x-gap="14" :y-gap="14" style="margin-top: 14px" responsive="screen" item-responsive>
      <n-gi span="2 l:1">
        <n-card title="近 12 个月入离职与人数趋势" size="small">
          <div class="svg-wrap" v-if="summary?.trend?.length">
            <svg viewBox="0 0 600 200" width="100%" height="200">
              <g v-for="(item, idx) in summary.trend" :key="item.month">
                <rect
                  :x="20 + idx * 48"
                  :y="165 - barHeight(item.headcount, maxHeadcount, 130)"
                  width="24"
                  :height="barHeight(item.headcount, maxHeadcount, 130)"
                  rx="4"
                  fill="#0e7c86"
                  fill-opacity="0.22"
                />
                <rect
                  :x="20 + idx * 48"
                  :y="165 - barHeight(item.onboard, maxDelta, 90)"
                  width="10"
                  :height="barHeight(item.onboard, maxDelta, 90)"
                  rx="2"
                  fill="#1f9d55"
                />
                <rect
                  :x="34 + idx * 48"
                  :y="165 - barHeight(item.resign, maxDelta, 90)"
                  width="10"
                  :height="barHeight(item.resign, maxDelta, 90)"
                  rx="2"
                  fill="#d9363e"
                />
                <text :x="32 + idx * 48" y="185" text-anchor="middle" font-size="10" fill="#888">
                  {{ item.month.slice(5) }}月
                </text>
              </g>
            </svg>
            <div class="legend">
              <span><i style="background: rgba(14,124,134,0.35)"></i>在职人数</span>
              <span><i style="background: #1f9d55"></i>入职</span>
              <span><i style="background: #d9363e"></i>离职</span>
            </div>
          </div>
        </n-card>
      </n-gi>

      <n-gi span="2 l:1">
        <n-card title="人员分布" size="small">
          <n-tabs type="line" animated>
            <n-tab-pane name="company" tab="按法人主体">
              <div v-for="item in summary?.byCompany || []" :key="item.name" class="dist-row">
                <span class="dist-name">{{ item.name }}</span>
                <div class="dist-bar-bg">
                  <div class="dist-bar" :style="{ width: pct(item.count, maxCompany) + '%' }"></div>
                </div>
                <span class="dist-val">{{ item.count }}</span>
              </div>
            </n-tab-pane>
            <n-tab-pane name="dept" tab="按部门">
              <div v-for="item in summary?.byDept || []" :key="item.name" class="dist-row">
                <span class="dist-name">{{ item.name }}</span>
                <div class="dist-bar-bg">
                  <div class="dist-bar" :style="{ width: pct(item.count, maxDept) + '%' }"></div>
                </div>
                <span class="dist-val">{{ item.count }}</span>
              </div>
            </n-tab-pane>
            <n-tab-pane name="type" tab="按用工类型">
              <div v-for="item in summary?.byEmploymentType || []" :key="item.name" class="dist-row">
                <span class="dist-name">{{ empTypeLabel(item.name) }}</span>
                <div class="dist-bar-bg">
                  <div class="dist-bar" :style="{ width: pct(item.count, maxType) + '%' }"></div>
                </div>
                <span class="dist-val">{{ item.count }}</span>
              </div>
            </n-tab-pane>
          </n-tabs>
        </n-card>
      </n-gi>
    </n-grid>

    <n-grid :cols="4" :x-gap="14" :y-gap="14" style="margin-top: 14px" responsive="screen" item-responsive>
      <n-gi span="4 m:2 xl:1">
        <n-card title="试用期到期（30天内）" size="small">
          <n-empty v-if="!todos?.probationDue?.length" description="暂无待办" size="small" />
          <div v-for="t in todos?.probationDue || []" :key="t.employeeId" class="todo-item" @click="goEmp(t.employeeId)">
            <div>
              <div class="todo-name">{{ t.name }}</div>
              <div class="todo-meta">{{ t.deptName }} · {{ t.date }}</div>
            </div>
            <n-tag size="small" :type="t.days <= 7 ? 'error' : 'warning'">{{ t.days }}天</n-tag>
          </div>
        </n-card>
      </n-gi>
      <n-gi span="4 m:2 xl:1">
        <n-card title="合同到期（60天内）" size="small">
          <n-empty v-if="!todos?.contractExpiring?.length" description="暂无待办" size="small" />
          <div v-for="t in todos?.contractExpiring || []" :key="t.contractId" class="todo-item" @click="goEmp(t.employeeId)">
            <div>
              <div class="todo-name">{{ t.name }}</div>
              <div class="todo-meta">{{ t.deptName }} · {{ t.date }}</div>
            </div>
            <n-tag size="small" :type="t.days <= 15 ? 'error' : 'warning'">{{ t.days }}天</n-tag>
          </div>
        </n-card>
      </n-gi>
      <n-gi span="4 m:2 xl:1">
        <n-card title="待生效异动（30天内）" size="small">
          <n-empty v-if="!todos?.pendingChanges?.length" description="暂无待办" size="small" />
          <div v-for="t in todos?.pendingChanges || []" :key="t.changeId" class="todo-item" @click="goEmp(t.employeeId)">
            <div>
              <div class="todo-name">{{ t.name }}</div>
              <div class="todo-meta">{{ changeTypeLabel(t.type) }} · {{ t.date }}</div>
            </div>
            <n-tag size="small" type="info">{{ t.days }}天后</n-tag>
          </div>
        </n-card>
      </n-gi>
      <n-gi span="4 m:2 xl:1">
        <n-card title="待入职" size="small">
          <n-empty v-if="!todos?.pendingOnboard?.length" description="暂无待办" size="small" />
          <div v-for="t in todos?.pendingOnboard || []" :key="t.employeeId" class="todo-item" @click="goEmp(t.employeeId)">
            <div>
              <div class="todo-name">{{ t.name }}</div>
              <div class="todo-meta">{{ t.deptName }} · {{ t.date }}</div>
            </div>
            <n-tag size="small" type="success">{{ t.days }}天后</n-tag>
          </div>
        </n-card>
      </n-gi>
    </n-grid>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { NButton, NCard, NEmpty, NGi, NGrid, NStatistic, NTabPane, NTabs, NTag } from 'naive-ui'
import { dashboardApi } from '@/api'
import type { DashboardSummary, DashboardTodos } from '@/types/dashboard'
import { ChangeTypeMap, EmploymentTypeMap } from '@/utils/enums'

const router = useRouter()
const loading = ref(false)
const summary = ref<DashboardSummary | null>(null)
const todos = ref<DashboardTodos | null>(null)

async function load() {
  loading.value = true
  try {
    const [s, t] = await Promise.all([dashboardApi.summary(), dashboardApi.todos()])
    summary.value = s
    todos.value = t
  } finally {
    loading.value = false
  }
}

onMounted(load)

const maxHeadcount = computed(() => Math.max(1, ...(summary.value?.trend || []).map((i) => i.headcount)))
const maxDelta = computed(() =>
  Math.max(1, ...(summary.value?.trend || []).flatMap((i) => [i.onboard, i.resign]))
)
const maxCompany = computed(() => Math.max(1, ...(summary.value?.byCompany || []).map((i) => i.count)))
const maxDept = computed(() => Math.max(1, ...(summary.value?.byDept || []).map((i) => i.count)))
const maxType = computed(() => Math.max(1, ...(summary.value?.byEmploymentType || []).map((i) => i.count)))

function barHeight(v: number, max: number, h: number) {
  return Math.max(v > 0 ? 4 : 0, Math.round((v / max) * h))
}
function pct(v: number, max: number) {
  return Math.round((v / max) * 100)
}
function empTypeLabel(k: string) {
  return EmploymentTypeMap[k as keyof typeof EmploymentTypeMap]?.label || k
}
function changeTypeLabel(k: string | null | undefined) {
  if (!k) return '-'
  return ChangeTypeMap[k as keyof typeof ChangeTypeMap]?.label || k
}
function goEmp(id: number) {
  router.push(`/employees/${id}`)
}
</script>

<style scoped>
.legend {
  display: flex;
  gap: 16px;
  justify-content: center;
  font-size: 12px;
  color: #666;
  margin-top: 6px;
}
.legend i {
  display: inline-block;
  width: 10px;
  height: 10px;
  border-radius: 2px;
  margin-right: 4px;
  vertical-align: -1px;
}
.dist-row {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 10px;
}
.dist-name {
  width: 150px;
  font-size: 13px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.dist-bar-bg {
  flex: 1;
  height: 10px;
  background: rgba(14, 124, 134, 0.12);
  border-radius: 99px;
  overflow: hidden;
}
.dist-bar {
  height: 100%;
  background: linear-gradient(90deg, #0e7c86, #2f6fed);
  border-radius: 99px;
}
.dist-val {
  width: 32px;
  text-align: right;
  font-weight: 600;
  font-size: 13px;
}
.todo-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 8px 6px;
  border-bottom: 1px solid var(--n-border-color);
  cursor: pointer;
  border-radius: 4px;
}
.todo-item:last-child { border-bottom: none; }
.todo-item:hover { background: rgba(14, 124, 134, 0.06); }
.todo-name { font-size: 13px; font-weight: 500; }
.todo-meta { font-size: 12px; color: #888; }
</style>
