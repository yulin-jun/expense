package com.expense.dto.system;

import lombok.Data;

/** 人员分页查询参数 */
@Data
public class UserQuery {
    private Integer pageNum = 1;
    private Integer pageSize = 10;
    /** 账号 / 姓名 / 手机号 / 工号 关键字 */
    private String keyword;
    /** 0 正常 1 禁用 */
    private Integer status;
    /** 按角色筛选 */
    private Integer roleId;
    /** 按所属公司筛选 */
    private Integer companyId;
    /** 按所属部门筛选 */
    private Integer deptId;
}
