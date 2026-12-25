import request from './request'

/**
 * 发票 OCR 上传识别（仅识别发票号码、发票类型、开票日期）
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
