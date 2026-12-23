package com.expense.service.claim.impl;

import com.expense.dict.claim.ClaimDict;
import com.expense.dict.common.DictUtils;
import com.expense.dto.claim.ClaimAuditVo;
import com.expense.dto.claim.ClaimItemRequest;
import com.expense.dto.claim.ClaimItemVo;
import com.expense.dto.claim.ClaimQuery;
import com.expense.dto.claim.ClaimSaveRequest;
import com.expense.dto.claim.ClaimVo;
import com.expense.dto.common.PageResult;
import com.expense.entity.org.Company;
import com.expense.entity.claim.ExpenseClaim;
import com.expense.entity.claim.ExpenseItem;
import com.expense.entity.invoice.Invoice;
import com.expense.entity.rule.RuleExecuteLog;
import com.expense.entity.system.User;
import com.expense.exception.ForbiddenException;
import com.expense.mapper.org.CompanyMapper;
import com.expense.mapper.claim.ExpenseClaimMapper;
import com.expense.mapper.claim.ExpenseItemMapper;
import com.expense.mapper.invoice.InvoiceMapper;
import com.expense.mapper.rule.RuleExecuteLogMapper;
import com.expense.mapper.system.UserMapper;
import com.expense.security.DataScopeFilter;
import com.expense.security.DataScopeService;
import com.expense.service.claim.ClaimService;
import com.expense.service.claim.InvoiceAuditService;
import com.expense.utils.ThreadLocalUtil;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Service
public class ClaimServiceImpl implements ClaimService {

    private static final Log log = LogFactory.getLog(ClaimServiceImpl.class);
    private static final Object CLAIM_NO_LOCK = new Object();
    private static final DateTimeFormatter DAY_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("999999999999.99");

    @Autowired
    private ExpenseClaimMapper expenseClaimMapper;
    @Autowired
    private ExpenseItemMapper expenseItemMapper;
    @Autowired
    private InvoiceMapper invoiceMapper;
    @Autowired
    private CompanyMapper companyMapper;
    @Autowired
    private UserMapper userMapper;
    @Autowired
    private RuleExecuteLogMapper ruleExecuteLogMapper;
    @Autowired
    private DataScopeService dataScopeService;
    @Autowired
    private InvoiceAuditService invoiceAuditService;

    @Override
    public PageResult<ClaimVo> page(ClaimQuery query) {
        ClaimQuery q = query == null ? new ClaimQuery() : query;
        int pageNum = q.getPageNum() == null || q.getPageNum() < 1 ? 1 : q.getPageNum();
        int pageSize = q.getPageSize() == null ? 10 : Math.min(Math.max(q.getPageSize(), 1), 100);
        q.setClaimNo(trimToNull(q.getClaimNo()));
        q.setStartDate(trimToNull(q.getStartDate()));
        q.setEndDate(trimToNull(q.getEndDate()));

        DataScopeFilter filter = dataScopeService.currentFilter();
        long total = expenseClaimMapper.count(q, filter);
        List<ClaimVo> records = total == 0 ? new ArrayList<>()
                : expenseClaimMapper.page(q, filter, (pageNum - 1) * pageSize, pageSize);
        return new PageResult<>(total, records);
    }

    @Override
    public ClaimVo detail(Integer id) {
        ExpenseClaim claim = requireClaim(id);
        assertVisible(claim);
        ClaimVo vo = new ClaimVo();
        BeanUtils.copyProperties(claim, vo);
        List<ClaimItemVo> items = new ArrayList<>();
        for (ExpenseItem item : expenseItemMapper.selectByClaimId(id)) {
            ClaimItemVo itemVo = new ClaimItemVo();
            BeanUtils.copyProperties(item, itemVo);
            items.add(itemVo);
        }
        vo.setItems(items);
        return vo;
    }

