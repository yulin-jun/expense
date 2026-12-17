/**
 * 业务状态 -> Element Plus 标签样式的映射
 * 集中维护，避免各页面各自散落三元表达式导致视觉不一致。
 */

import { useDictStore } from '@/stores/dict'

/** 报销单状态（ClaimStatus） */
const CLAIM_STATUS_TYPE = {
  0: 'info', // 草稿
  1: 'info', // 待机审
  2: 'danger', // 机审拦截
  3: 'warning', // 待审批
  4: 'primary', // 审批中
  5: 'success', // 审批通过
  6: 'danger', // 审批驳回
  7: 'success', // 已支付
  8: 'info' // 已作废
}

/** 机审结论（AuditResult） */
const AUDIT_RESULT_TYPE = {
  0: 'info',
  1: 'success',
  2: 'warning',
  3: 'danger'
}

/** 风险等级（RiskLevel） */
const RISK_LEVEL_TYPE = {
  1: 'success',
  2: 'warning',
  3: 'danger'
}

/** 发票识别状态（OcrStatus） */
const OCR_STATUS_TYPE = {
  0: 'info',
  1: 'warning',
  2: 'success',
  3: 'danger'
}

/** 核验状态（VerifyStatus） */
const VERIFY_STATUS_TYPE = {
  0: 'info',
  1: 'success',
  2: 'danger'
}

const pick = (map, code, fallback = 'info') => map[code] ?? fallback

export const claimStatusType = (code) => pick(CLAIM_STATUS_TYPE, code)
export const auditResultType = (code) => pick(AUDIT_RESULT_TYPE, code)
export const riskLevelType = (code) => pick(RISK_LEVEL_TYPE, code)
export const ocrStatusType = (code) => pick(OCR_STATUS_TYPE, code)
export const verifyStatusType = (code) => pick(VERIFY_STATUS_TYPE, code)

/** 单据是否可编辑：草稿(0)、机审拦截(2)与审批驳回(6)，修改后回到草稿重新提交 */
export const isClaimEditable = (status) => status === 0 || status === 2 || status === 6

/** 单据是否已终结：已支付(7)/已作废(8) */
export const isClaimFinished = (status) => status === 7 || status === 8

/** 审批开始前（待机审 1 / 待审批 3）可撤回修改 */
export const isClaimWithdrawable = (status) => status === 1 || status === 3

/**
 * 字典文案快捷获取（脱离组件上下文使用 store 的封装）
 * 注意：需在 setup 或 pinia 激活后调用。
 */
export function useDictLabel() {
  const dictStore = useDictStore()
  return (name, code, fallback = '-') => dictStore.label(name, code, fallback)
}
