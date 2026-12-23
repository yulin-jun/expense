package com.expense.service.system;

import com.expense.dto.system.MeVo;
import com.expense.dto.common.PageResult;
import com.expense.dto.system.UserOption;
import com.expense.dto.system.UserQuery;
import com.expense.dto.system.UserSaveRequest;
import com.expense.dto.system.UserVo;
import com.expense.entity.system.User;

import java.util.List;

public interface UserService {

    User findByUserName(String username);

    /** 当前登录人资料 + 角色 + 权限标识 */
    MeVo profile(Integer userId);

    /** 人员分页（带角色回填） */
    PageResult<UserVo> page(UserQuery query);

    /** 人员下拉（按当前用户数据权限过滤，供部门负责人选择） */
    List<UserOption> listOptions();

    /** 管理员新建人员 */
    User create(UserSaveRequest req);

    /** 修改基础资料 */
    void update(Integer id, UserSaveRequest req);

    /** 启用 / 禁用 */
    void updateStatus(Integer id, Integer status);

    /** 重置密码 */
    void resetPassword(Integer id, String password);

    /** 逻辑删除 */
    void delete(Integer id);

    /** 全量覆盖人员角色 */
    void assignRoles(Integer id, List<Integer> roleIds);
}
