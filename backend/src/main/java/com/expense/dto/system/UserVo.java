package com.expense.dto.system;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** 人员管理列表行 */
@Data
public class UserVo {
    private Integer id;
    private String username;
    private String realName;
    private String employeeNo;
    private Integer deptId;
    private String deptName;
    private Integer companyId;
    private String companyName;
    private String position;
    private String jobLevel;
    private String phone;
    private String email;
    private Integer gender;
    /** 0 正常 1 禁用 */
    private Integer status;
    private String remark;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime lastLoginTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    private List<Integer> roleIds = new ArrayList<>();
    private List<String> roleNames = new ArrayList<>();
}
