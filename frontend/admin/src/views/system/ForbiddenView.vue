<template>
  <n-result status="403" title="403 无权访问" description="你的账号缺少访问此页面所需的权限，请联系系统管理员。">
    <template #footer>
      <n-button type="primary" @click="router.push('/')">返回首页</n-button>
    </template>
  </n-result>
</template>

<script setup lang="ts">
import { useRouter } from 'vue-router'
import { NButton, NResult } from 'naive-ui'
const router = useRouter()
</script>
