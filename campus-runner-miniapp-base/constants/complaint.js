/**
 * 投诉类型常量。
 *
 * 数值来自后端 ComplaintTypeEnum。
 */

const COMPLAINT_TYPE_OPTIONS = [
  { label: '未送达', value: 1 },
  { label: '送达超时', value: 2 },
  { label: '物品丢失', value: 3 },
  { label: '取错物品', value: 4 },
  { label: '服务态度问题', value: 5 },
  { label: '联系不上跑腿员', value: 6 },
  { label: '其他', value: 7 }
]

function getComplaintTypeText(value) {
  const item = COMPLAINT_TYPE_OPTIONS.find((option) => option.value === Number(value))
  return item ? item.label : ''
}

module.exports = {
  COMPLAINT_TYPE_OPTIONS,
  getComplaintTypeText
}
