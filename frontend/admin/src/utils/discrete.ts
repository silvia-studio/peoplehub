import { computed, ref } from 'vue'
import { createDiscreteApi, darkTheme, type ConfigProviderProps } from 'naive-ui'
import { themeOverrides, darkThemeOverrides } from './theme'

/** Module-level theme flag shared by the app store and the discrete API (usable outside components). */
export const isDarkRef = ref(false)

const configProviderProps = computed<ConfigProviderProps>(() => ({
  theme: isDarkRef.value ? darkTheme : null,
  themeOverrides: isDarkRef.value ? darkThemeOverrides : themeOverrides
}))

const { message, dialog, notification, loadingBar } = createDiscreteApi(
  ['message', 'dialog', 'notification', 'loadingBar'],
  { configProviderProps }
)

export { message, dialog, notification, loadingBar }
