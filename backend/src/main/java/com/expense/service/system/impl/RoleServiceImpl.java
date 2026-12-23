package com.expense.service.system.impl;

import com.expense.dto.system.RoleSaveRequest;
import com.expense.entity.system.Role;
import com.expense.mapper.org.CompanyMapper;
import com.expense.mapper.org.DepartmentMapper;
import com.expense.mapper.system.PermissionMapper;
import com.expense.mapper.system.RoleMapper;
import com.expense.service.system.RoleService;
import com.expense.utils.ThreadLocalUtil;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

@Service
public class RoleServiceImpl implements RoleService {

    private static final Log log = LogFactory.getLog(RoleServiceImpl.class);
    private static final Pattern CODE_PATTERN = Pattern.compile("^[A-Za-z][A-Za-z0-9_]{1,31}$");
    private static final String ADMIN_CODE = "ADMIN";

    @Autowired
    private RoleMapper roleMapper;
    @Autowired
    private PermissionMapper permissionMapper;
    @Autowired
    private CompanyMapper companyMapper;
    @Autowired
    private DepartmentMapper departmentMapper;

    @Override
    public List<Role> listAll() {
        return roleMapper.listAll();
    }

    @Override
    public List<Integer> permIds(Integer roleId) {
        requireRole(roleId);
        return roleMapper.selectPermIdsByRoleId(roleId);
    }

    @Override
    @Transactional
    public void updatePermissions(Integer roleId, List<Integer> permIds) {
        requireRole(roleId);
        List<Integer> ids = permIds == null ? List.of()
                : permIds.stream().filter(Objects::nonNull).distinct().toList();
        if (!ids.isEmpty() && permissionMapper.countByIds(ids) != ids.size()) {
            throw new IllegalArgumentException("存在无效的权限项");
        }
        roleMapper.deleteRolePerms(roleId);
        if (!ids.isEmpty()) {
            roleMapper.insertRolePerms(roleId, ids);
        }
        log.info("修改角色权限：roleId=" + roleId + "，权限数=" + ids.size()
                + "，操作人=" + ThreadLocalUtil.getCurrentUserId());
    }

    @Override
    @Transactional
    public Role create(RoleSaveRequest req) {
        if (req == null) {
            throw new IllegalArgumentException("请求内容不能为空");
        }
        String roleCode = requireCode(req.getRoleCode());
        if (roleMapper.findIdByCode(roleCode) != null) {
            throw new IllegalArgumentException("角色编码已存在（含已删除角色）");
        }

        Role role = new Role();
        role.setRoleCode(roleCode);
        role.setRoleName(requireName(req.getRoleName()));
        applyScope(role, req);
        role.setDescription(normalizeDescription(req.getDescription()));
        role.setSortNo(req.getSortNo() == null ? 0 : req.getSortNo());
        role.setStatus(normalizeStatus(req.getStatus(), 0));
        roleMapper.insert(role);

        log.info("新建角色：id=" + role.getId() + "，roleCode=" + roleCode + "，roleName=" + role.getRoleName()
                + "，操作人=" + ThreadLocalUtil.getCurrentUserId());
        return role;
    }

    @Override
    @Transactional
    public void update(Integer roleId, RoleSaveRequest req) {
        Role existing = requireRole(roleId);
        if (req == null) {
            throw new IllegalArgumentException("请求内容不能为空");
        }
        String roleCode = requireCode(req.getRoleCode());
        boolean builtinAdmin = ADMIN_CODE.equalsIgnoreCase(existing.getRoleCode());

        if (builtinAdmin) {
            // 内置管理员角色：编码、数据范围、状态不可改，避免系统失去管理入口
            if (!ADMIN_CODE.equalsIgnoreCase(roleCode)) {
                throw new IllegalArgumentException("内置管理员角色的编码不可修改");
            }
            if (req.getDataScope() != null && req.getDataScope() != 1) {
                throw new IllegalArgumentException("内置管理员角色的数据范围不可修改");
            }
            if (req.getStatus() != null && req.getStatus() != 0) {
                throw new IllegalArgumentException("内置管理员角色不可停用");
            }
        }

        Integer sameCodeId = roleMapper.findIdByCode(roleCode);
        if (sameCodeId != null && !sameCodeId.equals(roleId)) {
            throw new IllegalArgumentException("角色编码已存在（含已删除角色）");
        }

        existing.setRoleCode(builtinAdmin ? existing.getRoleCode() : roleCode);
        existing.setRoleName(requireName(req.getRoleName()));
        if (builtinAdmin) {
            existing.setDataScope(1);
            existing.setScopeCompanyId(0);
            existing.setScopeDeptId(0);
        } else {
            applyScope(existing, req);
        }
        existing.setDescription(normalizeDescription(req.getDescription()));
        existing.setSortNo(req.getSortNo() == null ? existing.getSortNo() : req.getSortNo());
        existing.setStatus(builtinAdmin ? 0 : normalizeStatus(req.getStatus(), existing.getStatus()));
        roleMapper.update(existing);

        log.info("修改角色：id=" + roleId + "，roleCode=" + existing.getRoleCode()
                + "，roleName=" + existing.getRoleName() + "，操作人=" + ThreadLocalUtil.getCurrentUserId());
    }

