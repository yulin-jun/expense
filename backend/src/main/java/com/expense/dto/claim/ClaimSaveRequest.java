package com.expense.dto.claim;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/** 新建 / 修改报销单请求 */
@Data
public class ClaimSaveRequest {
    private String title;
    private Integer claimType;
    private Integer companyId;
    private String reason;
    /** 前端汇总金额，仅作参考，后端按明细重算 */
    private BigDecimal totalAmount;
    private List<ClaimItemRequest> items;
    /** 关联发票 ID 列表，支持一张报销单关联多张发票 */
    private List<Integer> invoiceIds;
}
