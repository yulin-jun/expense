package com.expense.service.org.impl;

import com.expense.dto.org.CompanyOption;
import com.expense.dto.org.DeptOption;
import com.expense.dto.org.OrgNode;
import com.expense.entity.system.User;
import com.expense.mapper.org.CompanyMapper;
import com.expense.mapper.org.DepartmentMapper;
import com.expense.mapper.system.UserMapper;
import com.expense.security.DataScopeFilter;
import com.expense.security.DataScopeService;
import com.expense.service.org.OrgService;
import com.expense.utils.ThreadLocalUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Service
public class OrgServiceImpl implements OrgService {

    @Autowired
    private DataScopeService dataScopeService;
    @Autowired
    private CompanyMapper companyMapper;
    @Autowired
    private DepartmentMapper departmentMapper;
    @Autowired
    private UserMapper userMapper;

    @Override
    public List<OrgNode> tree(boolean includeDisabled, boolean companyWide) {
        DataScopeFilter filter = dataScopeService.currentFilter();
        List<CompanyOption> companies = includeDisabled ? companyMapper.listOptionsAll() : companyMapper.listOptions();
        List<DeptOption> depts = includeDisabled ? departmentMapper.listOptionsAll(null) : departmentMapper.listOptions(null);

        Set<Integer> visibleCompanies = new HashSet<>();
        Set<Integer> visibleDepts = new HashSet<>();
        if (companyWide) {
            // 公司整体口径（机构部门页）：有权限的公司返回其完整部门层级（含停用部门，由 includeDisabled 控制）
            Set<Integer> allowed = dataScopeService.visibleCompanyIds();
            for (CompanyOption c : companies) {
                if (allowed == null || allowed.contains(c.getId())) {
                    visibleCompanies.add(c.getId());
                }
            }
            for (DeptOption d : depts) {
                if (visibleCompanies.contains(d.getCompanyId())) {
                    visibleDepts.add(d.getId());
                }
            }
        } else if (filter.isAll()) {
            // 管理员 / 全部数据：所有公司与部门
            companies.forEach(c -> visibleCompanies.add(c.getId()));
            depts.forEach(d -> visibleDepts.add(d.getId()));
        } else {
            // 公司范围（本公司 / 指定公司）：整家公司及其部门
            for (CompanyOption c : companies) {
                if (filter.getCompanyIds().contains(c.getId())) {
                    visibleCompanies.add(c.getId());
                }
            }
            for (DeptOption d : depts) {
                if (visibleCompanies.contains(d.getCompanyId())) {
                    visibleDepts.add(d.getId());
                }
            }
            // 部门范围（本部门及以下 / 指定部门及以下）：仅授权部门，父节点不展示时作为顶层
            for (DeptOption d : depts) {
                if (filter.getDeptIds().contains(d.getId())) {
                    visibleDepts.add(d.getId());
                    visibleCompanies.add(d.getCompanyId());
                }
            }
            // 仅本人：展示本人所在部门用于定位
            if (filter.isSelfOnly()) {
                Integer userId = ThreadLocalUtil.getCurrentUserId();
                User user = userId == null ? null : userMapper.findById(userId);
                if (user != null && user.getDeptId() != null) {
                    for (DeptOption d : depts) {
                        if (Objects.equals(d.getId(), user.getDeptId())) {
                            visibleDepts.add(d.getId());
                            visibleCompanies.add(d.getCompanyId());
                        }
                    }
                }
            }
        }

        List<OrgNode> result = new ArrayList<>();
        for (CompanyOption c : companies) {
            if (!visibleCompanies.contains(c.getId())) {
                continue;
            }
            OrgNode companyNode = newNode("company-" + c.getId(), c.getId(), "company", c.getCompanyName(),
                    c.getId(), c.getStatus());

            Map<Integer, OrgNode> deptNodes = new LinkedHashMap<>();
            for (DeptOption d : depts) {
                if (!visibleDepts.contains(d.getId()) || !Objects.equals(d.getCompanyId(), c.getId())) {
                    continue;
                }
                deptNodes.put(d.getId(), newNode("dept-" + d.getId(), d.getId(), "dept", d.getDeptName(),
                        d.getCompanyId(), d.getStatus()));
            }
            // 按 parent_id 挂接；父部门不可见时挂到公司下
            for (DeptOption d : depts) {
                OrgNode node = deptNodes.get(d.getId());
                if (node == null) {
                    continue;
                }
                OrgNode parent = d.getParentId() == null ? null : deptNodes.get(d.getParentId());
                if (parent != null) {
                    parent.getChildren().add(node);
                } else {
                    companyNode.getChildren().add(node);
                }
            }
            result.add(companyNode);
        }
        return result;
    }

    private OrgNode newNode(String key, Integer id, String type, String name, Integer companyId, Integer status) {
        OrgNode node = new OrgNode();
        node.setKey(key);
        node.setId(id);
        node.setType(type);
        node.setName(name);
        node.setCompanyId(companyId);
        node.setStatus(status);
        return node;
    }
}
