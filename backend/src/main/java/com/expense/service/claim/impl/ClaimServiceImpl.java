package com.expense.service.claim.impl;

import com.expense.dict.claim.ClaimDict;
import com.expense.dict.common.DictUtils;
import com.expense.dict.invoice.InvoiceDict;
import com.expense.dto.claim.ClaimItemRequest;
import com.expense.dto.claim.ClaimInvoiceVo;
import com.expense.dto.claim.ClaimItemVo;
import com.expense.dto.claim.ClaimQuery;
import com.expense.dto.claim.ClaimSubmitVo;
import com.expense.dto.claim.ClaimRef;
import com.expense.dto.claim.ClaimSaveRequest;
import com.expense.dto.claim.ClaimVo;
import com.expense.dto.common.PageResult;
import com.expense.dto.rule.RuleExecuteResult;
import com.expense.entity.org.Company;
import com.expense.entity.claim.ExpenseClaim;
import com.expense.entity.claim.ExpenseItem;
import com.expense.entity.invoice.Invoice;
import com.expense.entity.system.User;
import com.expense.exception.ForbiddenException;
import com.expense.mapper.org.CompanyMapper;
import com.expense.mapper.claim.ExpenseClaimMapper;
import com.expense.mapper.claim.ExpenseItemMapper;
import com.expense.mapper.invoice.InvoiceMapper;
import com.expense.mapper.system.UserMapper;
import com.expense.security.DataScopeFilter;
import com.expense.security.DataScopeService;
import com.expense.service.claim.ClaimService;
import com.expense.service.invoice.InvoiceService;
import com.expense.service.rule.RuleEngineService;
import com.expense.service.rule.RuleService;
import com.expense.utils.ThreadLocalUtil;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class ClaimServiceImpl implements ClaimService {

    private static final Log log = LogFactory.getLog(ClaimServiceImpl.class);
    private static final Object CLAIM_NO_LOCK = new Object();
    private static final DateTimeFormatter DAY_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("999999999999.99");
    /** 提交审批时等待发票异步识别的最大时长 */
    private static final long INVOICE_RECOGNITION_WAIT_MS = 20_000L;
    /** 从核验说明（发票识别信息）中提取发票号码 */
    private static final Pattern VERIFY_INVOICE_NO = Pattern.compile("发票号码[：:]\\s*([0-9A-Za-z]+)");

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
    private DataScopeService dataScopeService;
    @Autowired
    private InvoiceService invoiceService;
    @Autowired
    private RuleEngineService ruleEngineService;
    @Autowired
    private RuleService ruleService;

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
        List<ClaimInvoiceVo> invoices = new ArrayList<>();
        for (Invoice invoice : invoiceMapper.selectByClaimId(id)) {
            invoices.add(toInvoiceVo(invoice));
        }
        vo.setInvoices(invoices);
        vo.setRuleLogs(ruleService.listLogsByClaim(id));
        return vo;
    }

    @Override
    @Transactional
    public ExpenseClaim create(ClaimSaveRequest req) {
        User applicant = requireApplicant();
        validateHeader(req);
        Prepared prepared = prepareItems(req);
        prepared.invoices = prepareInvoices(req.getInvoiceIds(), null);
        prepared.invoiceAmount = sumInvoiceAmount(prepared.invoices);
        prepared.invoiceCount = prepared.invoices.size();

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
        Prepared prepared = prepareItems(req);
        prepared.invoices = prepareInvoices(req.getInvoiceIds(), id);
        prepared.invoiceAmount = sumInvoiceAmount(prepared.invoices);
        prepared.invoiceCount = prepared.invoices.size();

        // 记录修改前关联的发票，保存后仅对新关联的发票触发识别
        Set<Integer> oldInvoiceIds = new LinkedHashSet<>();
        for (Invoice old : invoiceMapper.selectByClaimId(id)) {
            oldInvoiceIds.add(old.getId());
        }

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
        // 修改后回到草稿，等待重新提交审批
        claim.setStatus(ClaimDict.ClaimStatus.DRAFT.getCode());
        claim.setSubmitTime(null);
        expenseClaimMapper.update(claim);
        saveItemsAndLinkInvoices(id, prepared);

        List<Integer> addedInvoiceIds = new ArrayList<>();
        for (Invoice inv : prepared.invoices) {
            if (!oldInvoiceIds.contains(inv.getId())) {
                addedInvoiceIds.add(inv.getId());
            }
        }
        if (!addedInvoiceIds.isEmpty()) {
            Integer claimId = id;
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    invoiceService.triggerRecognize(claimId, addedInvoiceIds);
                }
            });
        }
        log.info("修改报销单：id=" + id + "，claimNo=" + claim.getClaimNo()
                + "，金额=" + claim.getTotalAmount() + "，新关联发票 " + addedInvoiceIds.size()
                + " 张，操作人=" + ThreadLocalUtil.getCurrentUserId());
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
    public ClaimSubmitVo submit(Integer id) {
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
        // 等待异步识别完成并校验发票（校验在事务外执行，避免读不到线程回写的最新结果）
        waitForInvoiceRecognition(id);
        List<Invoice> invoices = invoiceMapper.selectByClaimId(id);
        validateInvoicesBeforeSubmit(claim, invoices);

        // 规则求值：仅按可视化条件执行，全量写入 rule_execute_log；拦截则阻断提交
        RuleExecuteResult ruleResult = ruleEngineService.execute(claim, items, invoices);
        if (!ruleResult.getBlockedMessages().isEmpty()) {
            throw new IllegalArgumentException("规则校验未通过：" + String.join("；", ruleResult.getBlockedMessages()));
        }

        claim.setStatus(ClaimDict.ClaimStatus.PENDING_APPROVAL.getCode());
        claim.setSubmitTime(LocalDateTime.now());
        expenseClaimMapper.updateStatus(claim);
        ClaimSubmitVo vo = new ClaimSubmitVo();
        vo.setStatus(claim.getStatus());
        vo.setInvoiceWarnings(buildInvoiceWarnings(claim, invoices));
        vo.setRuleWarnings(ruleResult.getWarningMessages());
        log.info("提交报销单：id=" + id + "，claimNo=" + claim.getClaimNo()
                + "，状态=" + claim.getStatus() + "，规则警告=" + ruleResult.getWarningMessages().size());
        return vo;
    }

    /** 等待报销单关联发票的异步识别完成，超时则提示稍后重试 */
    private void waitForInvoiceRecognition(Integer claimId) {
        // 兜底：存在待识别发票时补触发一次异步识别（认领幂等）
        List<Integer> waitingIds = new ArrayList<>();
        for (Invoice inv : invoiceMapper.selectByClaimId(claimId)) {
            Integer st = inv.getOcrStatus();
            if (st == null || st == InvoiceDict.OcrStatus.WAITING.getCode()) {
                waitingIds.add(inv.getId());
            }
        }
        if (!waitingIds.isEmpty()) {
            invoiceService.triggerRecognize(claimId, waitingIds);
        }

        long deadline = System.currentTimeMillis() + INVOICE_RECOGNITION_WAIT_MS;
        while (true) {
            boolean pending = false;
            for (Invoice invoice : invoiceMapper.selectByClaimId(claimId)) {
                Integer st = invoice.getOcrStatus();
                if (st == null || st == InvoiceDict.OcrStatus.WAITING.getCode()
                        || st == InvoiceDict.OcrStatus.PROCESSING.getCode()) {
                    pending = true;
                    break;
                }
            }
            if (!pending) {
                return;
            }
            if (System.currentTimeMillis() >= deadline) {
                throw new IllegalArgumentException("发票仍在识别中，请稍后重新提交");
            }
            try {
                Thread.sleep(500L);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalArgumentException("提交被中断，请稍后重新提交");
            }
        }
    }

    /** 提交审批校验：发票须识别成功（verifyStatus=1），且发票号码未被其他未作废报销单使用 */
    private void validateInvoicesBeforeSubmit(ExpenseClaim claim, List<Invoice> invoices) {
        List<String> errors = new ArrayList<>();
        for (Invoice invoice : invoices) {
            if (!Objects.equals(invoice.getVerifyStatus(), InvoiceDict.VerifyStatus.PASS.getCode())) {
                String reason = trim(invoice.getRemark());
                errors.add("存在识别失败的发票" + (reason.isEmpty() ? "" : "（" + reason + "）")
                        + "，请核对或移除后重新提交");
                continue;
            }
            String no = recognizedInvoiceNo(invoice);
            if (no.isEmpty()) {
                errors.add("存在未识别到发票号码的发票，请核对或移除后重新提交");
                continue;
            }
            ClaimRef other = invoiceMapper.findDuplicateClaim(no, claim.getId());
            if (other != null) {
                errors.add("该发票已报销，报销单号：" + other.getClaimNo());
            }
        }
        if (!errors.isEmpty()) {
            throw new IllegalArgumentException(String.join("；", errors));
        }
    }

    /** 从核验说明（发票识别信息）中取发票号码，兜底取发票号码字段 */
    private static String recognizedInvoiceNo(Invoice invoice) {
        String verifyRemark = invoice.getVerifyRemark();
        if (verifyRemark != null) {
            Matcher matcher = VERIFY_INVOICE_NO.matcher(verifyRemark);
            if (matcher.find()) {
                return matcher.group(1);
            }
        }
        return trim(invoice.getInvoiceNo());
    }

    @Override
    @Transactional
    public ExpenseClaim withdraw(Integer id) {
        ExpenseClaim claim = requireClaim(id);
        assertVisible(claim);
        ClaimDict.ClaimStatus status = DictUtils.find(ClaimDict.ClaimStatus.class, claim.getStatus());
        if (status == null || !status.canWithdraw()) {
            throw new IllegalArgumentException("仅待审批的报销单可撤回修改");
        }
        claim.setStatus(ClaimDict.ClaimStatus.DRAFT.getCode());
        claim.setSubmitTime(null);
        expenseClaimMapper.updateStatus(claim);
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
            throw new IllegalArgumentException("当前状态不允许修改（仅草稿或审批驳回状态可操作；待审批状态请先撤回）");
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

    private Prepared prepareItems(ClaimSaveRequest req) {
        List<ClaimItemRequest> reqItems = req.getItems();
        if (reqItems == null || reqItems.isEmpty()) {
            throw new IllegalArgumentException("请至少添加一条费用明细");
        }
        List<ExpenseItem> items = new ArrayList<>();
        BigDecimal totalAmount = BigDecimal.ZERO;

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

            ExpenseItem item = new ExpenseItem();
            item.setItemNo(row);
            item.setExpenseType(r.getExpenseType());
            item.setOccurDate(r.getOccurDate());
            item.setAmount(amount);
            item.setTaxAmount(tax);
            item.setCity(city);
            item.setDescription(description);
            // 历史快照列保留默认值，发票改为报销单级关联
            item.setInvoiceId(0);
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

            totalAmount = totalAmount.add(amount);
            items.add(item);
        }

        Prepared prepared = new Prepared();
        prepared.items = items;
        prepared.totalAmount = totalAmount.setScale(2, RoundingMode.HALF_UP);
        return prepared;
    }

    /** 校验并加载报销单关联的发票列表 */
    private List<Invoice> prepareInvoices(List<Integer> invoiceIds, Integer currentClaimId) {
        if (invoiceIds == null || invoiceIds.isEmpty()) {
            return new ArrayList<>();
        }
        Integer userId = ThreadLocalUtil.getCurrentUserId();
        DataScopeFilter filter = dataScopeService.currentFilter();
        List<Invoice> invoices = new ArrayList<>();
        Set<Integer> seen = new LinkedHashSet<>();
        for (Integer invoiceId : invoiceIds) {
            if (invoiceId == null || invoiceId <= 0) {
                throw new IllegalArgumentException("关联发票无效");
            }
            if (!seen.add(invoiceId)) {
                throw new IllegalArgumentException("同一张发票不能重复关联");
            }
            Invoice inv = invoiceMapper.findById(invoiceId);
            if (inv == null) {
                throw new IllegalArgumentException("关联的发票不存在");
            }
            if (!filter.isAll() && !Objects.equals(inv.getUploaderId(), userId)) {
                throw new ForbiddenException("无权使用所选发票（不在当前用户数据权限范围内）");
            }
            boolean linkedToThis = currentClaimId != null && Objects.equals(inv.getClaimId(), currentClaimId);
            boolean linkedToOther = inv.getClaimId() != null && inv.getClaimId() > 0 && !linkedToThis;
            if (linkedToOther) {
                throw new IllegalArgumentException("发票 " + displayInvoiceNo(inv) + " 已被其他报销单使用");
            }
            if (!linkedToThis && inv.getUseFlag() != null && inv.getUseFlag() != 0) {
                throw new IllegalArgumentException("发票 " + displayInvoiceNo(inv) + " 已被使用或作废");
            }
            invoices.add(inv);
        }
        return invoices;
    }

    private BigDecimal sumInvoiceAmount(List<Invoice> invoices) {
        BigDecimal sum = BigDecimal.ZERO;
        for (Invoice invoice : invoices) {
            sum = sum.add(nvl(invoice.getTotalAmount()));
        }
        return sum.setScale(2, RoundingMode.HALF_UP);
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
            int duplicateFlag = 0;
            if (invoice.getInvoiceNo() != null && !invoice.getInvoiceNo().isBlank()
                    && invoiceMapper.countOtherActiveUsage(invoice.getInvoiceNo(), claimId) > 0) {
                duplicateFlag = 1;
            }
            invoiceMapper.updateDuplicateFlag(invoice.getId(), duplicateFlag);
        }
    }

    /** 提交审批时的发票提示：识别失败或已被其他报销单使用（不拦截提交） */
    private List<String> buildInvoiceWarnings(ExpenseClaim claim, List<Invoice> invoices) {
        List<String> warnings = new ArrayList<>();
        for (Invoice invoice : invoices) {
            String no = invoice.getInvoiceNo() == null ? "" : invoice.getInvoiceNo().trim();
            String label = no.isEmpty() ? "发票#" + invoice.getId() : "发票 " + no;
            if (invoice.getOcrStatus() == null || invoice.getOcrStatus() != 2) {
                String reason = invoice.getRemark() == null || invoice.getRemark().isBlank()
                        ? "请核对发票原件" : invoice.getRemark();
                warnings.add(label + " 识别失败：" + reason);
            }
            if (!no.isEmpty()) {
                ClaimRef other = invoiceMapper.findDuplicateClaim(no, claim.getId());
                if (other != null) {
                    warnings.add("发票号码 " + no + " 已被报销单 " + other.getClaimNo() + " 使用，疑似重复报销");
                }
            }
        }
        return warnings;
    }

    private ClaimInvoiceVo toInvoiceVo(Invoice invoice) {
        ClaimInvoiceVo vo = new ClaimInvoiceVo();
        vo.setId(invoice.getId());
        vo.setInvoiceNo(invoice.getInvoiceNo());
        vo.setInvoiceType(invoice.getInvoiceType());
        vo.setInvoiceDate(invoice.getInvoiceDate());
        vo.setOcrStatus(invoice.getOcrStatus());
        vo.setOcrConfidence(invoice.getOcrConfidence());
        vo.setVerifyStatus(invoice.getVerifyStatus());
        vo.setDuplicateFlag(invoice.getDuplicateFlag());
        vo.setRemark(invoice.getRemark());
        return vo;
    }

    private static String displayInvoiceNo(Invoice inv) {
        return inv.getInvoiceNo() == null || inv.getInvoiceNo().isBlank() ? "#" + inv.getId() : inv.getInvoiceNo();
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
