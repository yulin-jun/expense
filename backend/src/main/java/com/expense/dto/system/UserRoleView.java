package com.expense.dto.system;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 用户-角色关联行（用于列表批量回填角色） */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserRoleView {
    private Integer userId;
    private Integer roleId;
    private String roleName;
}
