package com.expense.dto.invoice;

import lombok.Data;

/** 发票池分页查询参数 */
@Data
public class InvoiceQuery {
    private Integer pageNum = 1;
    private Integer pageSize = 10;
    /** 发票号码（模糊） */
    private String invoiceNo;
    /** 发票类型，见 InvoiceDict.InvoiceType */
    private Integer invoiceType;
    /** 使用状态，见 InvoiceDict.UseFlag */
    private Integer useFlag;
    /** 识别状态，见 InvoiceDict.OcrStatus */
    private Integer ocrStatus;
    /** 核验状态，见 InvoiceDict.VerifyStatus */
    private Integer verifyStatus;
}
