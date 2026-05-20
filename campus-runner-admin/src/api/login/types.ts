export interface AdminLoginDTO {
  username: string
  password: string
}

export interface AdminLoginVO {
  token: string
  adminId: number | string
  username: string
  realName: string
  roles: string[]
  permissions: string[]
}

export interface AdminCurrentUserVO {
  adminId: number | string
  username: string
  realName: string
  roles: string[]
  permissions: string[]
}

export type UserLoginType = AdminLoginDTO

export interface UserType {
  adminId: number | string
  username: string
  realName: string
  roles: string[]
  permissions: string[]
}
