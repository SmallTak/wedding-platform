export function yuanToFen(value) {
  const text = String(value ?? '').trim()
  if (!/^(0|[1-9]\d*)(\.\d{1,2})?$/.test(text)) return null
  const [whole, fraction = ''] = text.split('.')
  const fen = Number(whole) * 100 + Number(fraction.padEnd(2, '0'))
  return Number.isSafeInteger(fen) && fen > 0 ? fen : null
}

export function formatMoney(fen) {
  return Number.isSafeInteger(fen) ? `¥${(fen / 100).toFixed(2)}` : '未填写'
}

export function newBusinessRequestId() {
  return crypto.randomUUID()
}

export function pendingBusinessStorage(actorId, inquiryId, kind) {
  const key = `inquiry_business_pending:${actorId}:${inquiryId}:${kind}`
  return {
    read() {
      try { return JSON.parse(sessionStorage.getItem(key) || 'null') } catch { return null }
    },
    write(value) {
      try { if (value) sessionStorage.setItem(key, JSON.stringify(value)); else sessionStorage.removeItem(key) } catch { /* In-memory retry remains available when browser storage is unavailable. */ }
    },
  }
}
