export const today = () => {
  const d = new Date()
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}
export const nowLocal = () => {
  const d = new Date(); const p = (n: number) => String(n).padStart(2, '0')
  return `${today()}T${p(d.getHours())}:${p(d.getMinutes())}`
}
export const fmtMoney = (v?: number | null) => (v == null ? '—' : `¥${Number(v).toFixed(2)}`)
export const fmtPct = (v?: number | null) => (v == null ? '—' : `${Number(v).toFixed(2)}%`)
export const fmtTime = (v?: string | null) => (v ? v.replace('T', ' ').slice(0, 16) : '—')
export const fmtDate = (v?: string | null) => (v ? v.slice(0, 10) : '—')

// 状态 → 色点语义类（ok / warn / danger / muted / info）
export const toneOf = (code?: string | null): string => {
  switch (code) {
    case 'REPORTED': case 'NORMAL': case 'CLOSED': return 'ok'
    case 'PENDING': case 'PENDING_CHECK': case 'PENDING_REVIEW': case 'PENDING_BASE':
    case 'PENDING_EVIDENCE': case 'CONDITION_PENDING': case 'CONDITION_REVIEW':
    case 'CONDITION_ONLY': case 'LATE_REPORTED': case 'PENDING_RECTIFY': return 'warn'
    case 'MISSING': case 'R1_ALERT': case 'R2_ALERT': return 'danger'
    default: return 'muted'
  }
}
export const validPrice = (s: string) => /^\d+(\.\d{1,2})?$/.test(s.trim()) && Number(s) > 0
