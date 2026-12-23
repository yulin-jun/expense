package com.expense.entity.system;

import com.expense.entity.common.BaseEntity;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

/**
 * 角色表 role
 * <p>data_scope 为数据权限范围，报销单列表查询时据此拼接 dept_id / user_id 条件。</p>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class Role extends BaseEntity {

    /** 角色编码：ADMIN/FINANCE/MANAGER/EMPLOYEE */
    private String roleCode;

    /** 角色名称 */
    private String roleName;

    /** 数据权限：1全部 2本部门及以下 3仅本人 4本公司 5指定公司 6指定部门及以下 */
    private Integer dataScope;

    /** 指定公司ID（data_scope=5 时生效） */
    private Integer scopeCompanyId;

    /** 指定部门ID（data_scope=6 时生效） */
    private Integer scopeDeptId;

    /** 角色说明 */
    private String description;

    /** 显示排序 */
    private Integer sortNo;

    /** 状态：0启用 1停用 */
    private Integer status;
}
