package com.expense.entity.system;

import com.expense.entity.common.BaseEntity;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

/**
 * 用户角色关联表 user_role
 * <p>多对多：一人可兼任多角色，如部门经理同时具备审批与报销权限。</p>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class UserRole extends BaseEntity {

    /** 用户ID */
    private Integer userId;

    /** 角色ID */
    private Integer roleId;
}
