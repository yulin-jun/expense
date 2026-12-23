package com.expense.dto.invoice;

import lombok.Data;

/** 发票人工核验请求：verifyStatus 1核验通过 2核验失败 */
@Data
public class InvoiceVerifyRequest {
    private Integer verifyStatus;
    private String remark;
}
