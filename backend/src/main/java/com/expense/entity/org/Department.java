package com.expense.entity.org;

import com.expense.entity.common.BaseEntity;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

/**
 * 部门表 department
 * <p>支撑"部门负责人审批"与"部门数据权限"两级流转。</p>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class Department extends BaseEntity {

    /** 部门编码 */
    private String deptCode;

    /** 部门名称 */
    private String deptName;

    /** 所属公司ID */
    private Integer companyId;

    /** 上级部门ID，0表示顶级 */
    private Integer parentId;

    /** 祖级路径，如 0,1,3，用于子树查询 */
    private String ancestors;

    /** 部门负责人用户ID */
    private Integer leaderId;

    /** 联系电话 */
    private String phone;

    /** 显示排序 */
    private Integer sortNo;

    /** 状态：0启用 1停用 */
    private Integer status;
}
