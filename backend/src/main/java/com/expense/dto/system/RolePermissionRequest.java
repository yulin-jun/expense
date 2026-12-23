package com.expense.dto.system;

import lombok.Data;

import java.util.List;

/** 修改角色权限（全量覆盖） */
@Data
public class RolePermissionRequest {
    private List<Integer> permIds;
}
