package com.expense.entity.system;

import com.expense.entity.common.BaseEntity;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

/**
 * 角色权限关联表 role_permission
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class RolePermission extends BaseEntity {

    /** 角色ID */
    private Integer roleId;

    /** 权限ID */
    private Integer permId;
}
