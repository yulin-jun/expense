package com.expense.service.org.impl;

import com.expense.dto.org.DeptSaveRequest;
import com.expense.dto.org.DeptVo;
import com.expense.entity.org.Company;
import com.expense.entity.org.Department;
import com.expense.exception.ForbiddenException;
import com.expense.mapper.org.CompanyMapper;
import com.expense.mapper.org.DepartmentMapper;
import com.expense.mapper.system.UserMapper;
import com.expense.security.DataScopeService;
import com.expense.utils.ThreadLocalUtil;
import com.expense.service.org.DeptService;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

@Service
public class DeptServiceImpl implements DeptService {

    private static final Log log = LogFactory.getLog(DeptServiceImpl.class);
    private static final Pattern CODE_PATTERN = Pattern.compile("^[A-Za-z0-9_-]{2,32}$");

    @Autowired
    private DepartmentMapper departmentMapper;
    @Autowired
    private CompanyMapper companyMapper;
    @Autowired
    private UserMapper userMapper;
    @Autowired
    private DataScopeService dataScopeService;

    @Override
    public DeptVo detail(Integer id) {
        Department existing = requireDept(id);
        checkAccess(existing);
        return departmentMapper.findVoById(id);
    }

    @Override
    @Transactional
    public Department create(DeptSaveRequest req) {
        Department dept = new Department();
        fill(dept, req, null);
        checkTargetAccess(dept.getCompanyId(), dept.getParentId());
        dept.setSortNo(departmentMapper.nextSortNo(dept.getCompanyId(), dept.getParentId()));
        departmentMapper.insert(dept);
        log.info("新建部门：id=" + dept.getId() + "，code=" + dept.getDeptCode()
                + "，companyId=" + dept.getCompanyId() + "，操作人=" + ThreadLocalUtil.getCurrentUserId());
        return dept;
    }

    @Override
    @Transactional
    public void update(Integer id, DeptSaveRequest req) {
        Department existing = requireDept(id);
        checkAccess(existing);

        Department candidate = new Department();
        fill(candidate, req, id);
        boolean companyChanged = !Objects.equals(existing.getCompanyId(), candidate.getCompanyId());
        boolean parentChanged = !Objects.equals(existing.getParentId(), candidate.getParentId());
        if (companyChanged || parentChanged) {
            checkTargetAccess(candidate.getCompanyId(), candidate.getParentId());
            candidate.setSortNo(departmentMapper.nextSortNo(candidate.getCompanyId(), candidate.getParentId()));
        } else {
            candidate.setSortNo(existing.getSortNo() == null ? 0 : existing.getSortNo());
        }
        candidate.setId(id);

        String oldSelfPath = existing.getAncestors() + "," + existing.getId();
        String newSelfPath = candidate.getAncestors() + "," + candidate.getId();
        boolean pathChanged = !oldSelfPath.equals(newSelfPath);

        departmentMapper.update(candidate);
        if (pathChanged || companyChanged) {
            departmentMapper.updateSubtreePath(oldSelfPath, newSelfPath, candidate.getCompanyId());
        }
        log.info("修改部门：id=" + id + "，code=" + candidate.getDeptCode()
                + "，companyId=" + candidate.getCompanyId() + "，操作人=" + ThreadLocalUtil.getCurrentUserId());
    }

    @Override
    @Transactional
    public void delete(Integer id) {
        Department existing = requireDept(id);
        checkAccess(existing);
        long childCount = departmentMapper.countChildren(id);
        if (childCount > 0) {
            throw new IllegalArgumentException("该部门下仍有 " + childCount + " 个下级部门，请先移除下级部门后再删除");
        }
        long userCount = departmentMapper.countUsers(id);
        if (userCount > 0) {
            throw new IllegalArgumentException("该部门下仍有 " + userCount + " 名人员，请先调整人员所属部门后再删除");
        }
        departmentMapper.logicalDelete(id);
        log.info("删除部门：id=" + id + "，code=" + existing.getDeptCode()
                + "，操作人=" + ThreadLocalUtil.getCurrentUserId());
    }

    /* ------------------------------ 内部工具 ------------------------------ */

    private Department requireDept(Integer id) {
        Department dept = id == null ? null : departmentMapper.findById(id);
        if (dept == null) {
            throw new IllegalArgumentException("部门不存在");
        }
        return dept;
    }

