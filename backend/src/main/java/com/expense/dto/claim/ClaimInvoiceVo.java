package com.expense.dto.claim;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/** 报销单关联发票展示对象 */
@Data
public class ClaimInvoiceVo {
    private Integer id;
    private String invoiceNo;
    private Integer invoiceType;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate invoiceDate;
    /** 识别状态，见 InvoiceDict.OcrStatus */
    private Integer ocrStatus;
    private BigDecimal ocrConfidence;
    private Integer verifyStatus;
    private Integer duplicateFlag;
    /** 识别失败原因或备注 */
    private String remark;
}
