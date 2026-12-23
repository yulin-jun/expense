package com.expense.dto.invoice;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/** 发票人工校对 / 修正请求 */
@Data
public class InvoiceUpdateRequest {
    private String invoiceNo;
    private String invoiceCode;
    private Integer invoiceType;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate invoiceDate;
    private String buyerName;
    private String buyerTaxNo;
    private String sellerName;
    private String sellerTaxNo;
    private BigDecimal totalAmount;
    private BigDecimal taxAmount;
    private BigDecimal withoutTaxAmount;
    private String checkCode;
    private String remark;
}