    /** 单条部门是否在当前用户数据权限范围内：按公司整体口径，有权限公司的任意部门均可访问 */
    private void checkAccess(Department dept) {
        if (companyVisible(dept.getCompanyId())) {
            return;
        }
        throw new ForbiddenException("无权访问该部门数据（不在当前用户的数据权限范围内）");
    }

    /** 是否可在目标公司下新建或移动部门：按公司整体口径，有权限公司内可维护其完整机构层级 */
    private void checkTargetAccess(Integer companyId, Integer parentId) {
        if (companyVisible(companyId)) {
            return;
        }
        throw new ForbiddenException("无权在该机构下维护部门（不在当前用户的数据权限范围内）");
    }

    /** 当前用户是否对指定公司有数据权限（任意数据范围折算到该公司；管理员 / 全部数据恒为 true） */
    private boolean companyVisible(Integer companyId) {
        if (companyId == null) {
            return false;
        }
        Set<Integer> allowed = dataScopeService.visibleCompanyIds();
        return allowed == null || allowed.contains(companyId);
    }

    private void fill(Department dept, DeptSaveRequest req, Integer excludeId) {
        if (req == null) {
            throw new IllegalArgumentException("请求内容不能为空");
        }
        String code = trim(req.getDeptCode());
        if (!CODE_PATTERN.matcher(code).matches()) {
            throw new IllegalArgumentException("部门编码需为 2 ~ 32 位字母、数字、下划线或短横线");
        }
        Integer sameId = departmentMapper.findIdByCode(code);
        if (sameId != null && !sameId.equals(excludeId)) {
            throw new IllegalArgumentException("部门编码已存在（含已删除部门）");
        }

        String name = trim(req.getDeptName());
        if (name.isEmpty()) {
            throw new IllegalArgumentException("请填写部门名称");
        }
        if (name.length() > 64) {
            throw new IllegalArgumentException("部门名称不能超过 64 个字符");
        }

        Integer companyId = req.getCompanyId();
        if (companyId == null || companyId <= 0) {
            throw new IllegalArgumentException("请选择所属公司");
        }
        Company company = companyMapper.findById(companyId);
        if (company == null) {
            throw new IllegalArgumentException("所属公司不存在");
        }

        int parentId = req.getParentId() == null ? 0 : req.getParentId();
        if (parentId < 0) {
            throw new IllegalArgumentException("上级部门参数不正确");
        }
        String ancestors = "0";
        if (parentId > 0) {
            if (Objects.equals(parentId, excludeId)) {
                throw new IllegalArgumentException("上级部门不能选择自身");
            }
            Department parent = departmentMapper.findById(parentId);
            if (parent == null) {
                throw new IllegalArgumentException("上级部门不存在");
            }
            if (!Objects.equals(parent.getCompanyId(), companyId)) {
                throw new IllegalArgumentException("上级部门必须与所属公司一致");
            }
            if (excludeId != null) {
                List<Integer> subtreeIds = departmentMapper.listSubtreeIds(excludeId);
                if (subtreeIds != null && subtreeIds.contains(parentId)) {
                    throw new IllegalArgumentException("上级部门不能选择当前部门的下级部门");
                }
            }
            ancestors = parent.getAncestors() + "," + parent.getId();
        }

        int leaderId = req.getLeaderId() == null ? 0 : req.getLeaderId();
        if (leaderId < 0) {
            throw new IllegalArgumentException("部门负责人参数不正确");
        }
        if (leaderId > 0 && userMapper.findById(leaderId) == null) {
            throw new IllegalArgumentException("部门负责人不存在");
        }

        String phone = trim(req.getPhone());
        if (phone.length() > 32) {
            throw new IllegalArgumentException("联系电话不能超过 32 个字符");
        }
        int status = req.getStatus() == null ? 0 : req.getStatus();
        if (status != 0 && status != 1) {
            throw new IllegalArgumentException("状态值只能为 0（启用）或 1（停用）");
        }

        dept.setDeptCode(code);
        dept.setDeptName(name);
        dept.setCompanyId(companyId);
        dept.setParentId(parentId);
        dept.setAncestors(ancestors);
        dept.setLeaderId(leaderId);
        dept.setPhone(phone);
        dept.setStatus(status);
    }

    private String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