    @Override
    @Transactional
    public ExpenseClaim create(ClaimSaveRequest req) {
        User applicant = requireApplicant();
        validateHeader(req);
        Prepared prepared = prepareItems(req, null, null);

        ExpenseClaim claim = new ExpenseClaim();
        claim.setApplicantId(applicant.getId());
        claim.setApplicantName(applicant.getRealName() == null ? applicant.getUsername() : applicant.getRealName());
        claim.setDeptId(applicant.getDeptId() == null ? 0 : applicant.getDeptId());
        claim.setCompanyId(req.getCompanyId());
        claim.setClaimType(req.getClaimType());
        claim.setTitle(req.getTitle().trim());
        claim.setReason(req.getReason() == null ? "" : req.getReason().trim());
        claim.setTotalAmount(prepared.totalAmount);
        claim.setInvoiceAmount(prepared.invoiceAmount);
        claim.setInvoiceCount(prepared.invoiceCount);
        claim.setStatus(ClaimDict.ClaimStatus.DRAFT.getCode());
        claim.setAuditResult(ClaimDict.AuditResult.NOT_EXECUTED.getCode());
        claim.setRiskLevel(ClaimDict.RiskLevel.LOW.getCode());
        claim.setRiskScore(0);
        claim.setHitRuleCount(0);
        claim.setAuditSummary("");
        claim.setCurrentNodeNo(0);
        claim.setCurrentApproverId(0);
        claim.setPayAmount(BigDecimal.ZERO);
        claim.setRemark("");

        synchronized (CLAIM_NO_LOCK) {
            claim.setClaimNo(nextClaimNo());
            expenseClaimMapper.insert(claim);
        }
        saveItemsAndLinkInvoices(claim.getId(), prepared);
        log.info("新建报销单：id=" + claim.getId() + "，claimNo=" + claim.getClaimNo()
                + "，金额=" + claim.getTotalAmount() + "，操作人=" + ThreadLocalUtil.getCurrentUserId());
        return claim;
    }

    @Override
    @Transactional
    public ExpenseClaim update(Integer id, ClaimSaveRequest req) {
        ExpenseClaim claim = requireClaim(id);
        assertVisible(claim);
        requireEditable(claim);
        validateHeader(req);
        Prepared prepared = prepareItems(req, id, claim);

        // 先释放旧发票关联并作废旧明细，再按本次提交重建
        invoiceMapper.releaseByClaimId(id);
        expenseItemMapper.logicalDeleteByClaimId(id);

        claim.setTitle(req.getTitle().trim());
        claim.setClaimType(req.getClaimType());
        claim.setCompanyId(req.getCompanyId());
        claim.setReason(req.getReason() == null ? "" : req.getReason().trim());
        claim.setTotalAmount(prepared.totalAmount);
        claim.setInvoiceAmount(prepared.invoiceAmount);
        claim.setInvoiceCount(prepared.invoiceCount);
        // 修改后回到草稿，等待重新提交机审
        claim.setStatus(ClaimDict.ClaimStatus.DRAFT.getCode());
        claim.setAuditResult(ClaimDict.AuditResult.NOT_EXECUTED.getCode());
        claim.setRiskLevel(ClaimDict.RiskLevel.LOW.getCode());
        claim.setRiskScore(0);
        claim.setHitRuleCount(0);
        claim.setAuditSummary("");
        claim.setSubmitTime(null);
        claim.setAuditTime(null);
        expenseClaimMapper.update(claim);
        saveItemsAndLinkInvoices(id, prepared);
        log.info("修改报销单：id=" + id + "，claimNo=" + claim.getClaimNo()
                + "，金额=" + claim.getTotalAmount() + "，操作人=" + ThreadLocalUtil.getCurrentUserId());
        return claim;
    }

    @Override
    @Transactional
    public void delete(Integer id) {
        ExpenseClaim claim = requireClaim(id);
        assertVisible(claim);
        requireEditable(claim);
        invoiceMapper.releaseByClaimId(id);
        expenseItemMapper.logicalDeleteByClaimId(id);
        expenseClaimMapper.logicalDelete(id);
        log.info("删除报销单：id=" + id + "，claimNo=" + claim.getClaimNo()
                + "，操作人=" + ThreadLocalUtil.getCurrentUserId());
    }

