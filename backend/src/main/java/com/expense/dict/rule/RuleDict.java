package com.expense.dict.rule;

import com.expense.dict.common.CodeDict;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 规则引擎模块字典（对应 rule / rule_condition / rule_execute_log 表）。
 */
public final class RuleDict {

    private RuleDict() {
    }

    /** 规则分类：rule.rule_category */
    @Getter
    @AllArgsConstructor
    public enum RuleCategory implements CodeDict<Integer> {
        INVOICE_COMPLIANCE(1, "发票合规"),
        COST_STANDARD(2, "费用标准"),
        DUPLICATE_CLAIM(3, "重复报销"),
        BUDGET_CONTROL(4, "预算控制"),
        TIME_LIMIT(5, "时限合规"),
        OTHER(6, "其他");

        private final Integer code;
        private final String label;
    }

    /** 命中动作：rule.action、rule_execute_log.action */
    @Getter
    @AllArgsConstructor
    public enum RuleAction implements CodeDict<Integer> {
        PASS(1, "通过"),
        WARN(2, "警告"),
        BLOCK(3, "拦截");

        private final Integer code;
        private final String label;

        /** 是否直接阻断流程：拦截态单据不进入审批 */
        public boolean isBlocking() {
            return this == BLOCK;
        }
    }

    /** 条件值类型：rule_condition.value_type */
    @Getter
    @AllArgsConstructor
    public enum ValueType implements CodeDict<Integer> {
        NUMBER(1, "数字"),
        TEXT(2, "文本"),
        DATE(3, "日期"),
        ENUM(4, "枚举");

        private final Integer code;
        private final String label;
    }

    /** 条件运算符：rule_condition.operator（落库为字符串，故 code 为 String） */
    @Getter
    @AllArgsConstructor
    public enum RuleOperator implements CodeDict<String> {
        EQ("eq", "等于"),
        NE("ne", "不等于"),
        GT("gt", "大于"),
        GE("ge", "大于等于"),
        LT("lt", "小于"),
        LE("le", "小于等于"),
        BETWEEN("between", "介于"),
        IN("in", "包含于"),
        NOT_IN("not_in", "不包含于"),
        CONTAINS("contains", "包含"),
        NOT_NULL("not_null", "不为空");

        private final String code;
        private final String label;

        /** 是否需要填写比较值：not_null 为一元运算符 */
        public boolean needValue() {
            return this != NOT_NULL;
        }

        /** 是否为区间类运算符：需两个比较值，逗号分隔 */
        public boolean isRange() {
            return this == BETWEEN;
        }
    }

    /** 命中标记：rule_execute_log.hit_flag */
    @Getter
    @AllArgsConstructor
    public enum HitFlag implements CodeDict<Integer> {
        MISS(0, "未命中"),
        HIT(1, "命中");

        private final Integer code;
        private final String label;

        public boolean isHit() {
            return this == HIT;
        }
    }

    /** 校验对象类型：rule_execute_log.target_type */
    @Getter
    @AllArgsConstructor
    public enum TargetType implements CodeDict<Integer> {
        CLAIM(1, "报销单"),
        ITEM(2, "明细行"),
        INVOICE(3, "发票");

        private final Integer code;
        private final String label;
    }

    /** 条件组内逻辑：rule_condition.logic_type */
    @Getter
    @AllArgsConstructor
    public enum LogicType implements CodeDict<Integer> {
        AND(1, "且"),
        OR(2, "或");

        private final Integer code;
        private final String label;
    }
}
