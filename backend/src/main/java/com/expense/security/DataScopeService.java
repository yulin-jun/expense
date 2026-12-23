package com.expense.security;

import com.expense.dto.org.DeptOption;
import com.expense.entity.org.Department;
import com.expense.entity.system.Role;
import com.expense.entity.system.User;
import com.expense.mapper.org.CompanyMapper;
import com.expense.mapper.org.DepartmentMapper;
import com.expense.mapper.system.RoleMapper;
import com.expense.mapper.system.UserMapper;
import com.expense.utils.ThreadLocalUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 数据权限解析：
 * <ul>
 *   <li>数据范围定义在角色 role.data_scope（1全部 2本部门及以下 3仅本人 4本公司 5指定公司 6指定部门及以下），
 *       可在「权限管理 → 角色管理」中随时调整；</li>
 *   <li>一个用户拥有多个角色时取并集（任一角色覆盖到的数据均可见）；</li>
 *   <li>业务模块（机构部门、人员管理、组织树等）查询、详情、修改、删除统一走这里做范围校验。</li>
 * </ul>
 */
@Component
public class DataScopeService {

    /** 内置管理员角色编码：无论所属公司如何，始终可见全部数据 */
    private static final String ADMIN_ROLE_CODE = "ADMIN";

    @Autowired
    private UserMapper userMapper;
    @Autowired
    private RoleMapper roleMapper;
    @Autowired
    private DepartmentMapper departmentMapper;
    @Autowired
    private CompanyMapper companyMapper;

    /** 当前登录用户的数据权限过滤条件 */
    public DataScopeFilter currentFilter() {
        return buildFilter(ThreadLocalUtil.getCurrentUserId());
    }

    /** 指定用户的数据权限过滤条件 */
    public DataScopeFilter buildFilter(Integer userId) {
        DataScopeFilter filter = new DataScopeFilter();
        filter.setUserId(userId);
        if (userId == null) {
            return filter;
        }
        List<Role> roles = roleMapper.selectEnabledRolesByUserId(userId);
        if (roles == null || roles.isEmpty()) {
            return filter;
        }
        // 管理员不受所属公司/部门限制
        if (roles.stream().anyMatch(r -> ADMIN_ROLE_CODE.equalsIgnoreCase(r.getRoleCode()))) {
            filter.setAll(true);
            return filter;
        }
        User user = userMapper.findById(userId);
        Department ownDept = user == null || user.getDeptId() == null || user.getDeptId() <= 0
                ? null : departmentMapper.findById(user.getDeptId());

        for (Role role : roles) {
            Integer scope = role.getDataScope();
            if (scope == null) {
                continue;
            }
            switch (scope) {
                case 1 -> filter.setAll(true);
                case 2 -> {
                    if (ownDept != null) {
                        filter.getDeptIds().addAll(departmentMapper.listSubtreeIds(ownDept.getId()));
                    }
                }
                case 3 -> filter.setSelfOnly(true);
                case 4 -> {
                    if (ownDept != null && ownDept.getCompanyId() != null && ownDept.getCompanyId() > 0) {
                        filter.getCompanyIds().add(ownDept.getCompanyId());
                    }
                }
                case 5 -> {
                    if (role.getScopeCompanyId() != null && role.getScopeCompanyId() > 0) {
                        filter.getCompanyIds().add(role.getScopeCompanyId());
                    }
                }
                case 6 -> {
                    if (role.getScopeDeptId() != null && role.getScopeDeptId() > 0) {
                        filter.getDeptIds().addAll(departmentMapper.listSubtreeIds(role.getScopeDeptId()));
                    }
                }
                default -> {
                    // 未知范围不授予任何数据
                }
            }
        }
        if (filter.isAll()) {
            filter.getCompanyIds().clear();
            filter.getDeptIds().clear();
            filter.setSelfOnly(false);
        }
        return filter;
    }

    /**
     * 当前用户可见的公司ID；返回 null 表示全部公司可见（管理员 / 全部数据范围）。
     * 部门范围（本部门及以下、指定部门及以下）折算为其所属公司，仅本人生效时包含本人所属公司。
     */
    public Set<Integer> visibleCompanyIds() {
        DataScopeFilter filter = currentFilter();
        if (filter.isAll()) {
            return null;
        }
        Set<Integer> ids = new LinkedHashSet<>(filter.getCompanyIds());
        if (!filter.getDeptIds().isEmpty()) {
            for (DeptOption dept : departmentMapper.listOptionsAll(null)) {
                if (filter.getDeptIds().contains(dept.getId())) {
                    ids.add(dept.getCompanyId());
                }
            }
        }
        if (filter.isSelfOnly()) {
            Integer userId = ThreadLocalUtil.getCurrentUserId();
            User user = userId == null ? null : userMapper.findById(userId);
            if (user != null && user.getDeptId() != null && user.getDeptId() > 0) {
                Department dept = departmentMapper.findById(user.getDeptId());
                if (dept != null && dept.getCompanyId() != null && dept.getCompanyId() > 0) {
                    ids.add(dept.getCompanyId());
                }
            }
        }
        return ids;
    }

    /** 当前用户数据范围的中文说明（用于个人资料提示） */
    public String describeCurrent() {
        Integer userId = ThreadLocalUtil.getCurrentUserId();
        if (userId == null) {
            return "";
        }
        List<Role> roles = roleMapper.selectEnabledRolesByUserId(userId);
        if (roles == null || roles.isEmpty()) {
            return "无可用角色";
        }
        if (roles.stream().anyMatch(r -> ADMIN_ROLE_CODE.equalsIgnoreCase(r.getRoleCode()))) {
            return "全部数据（管理员）";
        }
        User user = userMapper.findById(userId);
        Department ownDept = user == null || user.getDeptId() == null || user.getDeptId() <= 0
                ? null : departmentMapper.findById(user.getDeptId());

        List<String> parts = new ArrayList<>();
        for (Role role : roles) {
            Integer scope = role.getDataScope();
            if (scope == null) {
                continue;
            }
            String part = switch (scope) {
                case 1 -> "全部数据";
                case 2 -> "本部门及以下" + deptSuffix(ownDept == null ? null : ownDept.getDeptName());
                case 3 -> "仅本人";
                case 4 -> "本公司" + companySuffix(ownDept == null ? null : companyMapper.findNameById(ownDept.getCompanyId()));
                case 5 -> "指定公司" + companySuffix(companyMapper.findNameById(role.getScopeCompanyId()));
                case 6 -> "指定部门及以下" + deptSuffix(departmentMapper.findNameById(role.getScopeDeptId()));
                default -> "";
            };
            if (!part.isEmpty() && !parts.contains(part)) {
                parts.add(part);
            }
        }
        return parts.isEmpty() ? "无可用数据范围" : String.join("、", parts);
    }

    private String deptSuffix(String name) {
        return name == null || name.isBlank() ? "" : "（" + name + "）";
    }

    private String companySuffix(String name) {
        return name == null || name.isBlank() ? "" : "（" + name + "）";
    }
}