    @Override
    @Transactional
    public InvoiceAuditService.AuditOutcome submit(Integer id) {
        ExpenseClaim claim = requireClaim(id);
        assertVisible(claim);
        ClaimDict.ClaimStatus status = DictUtils.find(ClaimDict.ClaimStatus.class, claim.getStatus());
        if (status == null || !status.isEditable()) {
            throw new IllegalArgumentException("当前状态不允许提交");
        }
        List<ExpenseItem> items = expenseItemMapper.selectByClaimId(id);
        if (items.isEmpty()) {
            throw new IllegalArgumentException("请至少添加一条费用明细");
        }
        InvoiceAuditService.AuditOutcome outcome = invoiceAuditService.audit(claim, items);
        LocalDateTime now = LocalDateTime.now();
        claim.setStatus(outcome.getStatus());
        claim.setAuditResult(outcome.getAuditResult());
        claim.setRiskLevel(outcome.getRiskLevel());
        claim.setRiskScore(outcome.getRiskScore());
        claim.setHitRuleCount(outcome.getHitRuleCount());
        claim.setAuditSummary(outcome.getAuditSummary());
        claim.setSubmitTime(now);
        claim.setAuditTime(now);
        expenseClaimMapper.updateStatus(claim);
        log.info("提交报销单机审：id=" + id + "，claimNo=" + claim.getClaimNo()
                + "，状态=" + claim.getStatus() + "，结论=" + outcome.getAuditSummary());
        return outcome;
    }

    @Override
    @Transactional
    public ExpenseClaim withdraw(Integer id) {
        ExpenseClaim claim = requireClaim(id);
        assertVisible(claim);
        ClaimDict.ClaimStatus status = DictUtils.find(ClaimDict.ClaimStatus.class, claim.getStatus());
        if (status == null || !status.canWithdraw()) {
            throw new IllegalArgumentException("仅待机审或待审批的报销单可撤回修改");
        }
        claim.setStatus(ClaimDict.ClaimStatus.DRAFT.getCode());
        claim.setAuditResult(ClaimDict.AuditResult.NOT_EXECUTED.getCode());
        claim.setRiskLevel(ClaimDict.RiskLevel.LOW.getCode());
        claim.setRiskScore(0);
        claim.setHitRuleCount(0);
        claim.setAuditSummary("");
        claim.setSubmitTime(null);
        claim.setAuditTime(null);
        expenseClaimMapper.updateStatus(claim);
        ruleExecuteLogMapper.deleteByClaimId(id);
        log.info("撤回报销单：" + id + "，claimNo=" + claim.getClaimNo()
                + "，操作人=" + ThreadLocalUtil.getCurrentUserId());
        return claim;
    }

    @Override
    @Transactional
    public void voidClaim(Integer id, String reason) {
        ExpenseClaim claim = requireClaim(id);
        assertVisible(claim);
        ClaimDict.ClaimStatus status = DictUtils.find(ClaimDict.ClaimStatus.class, claim.getStatus());
        if (status != null && status.isFinished()) {
            throw new IllegalArgumentException("已支付或已作废的报销单不能再次作废");
        }
        String why = reason == null ? "" : reason.trim();
        if (why.length() > 200) {
            throw new IllegalArgumentException("作废原因不能超过 200 个字符");
        }
        if (!why.isEmpty()) {
            String existing = claim.getRemark() == null ? "" : claim.getRemark().trim();
            String appended = (existing.isEmpty() ? "" : existing + "；") + "作废原因：" + why;
            claim.setRemark(appended.length() > 255 ? appended.substring(0, 255) : appended);
        }
        claim.setStatus(ClaimDict.ClaimStatus.VOIDED.getCode());
        expenseClaimMapper.updateStatus(claim);
        invoiceMapper.releaseByClaimId(id);
        log.info("作废报销单：id=" + id + "，claimNo=" + claim.getClaimNo()
                + "，原因=" + why + "，操作人=" + ThreadLocalUtil.getCurrentUserId());
    }

