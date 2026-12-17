import request from './request'

/**
 * 发票池与 OCR 识别接口（对应 invoice / invoice_item / ocr_record 三张表）
 */

/**
 * 发票池分页
 * @param {object} params
 * @param {number} [params.pageNum=1]
 * @param {number} [params.pageSize=10]
 * @param {string} [params.invoiceNo] 发票号码（模糊）
 * @param {number} [params.invoiceType] 见字典 InvoiceType
 * @param {number} [params.useFlag] 使用状态：0未使用 1已使用 2已作废
 * @param {number} [params.ocrStatus] 识别状态：0待识别 1识别中 2识别成功 3识别失败
 * @param {number} [params.verifyStatus] 核验状态：0未核验 1核验通过 2核验失败
 */
export function pageInvoices(params) {
  return request.get('/invoice/page', { params })
}

/** 发票详情（含 OCR 识别明细行） */
export function getInvoice(id) {
  return request.get(`/invoice/${id}`)
}

/**
 * 上传发票文件并触发 OCR 识别
 * @param {File} file
 * @param {(progressEvent: ProgressEvent) => void} [onProgress]
 */
export function uploadInvoice(file, onProgress) {
  const formData = new FormData()
  formData.append('file', file)

  return request.post('/invoice/ocr', formData, {
    headers: { 'Content-Type': 'multipart/form-data' },
    timeout: 60000,
    onUploadProgress: onProgress
  })
}

/**
 * 查询识别结果
 * @param {number} ocrId
 */
export function getOcrResult(ocrId) {
  return request.get(`/invoice/ocr/${ocrId}`)
}

/**
 * 人工校对 / 补录票面信息（仅未使用发票可改）
 * @param {number} id
 * @param {object} data
 */
export function updateInvoice(id, data) {
  return request.put(`/invoice/${id}`, data)
}

/**
 * 人工核验：verifyStatus 1核验通过 2核验失败
 * @param {number} id
 * @param {{ verifyStatus: number, remark?: string }} data
 */
export function verifyInvoice(id, data) {
  return request.put(`/invoice/${id}/verify`, data)
}

/** 删除未使用发票（逻辑删除） */
export function deleteInvoice(id) {
  return request.delete(`/invoice/${id}`)
}

/**
 * 重复报销校验：按发票号码查询是否已被其他单据占用
 * @param {string} invoiceNo
 * @param {number} [excludeClaimId]
 */
export function checkDuplicate(invoiceNo, excludeClaimId) {
  const params = { invoiceNo }
  if (excludeClaimId) params.excludeClaimId = excludeClaimId
  return request.get('/invoice/duplicate-check', { params })
}
