package com.expense.dict.org;

import com.expense.dict.common.CodeDict;
import com.expense.dict.common.CommonDict;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 组织与权限模块字典（对应 department / user / role / permission 表）。
 * <p>status（启用/停用）与 data_delete_flag 为跨模块共用字段，定义在
 * {@link CommonDict}，本类不重复定义。</p>
 */
public final class OrgDict {

    private OrgDict() {
    }

    /** 权限类型：permission.perm_type */
    @Getter
    @AllArgsConstructor
    public enum PermType implements CodeDict<Integer> {
        DIR(1, "目录"),
        MENU(2, "菜单"),
        BUTTON(3, "按钮"),
        API(4, "接口");

        private final Integer code;
        private final String label;
    }

    /** 角色数据权限：role.data_scope，决定业务数据的可见范围 */
    @Getter
    @AllArgsConstructor
    public enum DataScope implements CodeDict<Integer> {
        ALL(1, "全部数据"),
        DEPT_AND_CHILD(2, "本部门及以下"),
        SELF(3, "仅本人"),
        COMPANY(4, "本公司数据"),
        CUSTOM_COMPANY(5, "指定公司"),
        CUSTOM_DEPT(6, "指定部门及以下");

        private final Integer code;
        private final String label;

        /** 是否仅能查看本人数据 */
        public boolean isSelfOnly() {
            return this == SELF;
        }

        /** 是否需要额外指定公司（data_scope=5） */
        public boolean needCompany() {
            return this == CUSTOM_COMPANY;
        }

        /** 是否需要额外指定部门（data_scope=6） */
        public boolean needDept() {
            return this == CUSTOM_DEPT;
        }
    }

    /** 性别：user.gender */
    @Getter
    @AllArgsConstructor
    public enum Gender implements CodeDict<Integer> {
        UNKNOWN(0, "未知"),
        MALE(1, "男"),
        FEMALE(2, "女");

        private final Integer code;
        private final String label;
    }
}
