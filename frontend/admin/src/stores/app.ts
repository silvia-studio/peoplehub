import { defineStore } from 'pinia'
import { ref } from 'vue'

export const useAppStore = defineStore('app', () => {
  const dark = ref(localStorage.getItem('ph-theme') === 'dark')
  const collapsed = ref(localStorage.getItem('ph-sider-collapsed') === '1')

  function toggleTheme() {
    dark.value = !dark.value
    localStorage.setItem('ph-theme', dark.value ? 'dark' : 'light')
  }

  function setCollapsed(val: boolean) {
    collapsed.value = val
    localStorage.setItem('ph-sider-collapsed', val ? '1' : '0')
  }

  return { dark, collapsed, toggleTheme, setCollapsed }
})
