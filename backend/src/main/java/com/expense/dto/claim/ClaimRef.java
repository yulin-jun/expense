package com.expense.dto.claim;

import lombok.Data;

/** 单据引用（重复报销溯源） */
@Data
public class ClaimRef {
    private Integer id;
    private String claimNo;
}
