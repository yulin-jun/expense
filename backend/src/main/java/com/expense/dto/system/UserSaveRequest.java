package com.expense.dto.system;

import lombok.Data;

import java.util.List;

/** 新建 / 修改人员请求体 */
@Data
public class UserSaveRequest {
    private String username;
    /** 仅新建时使用 */
    private String password;
    private String realName;
    private String employeeNo;
    private Integer deptId;
    private String position;
    private String jobLevel;
    private String phone;
    private String email;
    private Integer gender;
    private String remark;
    /** 仅新建时使用，修改请走分配角色接口 */
    private List<Integer> roleIds;
}
