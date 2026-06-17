import request from '@/axios'
import type {
  AdminWalletFlowPageQueryParams,
  AdminWalletFlowPageVO,
  AdminWalletPageQueryParams,
  AdminWalletPageVO,
  PageResult
} from './types'

export const getAdminWalletPageApi = (
  params: AdminWalletPageQueryParams
): Promise<IResponse<PageResult<AdminWalletPageVO>>> => {
  return request.get({
    url: '/wallets',
    params
  })
}

export const getAdminWalletFlowPageApi = (
  params: AdminWalletFlowPageQueryParams
): Promise<IResponse<PageResult<AdminWalletFlowPageVO>>> => {
  return request.get({
    url: '/wallet-flows',
    params
  })
}
