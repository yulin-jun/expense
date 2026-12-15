package com.expense.dto;

import lombok.Data;

/** 新建 / 修改角色请求体 */
@Data
public class RoleSaveRequest {
    private String roleCode;
    private String roleName;
    /** 数据权限：1全部 2本部门及以下 3仅本人 */
    private Integer dataScope;
    private String description;
    private Integer sortNo;
    /** 状态：0启用 1停用 */
    private Integer status;
}
