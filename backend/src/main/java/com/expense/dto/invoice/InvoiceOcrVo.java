package com.expense.dto.invoice;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

import com.expense.entity.invoice.InvoiceItem;

/** OCR 上传响应：票据识别结果 */
@Data
public class InvoiceOcrVo {
    private Integer ocrId;
    private Integer invoiceId;
    /** 识别状态，见 InvoiceDict.OcrStatus */
    private Integer status;
    private String message;
    private String invoiceNo;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private java.time.LocalDate invoiceDate;
    private String buyerName;
    private String sellerName;
    private java.math.BigDecimal totalAmount;
    private java.math.BigDecimal taxAmount;
    private java.math.BigDecimal ocrConfidence;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime ocrTime;
    private List<InvoiceItem> items;
}
