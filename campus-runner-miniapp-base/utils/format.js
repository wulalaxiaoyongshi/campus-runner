function formatMoney(value, emptyText) {
  if (value === undefined || value === null || value === '') {
    return emptyText || '¥0.00'
  }

  const numberValue = Number(value)
  if (!Number.isFinite(numberValue)) {
    return emptyText || '¥0.00'
  }

  return `¥${numberValue.toFixed(2)}`
}

function formatSignedMoney(value, prefix) {
  return `${prefix || ''}${formatMoney(value)}`
}

function formatDateTime(value, emptyText) {
  if (!value) {
    return emptyText || '-'
  }

  return String(value).replace(/-/g, '/').slice(0, 16)
}

function formatText(value, emptyText) {
  if (value === undefined || value === null || value === '') {
    return emptyText || '-'
  }

  return String(value)
}

module.exports = {
  formatMoney,
  formatSignedMoney,
  formatDateTime,
  formatText
}
