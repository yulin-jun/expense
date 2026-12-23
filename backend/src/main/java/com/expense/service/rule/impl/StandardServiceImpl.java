package com.expense.service.rule.impl;

import com.expense.dict.claim.ClaimDict;
import com.expense.dict.common.DictUtils;
import com.expense.dto.common.PageResult;
import com.expense.dto.rule.StandardQuery;
import com.expense.dto.rule.StandardSaveRequest;
import com.expense.entity.rule.ExpenseStandard;
import com.expense.mapper.rule.ExpenseStandardMapper;
import com.expense.service.rule.StandardService;
import com.expense.utils.ThreadLocalUtil;
import com.expense.utils.rule.CityLevelResolver;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

@Service
public class StandardServiceImpl implements StandardService {

    private static final Log log = LogFactory.getLog(StandardServiceImpl.class);
    private static final Pattern CODE_PATTERN = Pattern.compile("^[A-Za-z0-9_-]{2,32}$");

    @Autowired
    private ExpenseStandardMapper standardMapper;

    @Override
    public PageResult<ExpenseStandard> page(StandardQuery query) {
        StandardQuery q = query == null ? new StandardQuery() : query;
        int pageNum = q.getPageNum() == null || q.getPageNum() < 1 ? 1 : q.getPageNum();
        int pageSize = q.getPageSize() == null ? 10 : Math.min(Math.max(q.getPageSize(), 1), 100);
        String keyword = blankToNull(q.getKeyword());

        long total = standardMapper.count(keyword, q.getClaimType(), q.getExpenseType(), q.getCityLevel(), q.getStatus());
        List<ExpenseStandard> records = total == 0 ? new ArrayList<>()
                : standardMapper.page(keyword, q.getClaimType(), q.getExpenseType(), q.getCityLevel(),
                q.getStatus(), (pageNum - 1) * pageSize, pageSize);
        return new PageResult<>(total, records);
    }

    @Override
    public ExpenseStandard detail(Integer id) {
        return requireStandard(id);
    }

    @Override
    @Transactional
    public ExpenseStandard create(StandardSaveRequest req) {
        ExpenseStandard standard = new ExpenseStandard();
        fill(standard, req, null);
        standardMapper.insert(standard);
        log.info("新建费用标准：id=" + standard.getId() + "，code=" + standard.getStandardCode()
                + "，操作人=" + ThreadLocalUtil.getCurrentUserId());
        return standard;
    }

    @Override
    @Transactional
    public void update(Integer id, StandardSaveRequest req) {
        ExpenseStandard existing = requireStandard(id);
        fill(existing, req, id);
        standardMapper.update(existing);
        log.info("修改费用标准：id=" + id + "，code=" + existing.getStandardCode()
                + "，操作人=" + ThreadLocalUtil.getCurrentUserId());
    }

    @Override
    @Transactional
    public void delete(Integer id) {
        ExpenseStandard existing = requireStandard(id);
        standardMapper.logicalDelete(id);
        log.info("删除费用标准：id=" + id + "，code=" + existing.getStandardCode()
                + "，操作人=" + ThreadLocalUtil.getCurrentUserId());
    }

    @Override
    public ExpenseStandard match(Integer claimType, Integer expenseType, String jobLevel, Integer cityLevel) {
        if (claimType == null || expenseType == null || cityLevel == null) {
            throw new IllegalArgumentException("缺少匹配参数：claimType、expenseType、cityLevel 均为必填");
        }
        String job = blankToNull(jobLevel);
        return standardMapper.match(claimType, expenseType, job, cityLevel);
    }

    @Override
    public ExpenseStandard hint(Integer claimType, Integer expenseType, String city, String jobLevel) {
        if (claimType == null || expenseType == null) {
            return null;
        }
        Integer cityLevel = CityLevelResolver.resolve(city);
        return standardMapper.match(claimType, expenseType, blankToNull(jobLevel), cityLevel);
    }

    /* ------------------------------ 内部工具 ------------------------------ */

    private ExpenseStandard requireStandard(Integer id) {
        ExpenseStandard standard = id == null ? null : standardMapper.findById(id);
        if (standard == null) {
            throw new IllegalArgumentException("费用标准不存在");
        }
        return standard;
    }

