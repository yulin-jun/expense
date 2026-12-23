package com.expense.controller.claim;

import com.expense.dto.claim.ClaimQuery;
import com.expense.dto.claim.ClaimSaveRequest;
import com.expense.dto.claim.ClaimSubmitVo;
import com.expense.dto.claim.ClaimVo;
import com.expense.dto.common.PageResult;
import com.expense.dto.claim.VoidRequest;
import com.expense.entity.claim.ExpenseClaim;
import com.expense.entity.common.Result;
import com.expense.security.PermissionChecker;
import com.expense.service.claim.ClaimService;
import com.expense.service.invoice.InvoiceService;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

/**
 * 报销单增删改查与提交审批。
 * 查询需要 claim:list / claim:view，增改需要 claim:add / claim:edit，删除需要 claim:delete；
 * 数据访问范围由角色 data_scope 决定（全部 / 部门 / 本人 / 公司）。
 */
@RestController
@RequestMapping("/api/claim")
public class ClaimController {

    private static final Log log = LogFactory.getLog(ClaimController.class);

    @Autowired
    private ClaimService claimService;
    @Autowired
    private InvoiceService invoiceService;
    @Autowired
    private PermissionChecker permissionChecker;

    /** 报销单分页 */
    @GetMapping("/page")
    public Result<PageResult<ClaimVo>> page(ClaimQuery query) {
        permissionChecker.require("claim:list");
        PageResult<ClaimVo> page = claimService.page(query);
        log.info("查询报销单分页：pageNum=" + query.getPageNum() + "，pageSize=" + query.getPageSize()
                + "，status=" + query.getStatus() + "，claimType=" + query.getClaimType()
                + "，companyId=" + query.getCompanyId() + "，claimNo=" + query.getClaimNo()
                + "，返回 total=" + page.getTotal() + "，本页 " + recordsSize(page.getRecords()) + " 条");
        return Result.success(page);
    }

    /** 报销单详情（含明细与发票快照） */
    @GetMapping("/{id}")
    public Result<ClaimVo> detail(@PathVariable Integer id) {
        permissionChecker.require("claim:view");
        ClaimVo vo = claimService.detail(id);
        log.info("查询报销单详情：id=" + id + "，claimNo=" + vo.getClaimNo() + "，status=" + vo.getStatus()
                + "，金额=" + vo.getTotalAmount() + "，明细 " + recordsSize(vo.getItems()) + " 条");
        return Result.success(vo);
    }

    /** 新建报销单（草稿） */
    @PostMapping
    public Result<Map<String, Object>> create(@RequestBody ClaimSaveRequest req) {
        permissionChecker.require("claim:add");
        ExpenseClaim claim = claimService.create(req);
        // 报销单保存成功后，后台线程识别本次上传的发票，接口不等待识别结果
        if (req.getInvoiceIds() != null && !req.getInvoiceIds().isEmpty()) {
            invoiceService.triggerRecognize(claim.getId(), req.getInvoiceIds());
        }
        log.info("新建报销单：id=" + claim.getId() + "，claimNo=" + claim.getClaimNo()
                + "，金额=" + claim.getTotalAmount() + "，状态=" + claim.getStatus());
        return Result.success(toMeta(claim));
    }

    /** 修改报销单（草稿 / 审批驳回） */
    @PutMapping("/{id}")
    public Result<Map<String, Object>> update(@PathVariable Integer id, @RequestBody ClaimSaveRequest req) {
        permissionChecker.require("claim:edit");
        ExpenseClaim claim = claimService.update(id, req);
        log.info("修改报销单：id=" + id + "，claimNo=" + claim.getClaimNo()
                + "，金额=" + claim.getTotalAmount() + "，状态=" + claim.getStatus());
        return Result.success(toMeta(claim));
    }

    /** 删除报销单（逻辑删除） */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Integer id) {
        permissionChecker.require("claim:delete");
        claimService.delete(id);
        log.info("删除报销单：id=" + id);
        return Result.success();
    }

    /** 提交审批：校验发票后进入待审批 */
    @PostMapping("/{id}/submit")
    public Result<ClaimSubmitVo> submit(@PathVariable Integer id) {
        permissionChecker.requireAny("claim:edit", "claim:add");
        ClaimSubmitVo vo = claimService.submit(id);
        log.info("报销单提交审批：id=" + id + "，状态=" + vo.getStatus()
                + "，发票提示 " + recordsSize(vo.getInvoiceWarnings()) + " 条");
        return Result.success(vo);
    }

    /** 撤回提交：待审批 -> 草稿，撤回后可修改并重新提交 */
    @PostMapping("/{id}/withdraw")
    public Result<Map<String, Object>> withdraw(@PathVariable Integer id) {
        permissionChecker.requireAny("claim:edit", "claim:add");
        ExpenseClaim claim = claimService.withdraw(id);
        log.info("撤回报销单：id=" + id + "，claimNo=" + claim.getClaimNo() + "，状态恢复为 " + claim.getStatus());
        Map<String, Object> data = toMeta(claim);
        data.put("status", claim.getStatus());
        return Result.success(data);
    }

    /** 作废报销单（任何非支付/非作废状态） */
    @PostMapping("/{id}/void")
    public Result<Void> voidClaim(@PathVariable Integer id, @RequestBody(required = false) VoidRequest req) {
        permissionChecker.requireAny("claim:edit", "claim:delete");
        String reason = req == null ? "" : req.getReason();
        claimService.voidClaim(id, reason);
        log.info("作废报销单：id=" + id + "，原因=" + (reason == null || reason.isBlank() ? "未填写" : reason));
        return Result.success();
    }

    private static Map<String, Object> toMeta(ExpenseClaim claim) {
        Map<String, Object> data = new HashMap<>();
        data.put("id", claim.getId());
        data.put("claimNo", claim.getClaimNo());
        return data;
    }

    private static int recordsSize(java.util.List<?> list) {
        return list == null ? 0 : list.size();
    }
}
