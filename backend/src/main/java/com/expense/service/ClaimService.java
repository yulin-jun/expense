package com.expense.service;

import com.expense.dto.ClaimAuditVo;
import com.expense.dto.ClaimQuery;
import com.expense.dto.ClaimSaveRequest;
import com.expense.dto.ClaimVo;
import com.expense.dto.PageResult;
import com.expense.entity.ExpenseClaim;

/** 报销单增删改查与提交机审（审批流程暂未接入） */
public interface ClaimService {

    PageResult<ClaimVo> page(ClaimQuery query);

    ClaimVo detail(Integer id);

    ExpenseClaim create(ClaimSaveRequest req);

    ExpenseClaim update(Integer id, ClaimSaveRequest req);

    void delete(Integer id);

    InvoiceAuditService.AuditOutcome submit(Integer id);

    /** 撤回提交：待机审 / 待审批 -> 草稿，恢复可修改 */
    ExpenseClaim withdraw(Integer id);

    void voidClaim(Integer id, String reason);

    ClaimAuditVo auditDetail(Integer id);
}
