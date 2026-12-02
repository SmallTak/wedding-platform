// Presentation follows persisted business facts; selecting a step never advances it.
export function getInquiryWorkflow(lifecycle = {}, lead = {}) {
  const quotes = lifecycle.quotes || [], payments = lifecycle.payments || []
  const currentQuote = [...quotes].sort((a, b) => b.versionNo - a.versionNo).find(q => q.status !== 'SUPERSEDED') || null
  const acceptedQuote = quotes.find(q => q.id === lifecycle.acceptedQuoteId) || null
  const open = lifecycle.status === 'OPEN'
  const terminal = ['COMPLETED', 'CANCELLED'].includes(lifecycle.status)
  const executionStatus = lifecycle.execution?.status || 'NOT_STARTED'
  const executionStarted = ['IN_PROGRESS', 'COMPLETED'].includes(executionStatus)
  const scheduled = lifecycle.schedule?.status === 'CONFIRMED'
  const bookingPayments = payments.filter(p => p.quoteId === acceptedQuote?.id && p.stage === 'BOOKING')
  const balancePayments = payments.filter(p => p.quoteId === acceptedQuote?.id && p.stage === 'BALANCE')
  const bookingRequired = !!acceptedQuote && acceptedQuote.bookingFen > 0
  const balanceRequired = !!acceptedQuote && acceptedQuote.totalFen > acceptedQuote.bookingFen
  const bookingPaid = !!acceptedQuote && (!bookingRequired || bookingPayments.some(p => p.status === 'PAID'))
  const balancePaid = !!acceptedQuote && (!balanceRequired || balancePayments.some(p => p.status === 'PAID'))
  const pendingRequests = (lifecycle.requests || []).filter(r => r.status === 'PENDING')
  const blockingRequests = pendingRequests.some(r => ['RESCHEDULE', 'CANCEL'].includes(r.type))
  const refundAttention = payments.filter(p => ['REFUND_REQUESTED', 'REFUNDING', 'REFUND_EXCEPTION'].includes(p.status))
  const unsettled = payments.some(p => !['CLOSED', 'REFUNDED', 'PENDING_PAYMENT'].includes(p.status))
  let current = ({ CONSULTING: 'quote', QUOTED: 'quote', AWAITING_SCHEDULE: 'schedule', AWAITING_BOOKING: 'booking', READY: 'execution', IN_PROGRESS: 'execution', COMPLETED: 'completed', CANCELLED: 'completed' })[lifecycle.stage] || 'quote'
  if (terminal) current = 'completed'
  const quoteBlockedReason = !lead.customerId ? '此咨询未关联客户账号，请使用咨询接待。'
    : !open ? '服务已结束，方案记录仅供查阅。'
      : executionStarted ? '执行已开始，不能再修订方案。'
        : !lead.assignedAdminId ? '请先分配接待负责人，再发布方案。'
          : blockingRequests ? '请先处理待办的改期或取消申请。'
            : unsettled ? '已有收款或退款处理中的订单，请先完成财务处理再修订。' : ''
  const scheduleBlockedReason = !open ? '服务已结束，档期记录仅供查阅。'
    : !acceptedQuote ? '等待客户确认方案后，再核实日期、场地和执行资源。'
      : executionStarted ? '执行已开始，不能再调整档期。' : ''
  const executionBlockedReason = !open ? '服务已结束，以下为执行历史。'
    : !acceptedQuote ? '请先发布方案并等待客户确认。'
      : !scheduled ? '请先完成人工档期核实。'
        : blockingRequests ? '请先处理待办的改期或取消申请，再继续执行。'
          : !bookingPaid ? '预约款尚未结清，请先核对付款或退款状态。'
            : executionStatus === 'IN_PROGRESS' && !balancePaid ? '尾款尚未结清，核对到账后才能完成服务。' : ''
  const steps = [
    { key: 'quote', label: '方案确认', available: true, status: acceptedQuote ? '已确认' : currentQuote?.status === 'EXPIRED' ? '已过期，需修订' : current === 'quote' ? (currentQuote ? '待客户确认' : '待发布') : '待处理', description: '先明确服务范围和报价，再由客户确认具体版本。' },
    { key: 'schedule', label: '核实档期', available: !!acceptedQuote || scheduled, status: scheduled ? '已核实' : current === 'schedule' ? '待核实' : '待解锁', description: '客户确认方案后，人工核实日期、场地和执行资源。' },
    { key: 'booking', label: '预约款', available: (!!acceptedQuote && scheduled) || bookingPayments.length > 0, status: acceptedQuote && !bookingRequired ? '无需预约款' : bookingPaid ? '已结清' : current === 'booking' ? '待核对收款' : '待解锁', description: '核实档期后，客户按已确认方案支付预约款；零预约款自动跳过。' },
    { key: 'execution', label: '执行与尾款', available: (scheduled && bookingPaid) || executionStatus !== 'NOT_STARTED', status: ({ PLANNED: '已安排', IN_PROGRESS: '执行中', COMPLETED: '已完成' })[executionStatus] || (current === 'execution' ? '待安排' : '待解锁'), description: '预约款结清或无需预约款后安排执行，开始后核对尾款，再登记完成。' },
    { key: 'completed', label: lifecycle.status === 'CANCELLED' ? '服务终止' : '服务完成', available: terminal, status: lifecycle.status === 'CANCELLED' ? '已取消' : lifecycle.status === 'COMPLETED' ? '已完成' : '待完成', description: '执行完成且应收款结清后，汇总服务结果和售后记录。' },
  ]
  return { current, steps, currentQuote, acceptedQuote, bookingPayments, balancePayments, bookingRequired, balanceRequired, bookingPaid, balancePaid, executionStarted, pendingRequests, refundAttention, terminal,
    canPublish: !quoteBlockedReason, quoteBlockedReason, canSchedule: !!lead.customerId && !scheduleBlockedReason, scheduleBlockedReason,
    canExecute: !!lead.customerId && !executionBlockedReason, executionBlockedReason }
}