    @Override
    public ClaimAuditVo auditDetail(Integer id) {
        ExpenseClaim claim = requireClaim(id);
        assertVisible(claim);
        ClaimAuditVo vo = new ClaimAuditVo();
        vo.setClaimId(claim.getId());
        vo.setAuditResult(claim.getAuditResult());
        vo.setRiskLevel(claim.getRiskLevel());
        vo.setRiskScore(claim.getRiskScore());
        vo.setHitRuleCount(claim.getHitRuleCount());
        vo.setAuditSummary(claim.getAuditSummary());

        Map<Integer, Integer> itemNoById = new HashMap<>();
        for (ExpenseItem item : expenseItemMapper.selectByClaimId(id)) {
            itemNoById.put(item.getId(), item.getItemNo());
        }
        List<ClaimAuditVo.Hit> hits = new ArrayList<>();
        for (RuleExecuteLog row : ruleExecuteLogMapper.selectHitsByClaimId(id)) {
            ClaimAuditVo.Hit hit = new ClaimAuditVo.Hit();
            hit.setId(row.getId());
            hit.setRuleId(row.getRuleId());
            hit.setRuleCode(row.getRuleCode());
            hit.setRuleName(row.getRuleName());
            hit.setAction(row.getAction());
            hit.setScore(row.getRiskScore());
            hit.setTargetType(row.getTargetType());
            hit.setTargetId(row.getTargetId());
            if (Objects.equals(row.getTargetType(), 2)) {
                hit.setTargetNo(itemNoById.get(row.getTargetId()));
            }
            hit.setActualValue(row.getActualValue());
            hit.setExpectValue(row.getExpectValue());
            hit.setMessage(row.getMessage());
            hits.add(hit);
        }
        vo.setHits(hits);
        return vo;
    }

    /* ------------------------------ 内部工具 ------------------------------ */

    private User requireApplicant() {
        Integer userId = ThreadLocalUtil.getCurrentUserId();
        User user = userId == null ? null : userMapper.findById(userId);
        if (user == null) {
            throw new IllegalArgumentException("当前登录用户不存在");
        }
        return user;
    }

    private ExpenseClaim requireClaim(Integer id) {
        ExpenseClaim claim = id == null ? null : expenseClaimMapper.findById(id);
        if (claim == null) {
            throw new IllegalArgumentException("报销单不存在");
        }
        return claim;
    }

    private void requireEditable(ExpenseClaim claim) {
        ClaimDict.ClaimStatus status = DictUtils.find(ClaimDict.ClaimStatus.class, claim.getStatus());
        if (status == null || !status.isEditable()) {
            throw new IllegalArgumentException("当前状态不允许修改（仅草稿、机审拦截或审批驳回状态可操作；待审批状态请先撤回）");
        }
    }

    private void assertVisible(ExpenseClaim claim) {
        DataScopeFilter filter = dataScopeService.currentFilter();
        if (filter.isAll()) {
            return;
        }
        if (filter.getCompanyIds().contains(claim.getCompanyId())) {
            return;
        }
        if (filter.getDeptIds().contains(claim.getDeptId())) {
            return;
        }
        if (filter.isSelfOnly() && Objects.equals(ThreadLocalUtil.getCurrentUserId(), claim.getApplicantId())) {
            return;
        }
        throw new ForbiddenException("无权访问该报销单（不在当前用户的数据权限范围内）");
    }

    private void validateHeader(ClaimSaveRequest req) {
        if (req == null) {
            throw new IllegalArgumentException("请求内容不能为空");
        }
        String title = req.getTitle() == null ? "" : req.getTitle().trim();
        if (title.length() < 4 || title.length() > 128) {
            throw new IllegalArgumentException("报销事由长度为 4 ~ 128 个字符");
        }
        if (!DictUtils.valid(ClaimDict.ClaimType.class, req.getClaimType())) {
            throw new IllegalArgumentException("请选择有效的报销类型");
        }
        if (req.getCompanyId() == null || req.getCompanyId() <= 0) {
            throw new IllegalArgumentException("请选择归属公司");
        }
        Company company = companyMapper.findById(req.getCompanyId());
        if (company == null) {
            throw new IllegalArgumentException("归属公司不存在");
        }
        Set<Integer> allowed = dataScopeService.visibleCompanyIds();
        if (allowed != null && !allowed.contains(req.getCompanyId())) {
            throw new ForbiddenException("所选归属公司不在当前用户的数据权限范围内");
        }
        if (req.getReason() != null && req.getReason().trim().length() > 500) {
            throw new IllegalArgumentException("事由说明不能超过 500 个字符");
        }
    }

