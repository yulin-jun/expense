package com.expense.dto.org;

import lombok.Data;

/** 新建 / 修改部门请求 */
@Data
public class DeptSaveRequest {
    private String deptCode;
    private String deptName;
    private Integer companyId;
    /** 上级部门ID，0 表示公司下顶级部门 */
    private Integer parentId;
    /** 部门负责人用户ID，0 表示未指定 */
    private Integer leaderId;
    private String phone;
    private Integer status;
}
