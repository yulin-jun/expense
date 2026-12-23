package com.expense.dict.common;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 跨模块共用字典（多张表复用同一语义的字段，只定义一次）。
 * <p>这些字段若按模块各建一份枚举，会出现 7 份完全相同的"启用/停用"，属于冗余定义，
 * 因此统一收口到本类，各模块直接引用，如 {@code CommonDict.EnableStatus}。</p>
 */
public final class CommonDict {

    private CommonDict() {
    }

    /** 启用状态：department/user/role/permission/expense_standard/rule/flow_node 的 status */
    @Getter
    @AllArgsConstructor
    public enum EnableStatus implements CodeDict<Integer> {
        ENABLED(0, "启用"),
        DISABLED(1, "停用");

        private final Integer code;
        private final String label;

        public boolean isEnabled() {
            return this == ENABLED;
        }
    }

    /** 删除标记：所有表的 data_delete_flag，对应 BaseEntity.dataDeleteFlag */
    @Getter
    @AllArgsConstructor
    public enum DeleteFlag implements CodeDict<Integer> {
        NORMAL(0, "正常"),
        DELETED(1, "已删除");

        private final Integer code;
        private final String label;

        public boolean isDeleted() {
            return this == DELETED;
        }
    }

    /** 是/否开关：flow_node.allow_reject 等二值字段 */
    @Getter
    @AllArgsConstructor
    public enum YesNo implements CodeDict<Integer> {
        NO(0, "否"),
        YES(1, "是");

        private final Integer code;
        private final String label;
    }

    /** 执行结果：operation_log.result_code，与 Result 类的业务码约定一致（0成功 1失败） */
    @Getter
    @AllArgsConstructor
    public enum ExecuteResult implements CodeDict<Integer> {
        SUCCESS(0, "成功"),
        FAIL(1, "失败");

        private final Integer code;
        private final String label;

        public boolean isSuccess() {
            return this == SUCCESS;
        }
    }
}
