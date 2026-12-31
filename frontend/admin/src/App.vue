<template>
  <n-config-provider
    :theme="app.dark ? darkTheme : null"
    :theme-overrides="app.dark ? undefined : themeOverrides"
    :locale="zhCN"
    :date-locale="dateZhCN"
  >
    <n-message-provider>
      <n-dialog-provider>
        <n-notification-provider>
          <router-view />
        </n-notification-provider>
      </n-dialog-provider>
    </n-message-provider>
  </n-config-provider>
</template>

<script setup lang="ts">
import {
  NConfigProvider,
  NMessageProvider,
  NDialogProvider,
  NNotificationProvider,
  darkTheme,
  zhCN,
  dateZhCN
} from 'naive-ui'
import { useAppStore } from '@/stores/app'
import { themeOverrides } from '@/utils/theme'

const app = useAppStore()
</script>
