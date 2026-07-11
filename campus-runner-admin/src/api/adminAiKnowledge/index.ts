import request from '@/axios'
import type {
  IndexJobVO,
  KnowledgeChunkPageQueryParams,
  KnowledgeChunkVO,
  KnowledgeDocumentCreateRequest,
  KnowledgeDocumentDeleteRequest,
  KnowledgeDocumentDetailVO,
  KnowledgeDocumentOfflineRequest,
  KnowledgeDocumentPageQueryParams,
  KnowledgeDocumentPublishRequest,
  KnowledgeDocumentReindexRequest,
  KnowledgeDocumentUpdateRequest,
  KnowledgeDocumentVO,
  KnowledgeOperationVO,
  KnowledgeRetrievalTestRequest,
  KnowledgeRetrievalTestVO,
  PageResult
} from './types'

export const pageKnowledgeDocuments = (
  params: KnowledgeDocumentPageQueryParams
): Promise<IResponse<PageResult<KnowledgeDocumentVO>>> => {
  return request.get({
    url: '/ai/knowledge-documents',
    params
  })
}

export const createKnowledgeDocument = (
  data: KnowledgeDocumentCreateRequest
): Promise<IResponse<KnowledgeDocumentDetailVO>> => {
  return request.post({
    url: '/ai/knowledge-documents',
    data
  })
}

export const getKnowledgeDocumentDetail = (
  documentId: number
): Promise<IResponse<KnowledgeDocumentDetailVO>> => {
  return request.get({
    url: `/ai/knowledge-documents/${documentId}`
  })
}

export const updateKnowledgeDocument = (
  documentId: number,
  data: KnowledgeDocumentUpdateRequest
): Promise<IResponse<KnowledgeDocumentDetailVO>> => {
  return request.put({
    url: `/ai/knowledge-documents/${documentId}`,
    data
  })
}

export const deleteKnowledgeDocument = (
  documentId: number,
  data: KnowledgeDocumentDeleteRequest
): Promise<IResponse<KnowledgeOperationVO>> => {
  return request.delete({
    url: `/ai/knowledge-documents/${documentId}`,
    data
  })
}

export const pageKnowledgeChunks = (
  documentId: number,
  params: KnowledgeChunkPageQueryParams
): Promise<IResponse<PageResult<KnowledgeChunkVO>>> => {
  return request.get({
    url: `/ai/knowledge-documents/${documentId}/chunks`,
    params
  })
}

export const offlineKnowledgeDocument = (
  documentId: number,
  data: KnowledgeDocumentOfflineRequest
): Promise<IResponse<KnowledgeOperationVO>> => {
  return request.post({
    url: `/ai/knowledge-documents/${documentId}/offline`,
    data
  })
}

export const publishKnowledgeDocument = (
  documentId: number,
  data: KnowledgeDocumentPublishRequest
): Promise<IResponse<IndexJobVO>> => {
  return request.post({
    url: `/ai/knowledge-documents/${documentId}/publish`,
    data
  })
}

export const reindexKnowledgeDocument = (
  documentId: number,
  data: KnowledgeDocumentReindexRequest
): Promise<IResponse<IndexJobVO>> => {
  return request.post({
    url: `/ai/knowledge-documents/${documentId}/reindex`,
    data
  })
}

export const testKnowledgeRetrieval = (
  data: KnowledgeRetrievalTestRequest
): Promise<IResponse<KnowledgeRetrievalTestVO>> => {
  return request.post({
    url: '/ai/knowledge/retrieval-test',
    data
  })
}
