package com.expense.dto.claim;

import lombok.Data;

/** 报销单分页查询参数 */
@Data
public class ClaimQuery {
    private Integer pageNum = 1;
    private Integer pageSize = 10;
    /** 报销单号（模糊） */
    private String claimNo;
    /** 单据状态，见 ClaimDict.ClaimStatus */
    private Integer status;
    /** 报销类型，见 ClaimDict.ClaimType */
    private Integer claimType;
    /** 归属公司 */
    private Integer companyId;
    /** 提交起始日 yyyy-MM-dd */
    private String startDate;
    /** 提交截止日 yyyy-MM-dd */
    private String endDate;
}
