package com.expense.entity.system;

import com.expense.entity.common.BaseEntity;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

/**
 * 权限表 permission
 * <p>目录/菜单/按钮/接口四级，用 parent_id 组织为树。</p>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class Permission extends BaseEntity {

    /** 权限标识，如 claim:audit */
    private String permCode;

    /** 权限名称 */
    private String permName;

    /** 类型：1目录 2菜单 3按钮 4接口 */
    private Integer permType;

    /** 上级权限ID，0表示顶级 */
    private Integer parentId;

    /** 前端路由地址 */
    private String path;

    /** 前端组件路径 */
    private String component;

    /** 菜单图标 */
    private String icon;

    /** 显示排序 */
    private Integer sortNo;

    /** 状态：0启用 1停用 */
    private Integer status;
}
