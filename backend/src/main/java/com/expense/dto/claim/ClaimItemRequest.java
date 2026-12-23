package com.expense.dto.claim;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/** 报销单明细行请求 */
@Data
public class ClaimItemRequest {
    private Integer itemNo;
    private Integer expenseType;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate occurDate;
    private BigDecimal amount;
    private BigDecimal taxAmount;
    private String city;
    private String description;
    /** 关联发票池 ID，0 表示无票 */
    private Integer invoiceId;
    /** 手工发票号（仅无池内发票时保留） */
    private String invoiceNo;
}
