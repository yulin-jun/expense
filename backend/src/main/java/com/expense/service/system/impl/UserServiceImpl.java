package com.expense.service.system.impl;

import com.expense.dto.system.MeVo;
import com.expense.dto.common.PageResult;
import com.expense.dto.system.UserOption;
import com.expense.dto.system.UserQuery;
import com.expense.dto.system.UserRoleView;
import com.expense.dto.system.UserSaveRequest;
import com.expense.dto.system.UserVo;
import com.expense.entity.org.Department;
import com.expense.entity.system.User;
import com.expense.mapper.org.CompanyMapper;
import com.expense.mapper.org.DepartmentMapper;
import com.expense.mapper.system.PermissionMapper;
import com.expense.mapper.system.RoleMapper;
import com.expense.mapper.system.UserMapper;
import com.expense.security.DataScopeFilter;
import com.expense.security.DataScopeService;
import com.expense.service.system.UserService;
import com.expense.utils.MD5Util;
import com.expense.utils.ThreadLocalUtil;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class UserServiceImpl implements UserService {

    private static final Log log = LogFactory.getLog(UserServiceImpl.class);
    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[A-Za-z0-9_]{3,32}$");

    @Autowired
    private UserMapper userMapper;
    @Autowired
    private RoleMapper roleMapper;
    @Autowired
    private PermissionMapper permissionMapper;
    @Autowired
    private DepartmentMapper departmentMapper;
    @Autowired
    private CompanyMapper companyMapper;
    @Autowired
    private DataScopeService dataScopeService;

    @Override
    public User findByUserName(String username) {
        return userMapper.findByUserName(username);
    }

    @Override
    public MeVo profile(Integer userId) {
        User user = userMapper.findById(userId);
        if (user == null) {
            throw new IllegalArgumentException("当前账号不存在或已被删除");
        }

        MeVo vo = new MeVo();
        vo.setId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setRealName(user.getRealName());
        vo.setDeptId(user.getDeptId());
        if (user.getDeptId() != null && user.getDeptId() > 0) {
            Department dept = departmentMapper.findById(user.getDeptId());
            if (dept != null) {
                vo.setDeptName(dept.getDeptName());
                vo.setCompanyId(dept.getCompanyId());
                vo.setCompanyName(companyMapper.findNameById(dept.getCompanyId()));
            }
        }
        vo.setPosition(user.getPosition());
        vo.setJobLevel(user.getJobLevel());
        vo.setPhone(user.getPhone());
        vo.setEmail(user.getEmail());

        List<MeVo.RoleBrief> roles = userMapper.selectRolesByUserId(userId);
        vo.setRoles(roles == null ? new ArrayList<>() : roles);
        vo.setPermissions(permissionMapper.selectCodesByUserId(userId));
        vo.setIsAdmin(vo.getRoles().stream().anyMatch(r -> "ADMIN".equalsIgnoreCase(r.getRoleCode())));
        vo.setDataScopeDesc(dataScopeService.describeCurrent());
        return vo;
    }

    @Override
    public PageResult<UserVo> page(UserQuery query) {
        UserQuery q = query == null ? new UserQuery() : query;
        int pageNum = q.getPageNum() == null || q.getPageNum() < 1 ? 1 : q.getPageNum();
        int pageSize = q.getPageSize() == null ? 10 : Math.min(Math.max(q.getPageSize(), 1), 100);
        if (q.getKeyword() != null) {
            String keyword = q.getKeyword().trim();
            q.setKeyword(keyword.isEmpty() ? null : keyword);
        }

        DataScopeFilter filter = dataScopeService.currentFilter();
        long total = userMapper.count(q, filter);
        List<UserVo> records = new ArrayList<>();
        if (total > 0) {
            records = userMapper.page(q, filter, (pageNum - 1) * pageSize, pageSize);
            fillRoles(records);
        }
        return new PageResult<>(total, records);
    }

    @Override
    public List<UserOption> listOptions() {
        List<UserOption> all = userMapper.listOptions();
        Set<Integer> allowedCompanies = dataScopeService.visibleCompanyIds();
        if (allowedCompanies == null) {
            return all;
        }
        List<UserOption> result = new ArrayList<>();
        for (UserOption option : all) {
            if (option.getCompanyId() != null && allowedCompanies.contains(option.getCompanyId())) {
                result.add(option);
            }
        }
        return result;
    }

    @Override
    @Transactional
    public User create(UserSaveRequest req) {
        if (req == null) {
            throw new IllegalArgumentException("请求内容不能为空");
        }
        String username = req.getUsername() == null ? "" : req.getUsername().trim();
        if (!USERNAME_PATTERN.matcher(username).matches()) {
            throw new IllegalArgumentException("账号需为 3 ~ 32 位字母、数字或下划线");
        }
        if (userMapper.findIdByUserName(username) != null) {
            throw new IllegalArgumentException("用户名已被占用");
        }
        String password = req.getPassword();
        if (password == null || password.length() < 6 || password.length() > 32) {
            throw new IllegalArgumentException("密码长度需为 6 ~ 32 位");
        }
        List<Integer> roleIds = normalizeRoleIds(req.getRoleIds());

        User user = new User();
        user.setUsername(username);
        user.setPassword(MD5Util.getMD5String(password));
        user.setRealName(requireRealName(req.getRealName()));
        user.setEmployeeNo(blankToNull(req.getEmployeeNo()));
        user.setDeptId(normalizeDeptId(req.getDeptId()));
        user.setPosition(nullToEmpty(req.getPosition()));
        user.setJobLevel(nullToEmpty(req.getJobLevel()));
        user.setPhone(nullToEmpty(req.getPhone()));
        user.setEmail(nullToEmpty(req.getEmail()));
        user.setGender(req.getGender() == null ? 0 : req.getGender());
        user.setStatus(0);
        user.setRemark(nullToEmpty(req.getRemark()));

        userMapper.insert(user);
        userMapper.insertUserRoles(user.getId(), roleIds);
        log.info("新建人员：id=" + user.getId() + "，username=" + username
                + "，roleIds=" + roleIds + "，操作人=" + ThreadLocalUtil.getCurrentUserId());
        return user;
    }

    @Override
    public void update(Integer id, UserSaveRequest req) {
        User existing = userMapper.findById(id);
        if (existing == null) {
            throw new IllegalArgumentException("用户不存在");
        }
        if (req == null) {
            throw new IllegalArgumentException("请求内容不能为空");
        }

        existing.setRealName(requireRealName(req.getRealName()));
        existing.setEmployeeNo(blankToNull(req.getEmployeeNo()));
        existing.setDeptId(normalizeDeptId(req.getDeptId()));
        existing.setPosition(nullToEmpty(req.getPosition()));
        existing.setJobLevel(nullToEmpty(req.getJobLevel()));
        existing.setPhone(nullToEmpty(req.getPhone()));
        existing.setEmail(nullToEmpty(req.getEmail()));
        existing.setGender(req.getGender() == null ? existing.getGender() : req.getGender());
        existing.setRemark(nullToEmpty(req.getRemark()));
        userMapper.updateBasic(existing);
        log.info("修改人员资料：id=" + id + "，操作人=" + ThreadLocalUtil.getCurrentUserId());
    }

    @Override
    public void updateStatus(Integer id, Integer status) {
        if (status == null || (status != 0 && status != 1)) {
            throw new IllegalArgumentException("状态值只能为 0（正常）或 1（禁用）");
        }
        User existing = userMapper.findById(id);
        if (existing == null) {
            throw new IllegalArgumentException("用户不存在");
        }
        if (Objects.equals(id, ThreadLocalUtil.getCurrentUserId())) {
            throw new IllegalArgumentException("不能修改当前登录账号的状态");
        }
        userMapper.updateStatus(id, status);
        log.info((status == 0 ? "启用" : "禁用") + "人员：id=" + id + "，操作人=" + ThreadLocalUtil.getCurrentUserId());
    }

    @Override
    public void resetPassword(Integer id, String password) {
        User existing = userMapper.findById(id);
        if (existing == null) {
            throw new IllegalArgumentException("用户不存在");
        }
        if (password == null || password.length() < 6 || password.length() > 32) {
            throw new IllegalArgumentException("密码长度需为 6 ~ 32 位");
        }
        userMapper.updatePassword(id, MD5Util.getMD5String(password));
        log.info("重置人员密码：id=" + id + "，操作人=" + ThreadLocalUtil.getCurrentUserId());
    }

    @Override
    @Transactional
    public void delete(Integer id) {
        User existing = userMapper.findById(id);
        if (existing == null) {
            throw new IllegalArgumentException("用户不存在");
        }
        if (Objects.equals(id, ThreadLocalUtil.getCurrentUserId())) {
            throw new IllegalArgumentException("不能删除当前登录账号");
        }
        userMapper.logicalDelete(id);
        userMapper.deleteUserRoles(id);
        log.info("删除人员：id=" + id + "，username=" + existing.getUsername()
                + "，操作人=" + ThreadLocalUtil.getCurrentUserId());
    }

    @Override
    @Transactional
    public void assignRoles(Integer id, List<Integer> roleIds) {
        User existing = userMapper.findById(id);
        if (existing == null) {
            throw new IllegalArgumentException("用户不存在");
        }
        List<Integer> validIds = normalizeRoleIds(roleIds);
        userMapper.deleteUserRoles(id);
        userMapper.insertUserRoles(id, validIds);
        log.info("调整人员角色：id=" + id + "，roleIds=" + validIds
                + "，操作人=" + ThreadLocalUtil.getCurrentUserId());
    }

    /* ------------------------------ 内部工具 ------------------------------ */

    private void fillRoles(List<UserVo> records) {
        if (records.isEmpty()) {
            return;
        }
        List<Integer> userIds = records.stream().map(UserVo::getId).toList();
        Map<Integer, List<UserRoleView>> grouped = userMapper.selectRoleLinks(userIds).stream()
                .collect(Collectors.groupingBy(UserRoleView::getUserId));
        for (UserVo vo : records) {
            List<UserRoleView> links = grouped.getOrDefault(vo.getId(), List.of());
            vo.setRoleIds(links.stream().map(UserRoleView::getRoleId).toList());
            vo.setRoleNames(links.stream().map(UserRoleView::getRoleName).toList());
        }
    }

    private List<Integer> normalizeRoleIds(List<Integer> roleIds) {
        if (roleIds == null || roleIds.isEmpty()) {
            throw new IllegalArgumentException("请至少分配一个角色");
        }
        List<Integer> ids = roleIds.stream().filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) {
            throw new IllegalArgumentException("请至少分配一个角色");
        }
        if (roleMapper.countByIds(ids) != ids.size()) {
            throw new IllegalArgumentException("存在无效的角色");
        }
        return ids;
    }

    /** 部门归属校验：0 表示未分配，其余须为存在的部门 */
    private Integer normalizeDeptId(Integer deptId) {
        if (deptId == null || deptId <= 0) {
            return 0;
        }
        if (departmentMapper.findById(deptId) == null) {
            throw new IllegalArgumentException("所属部门不存在");
        }
        return deptId;
    }

    private String requireRealName(String realName) {
        String value = realName == null ? "" : realName.trim();
        if (value.isEmpty()) {
            throw new IllegalArgumentException("请填写姓名");
        }
        return value;
    }

    private String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value.trim();
    }
}
