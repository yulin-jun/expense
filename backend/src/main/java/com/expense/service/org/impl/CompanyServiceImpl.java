package com.expense.service.org.impl;

import com.expense.dto.org.CompanyOption;
import com.expense.dto.org.CompanyQuery;
import com.expense.dto.org.CompanySaveRequest;
import com.expense.dto.org.CompanyVo;
import com.expense.dto.common.PageResult;
import com.expense.entity.org.Company;
import com.expense.exception.ForbiddenException;
import com.expense.mapper.org.CompanyMapper;
import com.expense.mapper.org.DepartmentMapper;
import com.expense.security.DataScopeService;
import com.expense.service.org.CompanyService;
import com.expense.utils.ThreadLocalUtil;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

@Service
public class CompanyServiceImpl implements CompanyService {

    private static final Log log = LogFactory.getLog(CompanyServiceImpl.class);
    private static final Pattern CODE_PATTERN = Pattern.compile("^[A-Za-z0-9_-]{2,32}$");

    @Autowired
    private CompanyMapper companyMapper;
    @Autowired
    private DepartmentMapper departmentMapper;
    @Autowired
    private DataScopeService dataScopeService;

    @Override
    public PageResult<CompanyVo> page(CompanyQuery query) {
        CompanyQuery q = query == null ? new CompanyQuery() : query;
        int pageNum = q.getPageNum() == null || q.getPageNum() < 1 ? 1 : q.getPageNum();
        int pageSize = q.getPageSize() == null ? 10 : Math.min(Math.max(q.getPageSize(), 1), 100);
        String keyword = q.getKeyword() == null ? null : q.getKeyword().trim();
        if (keyword != null && keyword.isEmpty()) {
            keyword = null;
        }

        List<Integer> visibleIds = resolveVisibleIds();
        if (visibleIds != null && visibleIds.isEmpty()) {
            return new PageResult<>(0, new ArrayList<>());
        }
        long total = companyMapper.count(keyword, q.getStatus(), visibleIds);
        List<CompanyVo> records = total == 0 ? new ArrayList<>()
                : companyMapper.page(keyword, q.getStatus(), visibleIds, (pageNum - 1) * pageSize, pageSize);
        return new PageResult<>(total, records);
    }

    @Override
    public CompanyVo detail(Integer id) {
        Company existing = requireCompany(id);
        checkAccess(existing.getId());
        return companyMapper.findVoById(id);
    }

    @Override
    @Transactional
    public Company create(CompanySaveRequest req) {
        Company company = new Company();
        fill(company, req, null);
        company.setSortNo(companyMapper.nextSortNo());
        companyMapper.insert(company);
        log.info("新建公司：id=" + company.getId() + "，code=" + company.getCompanyCode()
                + "，操作人=" + ThreadLocalUtil.getCurrentUserId());
        return company;
    }

    @Override
    @Transactional
    public void update(Integer id, CompanySaveRequest req) {
        Company existing = requireCompany(id);
        checkAccess(id);
        fill(existing, req, id);
        companyMapper.update(existing);
        log.info("修改公司：id=" + id + "，code=" + existing.getCompanyCode()
                + "，操作人=" + ThreadLocalUtil.getCurrentUserId());
    }

    @Override
    @Transactional
    public void delete(Integer id) {
        Company existing = requireCompany(id);
        checkAccess(id);
        long deptCount = departmentMapper.countByCompanyId(id);
        if (deptCount > 0) {
            throw new IllegalArgumentException("该公司下仍有 " + deptCount + " 个部门，请先移除部门后再删除");
        }
        long claimCount = companyMapper.countClaims(id);
        if (claimCount > 0) {
            throw new IllegalArgumentException("该公司已产生 " + claimCount + " 张报销单，不能删除");
        }
        companyMapper.logicalDelete(id);
        log.info("删除公司：id=" + id + "，code=" + existing.getCompanyCode()
                + "，操作人=" + ThreadLocalUtil.getCurrentUserId());
    }

    @Override
    public List<CompanyOption> listOptions() {
        List<Integer> visibleIds = resolveVisibleIds();
        List<CompanyOption> all = companyMapper.listOptions();
        if (visibleIds == null) {
            return all;
        }
        List<CompanyOption> result = new ArrayList<>();
        for (CompanyOption option : all) {
            if (visibleIds.contains(option.getId())) {
                result.add(option);
            }
        }
        return result;
    }

    /* ------------------------------ 内部工具 ------------------------------ */

    /** 可见公司ID：null 表示全部可见 */
    private List<Integer> resolveVisibleIds() {
        Set<Integer> ids = dataScopeService.visibleCompanyIds();
        return ids == null ? null : new ArrayList<>(ids);
    }

    private Company requireCompany(Integer id) {
        Company company = id == null ? null : companyMapper.findById(id);
        if (company == null) {
            throw new IllegalArgumentException("公司不存在");
        }
        return company;
    }

    private void checkAccess(Integer companyId) {
        List<Integer> visibleIds = resolveVisibleIds();
        if (visibleIds != null && !visibleIds.contains(companyId)) {
            throw new ForbiddenException("无权访问该公司数据（不在当前用户的数据权限范围内）");
        }
    }

    private void fill(Company company, CompanySaveRequest req, Integer excludeId) {
        if (req == null) {
            throw new IllegalArgumentException("请求内容不能为空");
        }
        String code = trim(req.getCompanyCode());
        if (!CODE_PATTERN.matcher(code).matches()) {
            throw new IllegalArgumentException("公司编码需为 2 ~ 32 位字母、数字、下划线或短横线");
        }
        Integer sameId = companyMapper.findIdByCode(code);
        if (sameId != null && !sameId.equals(excludeId)) {
            throw new IllegalArgumentException("公司编码已存在（含已删除公司）");
        }

        String name = trim(req.getCompanyName());
        if (name.isEmpty()) {
            throw new IllegalArgumentException("请填写公司名称");
        }
        if (name.length() > 128) {
            throw new IllegalArgumentException("公司名称不能超过 128 个字符");
        }
        String contact = trim(req.getContactPerson());
        if (contact.length() > 32) {
            throw new IllegalArgumentException("联系人不能超过 32 个字符");
        }
        String phone = trim(req.getPhone());
        if (phone.length() > 32) {
            throw new IllegalArgumentException("联系电话不能超过 32 个字符");
        }
        String address = trim(req.getAddress());
        if (address.length() > 255) {
            throw new IllegalArgumentException("公司地址不能超过 255 个字符");
        }
        int status = req.getStatus() == null ? 0 : req.getStatus();
        if (status != 0 && status != 1) {
            throw new IllegalArgumentException("状态值只能为 0（启用）或 1（停用）");
        }

        company.setCompanyCode(code);
        company.setCompanyName(name);
        company.setContactPerson(contact);
        company.setPhone(phone);
        company.setAddress(address);
        company.setStatus(status);
    }

    private String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