    private Prepared prepareItems(ClaimSaveRequest req, Integer currentClaimId, ExpenseClaim currentClaim) {
        List<ClaimItemRequest> reqItems = req.getItems();
        if (reqItems == null || reqItems.isEmpty()) {
            throw new IllegalArgumentException("请至少添加一条费用明细");
        }
        Integer userId = ThreadLocalUtil.getCurrentUserId();
        DataScopeFilter filter = dataScopeService.currentFilter();
        List<ExpenseItem> items = new ArrayList<>();
        Map<Integer, Invoice> linked = new LinkedHashMap<>();
        Set<Integer> seenInvoiceIds = new LinkedHashSet<>();
        BigDecimal totalAmount = BigDecimal.ZERO;
        BigDecimal invoiceAmount = BigDecimal.ZERO;

        for (int i = 0; i < reqItems.size(); i++) {
            int row = i + 1;
            ClaimItemRequest r = reqItems.get(i);
            if (r == null) {
                throw new IllegalArgumentException("第 " + row + " 行费用明细不能为空");
            }
            if (!DictUtils.valid(ClaimDict.ExpenseType.class, r.getExpenseType())) {
                throw new IllegalArgumentException("第 " + row + " 行费用类型无效");
            }
            BigDecimal amount = r.getAmount();
            if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException("第 " + row + " 行报销金额必须大于 0");
            }
            amount = amount.setScale(2, RoundingMode.HALF_UP);
            if (amount.compareTo(MAX_AMOUNT) > 0) {
                throw new IllegalArgumentException("第 " + row + " 行报销金额超出允许范围");
            }
            BigDecimal tax = r.getTaxAmount() == null ? BigDecimal.ZERO : r.getTaxAmount();
            if (tax.compareTo(BigDecimal.ZERO) < 0) {
                throw new IllegalArgumentException("第 " + row + " 行税额不能为负数");
            }
            tax = tax.setScale(2, RoundingMode.HALF_UP);
            String city = limit(trim(r.getCity()), 64, "第 " + row + " 行发生城市");
            String description = limit(trim(r.getDescription()), 255, "第 " + row + " 行费用说明");
            int invoiceId = r.getInvoiceId() == null ? 0 : r.getInvoiceId();
            if (invoiceId < 0) {
                throw new IllegalArgumentException("第 " + row + " 行关联发票无效");
            }

            ExpenseItem item = new ExpenseItem();
            item.setItemNo(row);
            item.setExpenseType(r.getExpenseType());
            item.setOccurDate(r.getOccurDate());
            item.setAmount(amount);
            item.setTaxAmount(tax);
            item.setCity(city);
            item.setDescription(description);
            item.setInvoiceId(invoiceId);
            // 快照字段默认值（NOT NULL 列）
            item.setInvoiceNo("");
            item.setInvoiceCode("");
            item.setInvoiceType(0);
            item.setInvoiceDate(null);
            item.setSellerName("");
            item.setSellerTaxNo("");
            item.setBuyerName("");
            item.setInvoiceAmount(BigDecimal.ZERO);
            item.setInvoiceTaxAmount(BigDecimal.ZERO);
            item.setCheckCode("");
            item.setOcrStatus(0);
            item.setOcrConfidence(BigDecimal.ZERO);
            item.setVerifyStatus(0);

            if (invoiceId > 0) {
                if (!seenInvoiceIds.add(invoiceId)) {
                    throw new IllegalArgumentException("同一张发票不能重复关联到多条明细");
                }
                Invoice inv = invoiceMapper.findById(invoiceId);
                if (inv == null) {
                    throw new IllegalArgumentException("第 " + row + " 行关联的发票不存在");
                }
                if (!filter.isAll() && !Objects.equals(inv.getUploaderId(), userId)) {
                    throw new ForbiddenException("无权使用第 " + row + " 行所选发票（不在当前用户数据权限范围内）");
                }
                boolean linkedToThis = currentClaimId != null && Objects.equals(inv.getClaimId(), currentClaimId);
                boolean linkedToOther = inv.getClaimId() != null && inv.getClaimId() > 0 && !linkedToThis;
                if (linkedToOther) {
                    throw new IllegalArgumentException("发票 " + displayInvoiceNo(inv) + " 已被其他报销单使用");
                }
                if (!linkedToThis && inv.getUseFlag() != null && inv.getUseFlag() != 0) {
                    throw new IllegalArgumentException("发票 " + displayInvoiceNo(inv) + " 已被使用或作废");
                }
                snapshotInvoice(item, inv);
                linked.put(invoiceId, inv);
                invoiceAmount = invoiceAmount.add(nvl(inv.getTotalAmount()));
            } else {
                String manualNo = trim(r.getInvoiceNo());
                if (manualNo.length() > 32) {
                    throw new IllegalArgumentException("第 " + row + " 行发票号码不能超过 32 个字符");
                }
                item.setInvoiceNo(manualNo);
            }
            totalAmount = totalAmount.add(amount);
            items.add(item);
        }

