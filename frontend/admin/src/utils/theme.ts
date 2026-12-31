import type { GlobalThemeOverrides } from 'naive-ui'

const font =
  '-apple-system, BlinkMacSystemFont, "PingFang SC", "Hiragino Sans GB", "Microsoft YaHei", "Segoe UI", Roboto, "Helvetica Neue", Arial, sans-serif'

const common = {
  fontFamily: font,
  borderRadius: '6px',
  borderRadiusSmall: '4px',
  fontSize: '14px',
  fontSizeMedium: '14px'
}

export const themeOverrides: GlobalThemeOverrides = {
  common: {
    ...common,
    primaryColor: '#0e7c86',
    primaryColorHover: '#139aa6',
    primaryColorPressed: '#0a636b',
    primaryColorSuppl: '#139aa6',
    infoColor: '#2f6fed',
    successColor: '#1f9d55',
    warningColor: '#e08a00',
    errorColor: '#d9363e',
    bodyColor: '#f4f6f8'
  },
  Layout: {
    siderColor: '#ffffff',
    headerColor: '#ffffff',
    color: '#f4f6f8'
  },
  Card: {
    borderRadius: '8px',
    paddingMedium: '16px 20px'
  },
  DataTable: {
    thColor: '#f7f9fa',
    thFontWeight: '500'
  },
  Menu: {
    itemHeight: '40px'
  }
}

export const darkThemeOverrides: GlobalThemeOverrides = {
  common: {
    ...common,
    primaryColor: '#2bb3bf',
    primaryColorHover: '#45c4cf',
    primaryColorPressed: '#1e8f99',
    primaryColorSuppl: '#45c4cf',
    infoColor: '#5b8ff9',
    successColor: '#3cbf7a',
    warningColor: '#f0a020',
    errorColor: '#f05a5f',
    bodyColor: '#101214'
  },
  Layout: {
    siderColor: '#17191c',
    headerColor: '#17191c',
    color: '#101214'
  },
  Card: {
    borderRadius: '8px',
    paddingMedium: '16px 20px',
    color: '#17191c'
  },
  DataTable: {
    thFontWeight: '500'
  },
  Menu: {
    itemHeight: '40px'
  }
}
