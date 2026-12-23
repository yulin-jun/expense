package com.expense.dto.invoice;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** OCR 上传响应：仅返回发票号码、发票类型、开票日期及识别状态 */
@Data
public class InvoiceOcrVo {
    private Integer ocrId;
    private Integer invoiceId;
    /** 识别状态，见 InvoiceDict.OcrStatus */
    private Integer status;
    private String message;
    private String invoiceNo;
    private Integer invoiceType;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate invoiceDate;
    private BigDecimal ocrConfidence;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime ocrTime;
    /** 核验状态（识别结果）：0未核验 1核验通过 */
    private Integer verifyStatus;
    /** 发票识别信息（识别成功后为号码/类型/日期；失败时为失败原因） */
    private String verifyRemark;
}
