package com.expense.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/** 当前登录用户资料、角色与权限编码（前端据此控制菜单与按钮） */
@Data
public class MeVo {
    private Integer id;
    private String username;
    private String realName;
    private Integer deptId;
    private String deptName;
    private String position;
    private String jobLevel;
    private String phone;
    private String email;
    private List<RoleBrief> roles = new ArrayList<>();
    /** 合并全部启用角色后的权限标识，如 claim:list、user:edit */
    private List<String> permissions = new ArrayList<>();
    private Boolean isAdmin = false;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RoleBrief {
        private Integer id;
        private String roleCode;
        private String roleName;
    }
}
