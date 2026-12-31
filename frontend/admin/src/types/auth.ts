export interface LoginForm {
  username: string
  password: string
}

export interface TokenPair {
  accessToken: string
  refreshToken: string
  expiresIn: number
}

export interface CurrentUser {
  userId: number
  username: string
  displayName: string
  employeeId: number | null
  roles: string[]
  permissions: string[]
  superAdmin: boolean
}

export interface ChangePasswordForm {
  oldPassword: string
  newPassword: string
}
