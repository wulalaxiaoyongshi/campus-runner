/**
 * 后台分类管理类型。
 *
 * 对应接口：
 * GET    /admin-api/v1/categories
 * POST   /admin-api/v1/categories
 * PUT    /admin-api/v1/categories/{categoryId}
 * DELETE /admin-api/v1/categories/{categoryId}
 * PATCH  /admin-api/v1/categories/{categoryId}/status
 */

export type AdminCategoryQueryParams = {
  schoolId?: number
  campusId?: number
  categoryName?: string
  categoryStatus?: number
}

export type AdminCategoryVO = {
  categoryId: number
  schoolId: number
  campusId: number
  categoryCode: string
  categoryName: string
  categoryIcon?: string
  minFee: number
  maxFee: number
  categoryStatus: number
  sortNo: number
  description?: string
  createTime?: string
  updateTime?: string
}

export type CategoryCreateRequest = {
  schoolId?: number
  campusId?: number
  categoryCode: string
  categoryName: string
  categoryIcon?: string
  minFee: number
  maxFee: number
  categoryStatus: number
  sortNo: number
  description?: string
}

export type CategoryUpdateRequest = {
  categoryName?: string
  categoryIcon?: string
  minFee?: number
  maxFee?: number
  categoryStatus?: number
  sortNo?: number
  description?: string
}

export type CategoryStatusUpdateRequest = {
  categoryStatus: number
}
