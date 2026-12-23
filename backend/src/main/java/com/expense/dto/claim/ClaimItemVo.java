package com.expense.dto.claim;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** 报销单明细行展示对象（含发票识别快照） */
@Data
public class ClaimItemVo {
    private Integer id;
    private Integer itemNo;
    private Integer expenseType;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate occurDate;
    private BigDecimal amount;
    private BigDecimal taxAmount;
    private String city;
    private String description;
    private Integer invoiceId;
    private String invoiceNo;
    private String invoiceCode;
    private Integer invoiceType;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate invoiceDate;
    private String sellerName;
    private String sellerTaxNo;
    private String buyerName;
    private BigDecimal invoiceAmount;
    private BigDecimal invoiceTaxAmount;
    private String checkCode;
    private Integer ocrStatus;
    private BigDecimal ocrConfidence;
    private Integer verifyStatus;
}
