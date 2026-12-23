package com.expense.controller.system;

import com.expense.dto.system.MeVo;
import com.expense.dto.common.PageResult;
import com.expense.dto.system.PasswordRequest;
import com.expense.dto.system.RoleAssignRequest;
import com.expense.dto.system.StatusRequest;
import com.expense.dto.system.UserOption;
import com.expense.dto.system.UserQuery;
import com.expense.dto.system.UserSaveRequest;
import com.expense.dto.system.UserVo;
import com.expense.entity.common.Result;
import com.expense.entity.system.User;
import com.expense.mapper.system.UserMapper;
import com.expense.security.PermissionChecker;
import com.expense.service.system.UserService;
import com.expense.utils.JwtUtil;
import com.expense.utils.MD5Util;
import com.expense.utils.ThreadLocalUtil;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 用户认证与人员管理。
 * <p>系统不开放自助注册：账号由「权限管理 → 人员管理」的管理员创建与调整。
 * 管理类接口按权限标识校验（user:view 查询 / user:edit 变更），无权限返回 HTTP 403。</p>
 */
@RestController
@RequestMapping("/api/user")
public class UserController {

    private static final Log log = LogFactory.getLog(UserController.class);

    @Autowired
    private UserService userService;
    @Autowired
    private UserMapper userMapper;
    @Autowired
    private PermissionChecker permissionChecker;

    /* ------------------------------ 认证 ------------------------------ */

    /** 用户登录（表单编码提交） */
    @PostMapping("/login")
    public Result<String> login(String username, String password) {
        if (username == null || password == null) {
            log.warn("登录失败：缺少账号或密码");
            return Result.error("请输入账号和密码");
        }
        String name = username.trim();
        User loginUser = userService.findByUserName(name);
        if (loginUser == null) {
            log.warn("登录失败：用户不存在，username=" + name);
            return Result.error("用户名错误");
        }
        if (!MD5Util.getMD5String(password).equals(loginUser.getPassword())) {
            log.warn("登录失败：密码错误，username=" + name);
            return Result.error("密码错误");
        }
        if (loginUser.getStatus() != null && loginUser.getStatus() == 1) {
            log.warn("登录失败：账号已禁用，username=" + name);
            return Result.error("账号已禁用，请联系管理员");
        }

        userMapper.updateLastLoginTime(loginUser.getId());

        Map<String, Object> claims = new HashMap<>();
        claims.put("id", loginUser.getId());
        claims.put("username", loginUser.getUsername());
        log.info("登录成功：username=" + name + "，userId=" + loginUser.getId());
        return Result.success(JwtUtil.genToken(claims));
    }

    /** 当前登录人资料、角色与权限集合（前端菜单与按钮权限依据） */
    @GetMapping("/me")
    public Result<MeVo> me() {
        MeVo me = userService.profile(ThreadLocalUtil.getCurrentUserId());
        log.info("查询当前登录人资料：userId=" + me.getId() + "，username=" + me.getUsername()
                + "，角色 " + (me.getRoles() == null ? 0 : me.getRoles().size())
                + " 个，权限 " + (me.getPermissions() == null ? 0 : me.getPermissions().size()) + " 项");
        return Result.success(me);
    }

    /** 人员下拉（部门负责人选择）：登录即可访问，按当前用户数据权限过滤 */
    @GetMapping("/options")
    public Result<List<UserOption>> options() {
        List<UserOption> list = userService.listOptions();
        log.info("查询人员下拉选项：返回 " + list.size() + " 人");
        return Result.success(list);
    }

    /* ---------------------------- 人员管理 ---------------------------- */

    /** 人员分页 */
    @GetMapping("/page")
    public Result<PageResult<UserVo>> page(UserQuery query) {
        permissionChecker.require("user:view");
        PageResult<UserVo> page = userService.page(query);
        log.info("查询人员分页：pageNum=" + query.getPageNum() + "，pageSize=" + query.getPageSize()
                + "，keyword=" + query.getKeyword() + "，status=" + query.getStatus()
                + "，返回 total=" + page.getTotal() + "，本页 " + listSize(page.getRecords()) + " 条");
        return Result.success(page);
    }

    /** 新建人员 */
    @PostMapping
    public Result<Map<String, Object>> create(@RequestBody UserSaveRequest req) {
        permissionChecker.require("user:edit");
        User user = userService.create(req);
        log.info("新建人员：id=" + user.getId() + "，username=" + user.getUsername());
        Map<String, Object> data = new HashMap<>();
        data.put("id", user.getId());
        return Result.success(data);
    }

    /** 修改基础资料（账号、密码、状态、角色不在此接口） */
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Integer id, @RequestBody UserSaveRequest req) {
        permissionChecker.require("user:edit");
        userService.update(id, req);
        log.info("修改人员资料：id=" + id + "，username=" + req.getUsername());
        return Result.success();
    }

    /** 启用 / 禁用 */
    @PutMapping("/{id}/status")
    public Result<Void> updateStatus(@PathVariable Integer id, @RequestBody StatusRequest req) {
        permissionChecker.require("user:edit");
        userService.updateStatus(id, req.getStatus());
        log.info("修改人员状态：id=" + id + "，status=" + req.getStatus());
        return Result.success();
    }

    /** 重置密码 */
    @PutMapping("/{id}/password")
    public Result<Void> resetPassword(@PathVariable Integer id, @RequestBody PasswordRequest req) {
        permissionChecker.require("user:edit");
        userService.resetPassword(id, req.getPassword());
        log.info("重置人员密码：id=" + id);
        return Result.success();
    }

    /** 逻辑删除人员 */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Integer id) {
        permissionChecker.require("user:edit");
        userService.delete(id);
        log.info("删除人员：id=" + id);
        return Result.success();
    }

    /** 分配角色（全量覆盖） */
    @PutMapping("/{id}/roles")
    public Result<Void> assignRoles(@PathVariable Integer id, @RequestBody RoleAssignRequest req) {
        permissionChecker.require("user:edit");
        userService.assignRoles(id, req.getRoleIds());
        log.info("分配人员角色：id=" + id + "，角色数=" + listSize(req.getRoleIds()));
        return Result.success();
    }

    private static int listSize(List<?> list) {
        return list == null ? 0 : list.size();
    }
}
