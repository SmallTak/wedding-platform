export function inquiryReferences(lead) {
  if (lead?.references?.length) return lead.references
  return lead?.sourceCollectionTitle ? [{ id: lead.sourceCollectionId, title: lead.sourceCollectionTitle }] : []
}

export function followUpInput(instant) {
  if (!instant || !Number.isFinite(Date.parse(instant))) return ''
  return new Date(Date.parse(instant) + 8 * 60 * 60 * 1000).toISOString().slice(0, 19)
}

export function followUpInstant(beijingTime) {
  if (!beijingTime) return null
  const milliseconds = Date.parse(`${beijingTime}+08:00`)
  return Number.isFinite(milliseconds) ? new Date(milliseconds).toISOString() : null
}

export function followUpLabel(instant) {
  return followUpInput(instant).replace('T', ' ').slice(0, 16)
}

export function isFollowUpOverdue(lead, now = Date.now()) {
  return !['COMPLETED', 'INVALID'].includes(lead.followStatus)
    && Boolean(lead.nextFollowUpAt) && Date.parse(lead.nextFollowUpAt) <= now
}