        Prepared prepared = new Prepared();
        prepared.items = items;
        prepared.invoices = new ArrayList<>(linked.values());
        prepared.totalAmount = totalAmount.setScale(2, RoundingMode.HALF_UP);
        prepared.invoiceAmount = invoiceAmount.setScale(2, RoundingMode.HALF_UP);
        prepared.invoiceCount = linked.size();
        return prepared;
    }

    private void snapshotInvoice(ExpenseItem item, Invoice inv) {
        item.setInvoiceNo(inv.getInvoiceNo() == null ? "" : inv.getInvoiceNo());
        item.setInvoiceCode(inv.getInvoiceCode() == null ? "" : inv.getInvoiceCode());
        item.setInvoiceType(inv.getInvoiceType() == null ? 0 : inv.getInvoiceType());
        item.setInvoiceDate(inv.getInvoiceDate());
        item.setSellerName(inv.getSellerName() == null ? "" : inv.getSellerName());
        item.setSellerTaxNo(inv.getSellerTaxNo() == null ? "" : inv.getSellerTaxNo());
        item.setBuyerName(inv.getBuyerName() == null ? "" : inv.getBuyerName());
        item.setInvoiceAmount(nvl(inv.getTotalAmount()));
        item.setInvoiceTaxAmount(nvl(inv.getTaxAmount()));
        item.setCheckCode(inv.getCheckCode() == null ? "" : inv.getCheckCode());
        item.setOcrStatus(inv.getOcrStatus() == null ? 0 : inv.getOcrStatus());
        item.setOcrConfidence(nvl(inv.getOcrConfidence()));
        item.setVerifyStatus(inv.getVerifyStatus() == null ? 0 : inv.getVerifyStatus());
    }

    private void saveItemsAndLinkInvoices(Integer claimId, Prepared prepared) {
        for (ExpenseItem item : prepared.items) {
            item.setClaimId(claimId);
        }
        expenseItemMapper.batchInsert(prepared.items);
        for (Invoice invoice : prepared.invoices) {
            if (invoiceMapper.linkToClaim(invoice.getId(), claimId) != 1) {
                throw new IllegalArgumentException("发票 " + displayInvoiceNo(invoice) + " 已被其他报销单使用");
            }
        }
    }

    private String nextClaimNo() {
        String prefix = "BX" + LocalDate.now().format(DAY_FMT);
        String max = expenseClaimMapper.findMaxClaimNoByPrefix(prefix);
        int seq = 1;
        if (max != null && max.length() > prefix.length()) {
            try {
                seq = Integer.parseInt(max.substring(prefix.length())) + 1;
            } catch (NumberFormatException ignored) {
                seq = 1;
            }
        }
        return prefix + String.format("%04d", seq);
    }

    private static String displayInvoiceNo(Invoice inv) {
        return inv.getInvoiceNo() == null || inv.getInvoiceNo().isBlank() ? "#" + inv.getId() : inv.getInvoiceNo();
    }

    private static BigDecimal nvl(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String s = value.trim();
        return s.isEmpty() ? null : s;
    }

    private static String limit(String value, int max, String label) {
        if (value.length() > max) {
            throw new IllegalArgumentException(label + "不能超过 " + max + " 个字符");
        }
        return value;
    }

    /** 校验后的明细与汇总结果 */
    private static class Prepared {
        List<ExpenseItem> items;
        List<Invoice> invoices;
        BigDecimal totalAmount;
        BigDecimal invoiceAmount;
        int invoiceCount;
    }
}
