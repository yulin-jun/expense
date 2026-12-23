package com.expense.dict.claim;

import com.expense.dict.common.CodeDict;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 报销模块字典（对应 expense_claim / expense_item / expense_standard 表）。
 */
public final class ClaimDict {

    private ClaimDict() {
    }

    /** 报销类型：expense_claim.claim_type */
    @Getter
    @AllArgsConstructor
    public enum ClaimType implements CodeDict<Integer> {
        TRAVEL(1, "差旅费"),
        OFFICE(2, "办公费"),
        HOSPITALITY(3, "业务招待费"),
        TRAFFIC(4, "交通费"),
        OTHER(5, "其他");

        private final Integer code;
        private final String label;
    }

    /** 费用类型：expense_item.expense_type */
    @Getter
    @AllArgsConstructor
    public enum ExpenseType implements CodeDict<Integer> {
        HOTEL(1, "住宿"),
        INTERCITY_TRAFFIC(2, "城市间交通"),
        LOCAL_TRAFFIC(3, "市内交通"),
        MEAL(4, "餐饮"),
        OFFICE_SUPPLY(5, "办公用品"),
        BUSINESS_ENTERTAIN(6, "业务招待"),
        COMMUNICATION(7, "通讯"),
        OTHER(8, "其他");

        private final Integer code;
        private final String label;

        /** 差旅类费用：需匹配城市级别标准 */
        public boolean isTravelExpense() {
            return this == HOTEL || this == INTERCITY_TRAFFIC || this == LOCAL_TRAFFIC || this == MEAL;
        }
    }

    /** 单据状态：expense_claim.status，状态机见 ExpenseClaim 类注释 */
    @Getter
    @AllArgsConstructor
    public enum ClaimStatus implements CodeDict<Integer> {
        DRAFT(0, "草稿"),
        PENDING_AUDIT(1, "待机审"),
        AUDIT_BLOCKED(2, "机审拦截"),
        PENDING_APPROVAL(3, "待审批"),
        APPROVING(4, "审批中"),
        APPROVED(5, "审批通过"),
        REJECTED(6, "审批驳回"),
        PAID(7, "已支付"),
        VOIDED(8, "已作废");

        private final Integer code;
        private final String label;

        /** 报销人是否可编辑/删除：草稿、机审拦截（修改后重提）与审批驳回 */
        public boolean isEditable() {
            return this == DRAFT || this == AUDIT_BLOCKED || this == REJECTED;
        }

        /** 流程是否已终结：已支付/已作废不可再流转 */
        public boolean isFinished() {
            return this == PAID || this == VOIDED;
        }

        /** 是否处于审批环节（对应待办任务的有效状态） */
        public boolean inApproval() {
            return this == PENDING_APPROVAL || this == APPROVING;
        }

        /** 审批开始前是否可撤回（待机审 / 待审批） */
        public boolean canWithdraw() {
            return this == PENDING_AUDIT || this == PENDING_APPROVAL;
        }

        /** 是否可执行规则引擎机审 */
        public boolean isAuditable() {
            return this == PENDING_AUDIT;
        }
    }

    /** 机审结论：expense_claim.audit_result */
    @Getter
    @AllArgsConstructor
    public enum AuditResult implements CodeDict<Integer> {
        NOT_EXECUTED(0, "未执行"),
        PASS(1, "通过"),
        WARN(2, "通过但有警告"),
        BLOCK(3, "拦截");

        private final Integer code;
        private final String label;
    }

    /** 风险等级：expense_claim.risk_level */
    @Getter
    @AllArgsConstructor
    public enum RiskLevel implements CodeDict<Integer> {
        LOW(1, "低"),
        MEDIUM(2, "中"),
        HIGH(3, "高");

        private final Integer code;
        private final String label;
    }

    /** 城市级别：expense_standard.city_level，用于匹配住宿/餐饮限额 */
    @Getter
    @AllArgsConstructor
    public enum CityLevel implements CodeDict<Integer> {
        UNLIMITED(0, "不限"),
        FIRST_TIER(1, "一线城市"),
        SECOND_TIER(2, "二线城市"),
        OTHER(3, "其他城市");

        private final Integer code;
        private final String label;
    }

    /** 限额单位：expense_standard.limit_unit */
    @Getter
    @AllArgsConstructor
    public enum LimitUnit implements CodeDict<Integer> {
        PER_DAY(1, "元/天"),
        PER_TIME(2, "元/次"),
        PER_PERSON_DAY(3, "元/人/天"),
        ACTUAL(4, "按实报销");

        private final Integer code;
        private final String label;

        /** 按实报销表示不设限额，规则 R005 应跳过 */
        public boolean isUnlimited() {
            return this == ACTUAL;
        }
    }
}
