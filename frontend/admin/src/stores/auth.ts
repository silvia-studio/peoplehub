import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import { authApi } from '@/api'
import { tokenStorage } from '@/utils/token'
import type { CurrentUser, LoginForm } from '@/types/auth'

export const useAuthStore = defineStore('auth', () => {
  const user = ref<CurrentUser | null>(null)
  const loaded = ref(false)

  const isLoggedIn = computed(() => Boolean(tokenStorage.getAccess()))

  function hasPerm(code?: string): boolean {
    if (!code) return true
    if (!user.value) return false
    return user.value.superAdmin || user.value.permissions.includes(code)
  }

  async function login(form: LoginForm) {
    const pair = await authApi.login(form)
    tokenStorage.set(pair.accessToken, pair.refreshToken)
    await fetchMe()
  }

  async function fetchMe() {
    const me = await authApi.me()
    user.value = me
    loaded.value = true
    return me
  }

  async function logout() {
    const rt = tokenStorage.getRefresh()
    try {
      await authApi.logout(rt)
    } catch {
      /* ignore */
    }
    tokenStorage.clear()
    user.value = null
    loaded.value = false
  }

  function clearSession() {
    tokenStorage.clear()
    user.value = null
    loaded.value = false
  }

  return { user, loaded, isLoggedIn, hasPerm, login, fetchMe, logout, clearSession }
})
