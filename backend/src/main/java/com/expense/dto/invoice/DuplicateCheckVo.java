package com.expense.dto.invoice;

import lombok.Data;

/** 重复报销校验结果 */
@Data
public class DuplicateCheckVo {
    private String invoiceNo;
    private boolean duplicated;
    private Integer claimId;
    private String claimNo;
    private String message;
}