    @Override
    @Transactional
    public void delete(Integer roleId) {
        Role existing = requireRole(roleId);
        if (ADMIN_CODE.equalsIgnoreCase(existing.getRoleCode())) {
            throw new IllegalArgumentException("内置管理员角色不可删除");
        }
        int userCount = roleMapper.countUsersByRoleId(roleId);
        if (userCount > 0) {
            throw new IllegalArgumentException("该角色已分配给 " + userCount + " 名人员，请先在人员管理中调整角色后再删除");
        }
        roleMapper.deleteRolePerms(roleId);
        roleMapper.deleteUserRolesByRoleId(roleId);
        roleMapper.logicalDelete(roleId);

        log.info("删除角色：id=" + roleId + "，roleCode=" + existing.getRoleCode()
                + "，roleName=" + existing.getRoleName() + "，操作人=" + ThreadLocalUtil.getCurrentUserId());
    }

    private Role requireRole(Integer roleId) {
        Role role = roleMapper.findById(roleId);
        if (role == null) {
            throw new IllegalArgumentException("角色不存在");
        }
        return role;
    }

    private String requireCode(String roleCode) {
        String value = roleCode == null ? "" : roleCode.trim();
        if (!CODE_PATTERN.matcher(value).matches()) {
            throw new IllegalArgumentException("角色编码需为 2 ~ 32 位字母、数字或下划线，且以字母开头");
        }
        return value;
    }

    private String requireName(String roleName) {
        String value = roleName == null ? "" : roleName.trim();
        if (value.isEmpty()) {
            throw new IllegalArgumentException("请填写角色名称");
        }
        if (value.length() > 32) {
            throw new IllegalArgumentException("角色名称不能超过 32 个字符");
        }
        return value;
    }

    /** 校验并写入数据范围；指定公司/部门仅在对应范围生效，其余情况清零 */
    private void applyScope(Role role, RoleSaveRequest req) {
        int scope = normalizeDataScope(req.getDataScope(), 3);
        int companyId = 0;
        int deptId = 0;
        if (scope == 5) {
            companyId = requireCompany(req.getScopeCompanyId());
        } else if (scope == 6) {
            deptId = requireDept(req.getScopeDeptId());
        }
        role.setDataScope(scope);
        role.setScopeCompanyId(companyId);
        role.setScopeDeptId(deptId);
    }

    private int requireCompany(Integer companyId) {
        if (companyId == null || companyId <= 0) {
            throw new IllegalArgumentException("请选择指定公司");
        }
        if (companyMapper.findById(companyId) == null) {
            throw new IllegalArgumentException("指定的公司不存在");
        }
        return companyId;
    }

    private int requireDept(Integer deptId) {
        if (deptId == null || deptId <= 0) {
            throw new IllegalArgumentException("请选择指定部门");
        }
        if (departmentMapper.findById(deptId) == null) {
            throw new IllegalArgumentException("指定的部门不存在");
        }
        return deptId;
    }

    private Integer normalizeDataScope(Integer dataScope, Integer defaultValue) {
        if (dataScope == null) {
            return defaultValue;
        }
        if (dataScope < 1 || dataScope > 6) {
            throw new IllegalArgumentException("数据权限只能为 1（全部）、2（本部门及以下）、3（仅本人）、4（本公司）、5（指定公司）或 6（指定部门及以下）");
        }
        return dataScope;
    }

    private Integer normalizeStatus(Integer status, Integer defaultValue) {
        if (status == null) {
            return defaultValue;
        }
        if (status != 0 && status != 1) {
            throw new IllegalArgumentException("状态值只能为 0（启用）或 1（停用）");
        }
        return status;
    }

    private String normalizeDescription(String description) {
        String value = description == null ? "" : description.trim();
        if (value.length() > 255) {
            throw new IllegalArgumentException("角色说明不能超过 255 个字符");
        }
        return value;
    }
}
