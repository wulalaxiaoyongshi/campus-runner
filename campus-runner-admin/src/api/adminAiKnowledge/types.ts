export type PageResult<T> = {
  records: T[]
  total: number
  pageNo: number
  pageSize: number
}

export type KnowledgeDocumentPageQueryParams = {
  pageNo: number
  pageSize: number
  documentNo?: string
  title?: string
  category?: string
  sourceType?: string
  contentType?: string
  documentStatus?: number
  sourceFileId?: number
  sourceOcrJobId?: number
  beginTime?: string
  endTime?: string
}

export type KnowledgeDocumentVO = {
  id: number
  schoolId?: number
  campusId?: number
  documentNo?: string
  title?: string
  category?: string
  sourceType?: string
  sourceTypeName?: string
  sourceFileId?: number
  sourceFileName?: string
  sourceOcrJobId?: number
  contentType?: string
  contentTypeName?: string
  documentStatus?: number
  documentStatusName?: string
  activeVersionId?: number
  latestVersionId?: number
  latestVersionNo?: number
  chunkCount?: number
  tokenCount?: number
  lastIndexJobId?: number
  lastIndexJobStatusName?: string
  publishedTime?: string
  offlineTime?: string
  tagsJson?: string
  remark?: string
  version: number
  createTime?: string
  updateTime?: string
}

export type KnowledgeVersionVO = {
  id?: number
  documentId?: number
  versionNo?: number
  versionStatus?: number
  versionStatusName?: string
  titleSnapshot?: string
  contentText?: string
  contentHash?: string
  sourceFileId?: number
  sourceOcrJobId?: number
  chunkCount?: number
  tokenCount?: number
  indexJobId?: number
  indexedTime?: string
  publishedTime?: string
  failReason?: string
  createTime?: string
  updateTime?: string
}

export type IndexJobVO = {
  id?: number
  jobNo?: string
  documentId?: number
  versionId?: number
  jobType?: string
  jobTypeName?: string
  jobStatus?: number
  jobStatusName?: string
  embeddingModel?: string
  vectorCollection?: string
  chunkStrategyJson?: string
  totalChunks?: number
  successChunks?: number
  failedChunks?: number
  retryCount?: number
  maxRetryCount?: number
  nextRetryTime?: string
  startTime?: string
  finishTime?: string
  errorCode?: string
  errorMessage?: string
  version?: number
  createTime?: string
  updateTime?: string
}

export type KnowledgeDocumentDetailVO = KnowledgeDocumentVO & {
  activeVersion?: KnowledgeVersionVO
  latestVersion?: KnowledgeVersionVO
  lastIndexJob?: IndexJobVO
  scopeJson?: string
}

export type KnowledgeDocumentCreateRequest = {
  requestId: string
  title: string
  category: string
  sourceType: string
  sourceFileId?: number
  sourceOcrJobId?: number
  contentType: string
  contentText?: string
  scopeJson?: string
  tagsJson?: string
  remark?: string
}

export type KnowledgeDocumentUpdateRequest = KnowledgeDocumentCreateRequest & {
  version: number
}

export type KnowledgeDocumentDeleteRequest = {
  requestId: string
  deleteReason?: string
  version: number
}

export type KnowledgeDocumentOfflineRequest = {
  requestId: string
  offlineReason?: string
  version: number
}

export type KnowledgeDocumentPublishRequest = {
  requestId: string
  versionId?: number
  forceReindex?: number
  publishRemark?: string
  version: number
}

export type KnowledgeDocumentReindexRequest = {
  requestId: string
  versionId?: number
  cleanOldChunks?: number
  reindexReason?: string
  version: number
}

export type KnowledgeChunkPageQueryParams = {
  pageNo: number
  pageSize: number
  versionId?: number
  chunkNo?: number
  vectorStatus?: number
  keyword?: string
}

export type KnowledgeChunkVO = {
  id: number
  documentId?: number
  versionId?: number
  chunkNo?: number
  chunkHash?: string
  chunkContent?: string
  tokenCount?: number
  metadataJson?: string
  embeddingModel?: string
  vectorCollection?: string
  vectorPointId?: string
  vectorStatus?: number
  vectorStatusName?: string
  indexedTime?: string
  errorMessage?: string
  createTime?: string
  updateTime?: string
}

export type KnowledgeRetrievalTestRequest = {
  requestId: string
  scene?: string
  queryText: string
  topK?: number
  minScore?: number
  filtersJson?: string
}

export type KnowledgeRetrievalHitVO = {
  chunkId?: number
  documentId?: number
  documentNo?: string
  documentTitle?: string
  versionId?: number
  chunkNo?: number
  chunkContent?: string
  score?: number | string
  metadataJson?: string
  vectorPointId?: string
}

export type KnowledgeRetrievalTestVO = {
  retrievalNo?: string
  requestId?: string
  scene?: string
  queryTextMasked?: string
  topK?: number
  minScore?: number | string
  filtersJson?: string
  hitCount?: number
  durationMs?: number
  traceId?: string
  hits?: KnowledgeRetrievalHitVO[]
  createTime?: string
}

export type KnowledgeOperationVO = {
  documentId?: number
  documentNo?: string
  versionId?: number
  indexJobId?: number
  indexJobNo?: string
  status?: number
  statusName?: string
  operatorId?: number
  operationTime?: string
  operationDesc?: string
}
