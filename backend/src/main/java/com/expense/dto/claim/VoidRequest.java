package com.expense.dto.claim;

import lombok.Data;

/** 作废原因请求 */
@Data
public class VoidRequest {
    private String reason;
}
