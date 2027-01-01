<template>
  <n-popover trigger="click" placement="bottom-end" style="width: 340px; padding: 0" @update:show="onToggle">
    <template #trigger>
      <n-badge :value="unread" :max="99" :show="unread > 0">
        <n-button quaternary circle title="站内通知">
          <template #icon><n-icon><NotificationsOutline /></n-icon></template>
        </n-button>
      </n-badge>
    </template>
    <div style="padding: 10px 14px; border-bottom: 1px solid var(--n-border-color); display: flex; justify-content: space-between; align-items: center">
      <strong style="font-size: 14px">站内通知</strong>
      <n-button text size="tiny" type="primary" :disabled="unread === 0" @click="readAll">全部已读</n-button>
    </div>
    <div style="max-height: 360px; overflow-y: auto">
      <n-empty v-if="!items.length" description="暂无通知" style="padding: 24px 0" size="small" />
      <div
        v-for="n in items"
        :key="n.id"
        class="notif-item"
        :class="{ unread: !n.read }"
        @click="openNotif(n)"
      >
        <div style="font-size: 13px; font-weight: 500; margin-bottom: 2px">{{ n.title }}</div>
        <div style="font-size: 12px; color: #777">{{ n.content }}</div>
        <div style="font-size: 11px; color: #aaa; margin-top: 4px">{{ n.createdAt }}</div>
      </div>
    </div>
  </n-popover>
</template>

<script setup lang="ts">
import { onMounted, onUnmounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { NBadge, NButton, NEmpty, NIcon, NPopover, useNotification } from 'naive-ui'
import { NotificationsOutline } from '@vicons/ionicons5'
import { notificationApi } from '@/api'
import { connectSse, onSseEvent } from '@/utils/sse'

const router = useRouter()
const toast = useNotification()
const unread = ref(0)
const items = ref<any[]>([])
let unsub: (() => void) | null = null

async function refresh() {
  const [c, list] = await Promise.all([notificationApi.unreadCount(), notificationApi.list()])
  unread.value = c.count
  items.value = list
}

function onToggle(show: boolean) {
  if (show) refresh()
}

async function openNotif(n: any) {
  if (!n.read) {
    await notificationApi.markRead(n.id)
    n.read = true
    unread.value = Math.max(0, unread.value - 1)
  }
  if (n.linkUrl) router.push(n.linkUrl)
}

async function readAll() {
  await notificationApi.markAllRead()
  items.value.forEach((x) => (x.read = true))
  unread.value = 0
}

onMounted(() => {
  refresh()
  connectSse()
  unsub = onSseEvent('notification', (payload) => {
    unread.value += 1
    items.value.unshift(payload)
    toast.info({ title: payload.title, content: payload.content, duration: 4000 })
  })
})

onUnmounted(() => {
  unsub?.()
})
</script>

<style scoped>
.notif-item {
  padding: 10px 14px;
  border-bottom: 1px solid var(--n-border-color);
  cursor: pointer;
}
.notif-item:hover { background: rgba(14, 124, 134, 0.05); }
.notif-item.unread { border-left: 3px solid #0e7c86; }
</style>
