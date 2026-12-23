package com.expense.service.system;

import com.expense.dto.system.RoleSaveRequest;
import com.expense.entity.system.Role;

import java.util.List;

public interface RoleService {

    List<Role> listAll();

    /** 角色已勾选的权限 ID 列表 */
    List<Integer> permIds(Integer roleId);

    /** 全量覆盖角色权限 */
    void updatePermissions(Integer roleId, List<Integer> permIds);

    /** 新建角色 */
    Role create(RoleSaveRequest req);

    /** 修改角色基础信息 */
    void update(Integer roleId, RoleSaveRequest req);

    /** 逻辑删除角色（内置管理员角色、仍被人员使用的角色不可删除） */
    void delete(Integer roleId);
}
