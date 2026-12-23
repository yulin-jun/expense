package com.expense.entity.system;

import com.expense.entity.common.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.time.LocalDateTime;

/**
 * 用户表 user
 * <p>登录账号 + 组织归属。密码为 MD5Util.getMD5String 生成的 32 位小写十六进制串。</p>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class User extends BaseEntity {

    /** 登录账号 */
    private String username;

    /** 密码（32位MD5密文）：只允许写入，永不随JSON响应返回 */
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String password;

    /** 真实姓名 */
    private String realName;

    /** 工号，可空 */
    private String employeeNo;

    /** 所属部门ID */
    private Integer deptId;

    /** 岗位/职务 */
    private String position;

    /** 职级（如 P5/M2），用于费用标准匹配 */
    private String jobLevel;

    /** 手机号 */
    private String phone;

    /** 邮箱 */
    private String email;

    /** 性别：0未知 1男 2女 */
    private Integer gender;

    /** 头像地址 */
    private String avatar;

    /** 状态：0正常 1禁用 */
    private Integer status;

    /** 最后登录时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime lastLoginTime;

    /** 备注 */
    private String remark;
}
