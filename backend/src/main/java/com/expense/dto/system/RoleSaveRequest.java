package com.expense.dto.system;

import lombok.Data;

/** 新建 / 修改角色请求体 */
@Data
public class RoleSaveRequest {
    private String roleCode;
    private String roleName;
    /** 数据权限：1全部 2本部门及以下 3仅本人 4本公司 5指定公司 6指定部门及以下 */
    private Integer dataScope;
    /** 指定公司ID（dataScope=5 时必填） */
    private Integer scopeCompanyId;
    /** 指定部门ID（dataScope=6 时必填） */
    private Integer scopeDeptId;
    private String description;
    private Integer sortNo;
    /** 状态：0启用 1停用 */
    private Integer status;
}