    private void fill(ExpenseStandard standard, StandardSaveRequest req, Integer excludeId) {
        if (req == null) {
            throw new IllegalArgumentException("请求内容不能为空");
        }
        String code = trim(req.getStandardCode());
        if (!CODE_PATTERN.matcher(code).matches()) {
            throw new IllegalArgumentException("标准编码需为 2 ~ 32 位字母、数字、下划线或短横线");
        }
        Integer sameId = standardMapper.findIdByCode(code);
        if (sameId != null && !sameId.equals(excludeId)) {
            throw new IllegalArgumentException("标准编码已存在（含已删除标准）");
        }
        String name = trim(req.getStandardName());
        if (name.isEmpty()) {
            throw new IllegalArgumentException("请填写标准名称");
        }
        if (name.length() > 64) {
            throw new IllegalArgumentException("标准名称不能超过 64 个字符");
        }
        int claimType = req.getClaimType() == null ? 0 : req.getClaimType();
        if (claimType != 0 && !DictUtils.valid(ClaimDict.ClaimType.class, claimType)) {
            throw new IllegalArgumentException("适用报销类型不合法");
        }
        int expenseType = req.getExpenseType() == null ? 0 : req.getExpenseType();
        if (expenseType != 0 && !DictUtils.valid(ClaimDict.ExpenseType.class, expenseType)) {
            throw new IllegalArgumentException("适用费用类型不合法");
        }
        String jobLevel = trim(req.getJobLevel());
        if (jobLevel.isEmpty()) {
            jobLevel = "0";
        }
        if (jobLevel.length() > 16) {
            throw new IllegalArgumentException("适用职级不能超过 16 个字符");
        }
        int cityLevel = req.getCityLevel() == null ? 0 : req.getCityLevel();
        if (!DictUtils.valid(ClaimDict.CityLevel.class, cityLevel)) {
            throw new IllegalArgumentException("城市级别不合法");
        }
        int limitUnit = req.getLimitUnit() == null ? 1 : req.getLimitUnit();
        if (!DictUtils.valid(ClaimDict.LimitUnit.class, limitUnit)) {
            throw new IllegalArgumentException("限额单位不合法");
        }
        BigDecimal limitAmount = req.getLimitAmount() == null ? BigDecimal.ZERO : req.getLimitAmount();
        if (limitAmount.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("限额值不能小于 0");
        }
        BigDecimal exceedRatio = req.getExceedRatio() == null ? BigDecimal.ZERO : req.getExceedRatio();
        if (exceedRatio.compareTo(BigDecimal.ZERO) < 0 || exceedRatio.compareTo(new BigDecimal("100")) > 0) {
            throw new IllegalArgumentException("允许上浮比例需在 0 ~ 100 之间");
        }
        LocalDate effectiveDate = req.getEffectiveDate() == null ? LocalDate.now() : req.getEffectiveDate();
        if (req.getExpireDate() != null && req.getExpireDate().isBefore(effectiveDate)) {
            throw new IllegalArgumentException("失效日期不能早于生效日期");
        }
        int status = req.getStatus() == null ? 0 : req.getStatus();
        if (status != 0 && status != 1) {
            throw new IllegalArgumentException("状态值只能为 0（启用）或 1（停用）");
        }
        String remark = trim(req.getRemark());
        if (remark.length() > 255) {
            throw new IllegalArgumentException("备注不能超过 255 个字符");
        }

        standard.setStandardCode(code);
        standard.setStandardName(name);
        standard.setClaimType(claimType);
        standard.setExpenseType(expenseType);
        standard.setJobLevel(jobLevel);
        standard.setCityLevel(cityLevel);
        standard.setLimitAmount(limitAmount);
        standard.setLimitUnit(limitUnit);
        standard.setExceedRatio(exceedRatio);
        standard.setEffectiveDate(effectiveDate);
        standard.setExpireDate(req.getExpireDate());
        standard.setStatus(status);
        standard.setRemark(remark);
    }

    private String trim(String value) {
        return value == null ? "" : value.trim();
    }

    private String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String v = value.trim();
        return v.isEmpty() ? null : v;
    }
}
