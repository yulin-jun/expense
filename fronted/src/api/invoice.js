import request from './request'

/**
 * 发票池与 OCR 识别接口（对应 invoice / invoice_item / ocr_record 三张表）
 * 状态：后端尚未提供 InvoiceController，以下为约定契约。
 */

/**
 * 发票池分页
 * @param {object} params
 * @param {number} [params.pageNum=1]
 * @param {number} [params.pageSize=10]
 * @param {string} [params.invoiceNo] 发票号码
 * @param {number} [params.invoiceType] 见字典 InvoiceType
 * @param {number} [params.useFlag] 是否已被报销单引用
 */
export function pageInvoices(params) {
  return request.get('/invoice/page', { params })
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
 * 重复报销校验：按发票号码查询是否已被其他单据占用
 * @param {string} invoiceNo
 */
export function checkDuplicate(invoiceNo) {
  return request.get('/invoice/duplicate-check', { params: { invoiceNo } })
}
