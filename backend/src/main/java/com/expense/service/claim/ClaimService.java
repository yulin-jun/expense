package com.expense.service.claim;

import com.expense.dto.claim.ClaimQuery;
import com.expense.dto.claim.ClaimSubmitVo;
import com.expense.dto.claim.ClaimSaveRequest;
import com.expense.dto.claim.ClaimVo;
import com.expense.dto.common.PageResult;
import com.expense.entity.claim.ExpenseClaim;

/** 报销单增删改查与提交审批（审批流程暂未接入） */
public interface ClaimService {

    PageResult<ClaimVo> page(ClaimQuery query);

    ClaimVo detail(Integer id);

    ExpenseClaim create(ClaimSaveRequest req);

    ExpenseClaim update(Integer id, ClaimSaveRequest req);

    void delete(Integer id);

    ClaimSubmitVo submit(Integer id);

    /** 撤回提交：待审批 -> 草稿，恢复可修改 */
    ExpenseClaim withdraw(Integer id);

    void voidClaim(Integer id, String reason);
}
