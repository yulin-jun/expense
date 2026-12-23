package com.expense.dict.claim;

import com.expense.dict.common.CodeDict;
import com.expense.dict.common.CommonDict;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 审批流程模块字典（对应 flow_node / approval_record 表）。
 * <p>flow_node.allow_reject（是否允许驳回）为二值开关，引用 {@link CommonDict.YesNo}；
 * flow_node.status 引用 {@link CommonDict.EnableStatus}，本类不重复定义。</p>
 */
public final class FlowDict {

    private FlowDict() {
    }

    /** 审批人类型：flow_node.approver_type，决定 approver_value 的解释方式 */
    @Getter
    @AllArgsConstructor
    public enum ApproverType implements CodeDict<Integer> {
        USER(1, "指定用户"),
        ROLE(2, "指定角色"),
        DEPT_LEADER(3, "部门负责人"),
        PARENT_DEPT_LEADER(4, "上级部门负责人"),
        FINANCE_LEADER(5, "财务负责人");

        private final Integer code;
        private final String label;

        /** 审批人是否需在节点配置中显式指定取值 */
        public boolean needValue() {
            return this == USER || this == ROLE;
        }
    }

    /** 审批处理结果：approval_record.action */
    @Getter
    @AllArgsConstructor
    public enum ApprovalAction implements CodeDict<Integer> {
        PENDING(0, "待处理"),
        APPROVE(1, "同意"),
        REJECT(2, "驳回"),
        TRANSFER(3, "转办"),
        ADD_SIGN(4, "加签");

        private final Integer code;
        private final String label;

        /** 是否仍为待办任务 */
        public boolean isPending() {
            return this == PENDING;
        }
    }
}
