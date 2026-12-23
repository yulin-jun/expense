package com.expense.entity.claim;

import com.expense.entity.common.BaseEntity;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

/**
 * 审批流程节点配置表 flow_node
 * <p>按 flowCode 定义审批链，conditionExpr 支持金额分级审批
 * （如 total_amount&gt;10000 才走总经理节点），approverType 决定审批人解析方式。</p>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class FlowNode extends BaseEntity {

    /** 流程编码，DEFAULT为默认流程 */
    private String flowCode;

    /** 流程名称 */
    private String flowName;

    /** 节点序号，从1开始 */
    private Integer nodeNo;

    /** 节点名称 */
    private String nodeName;

    /** 审批人类型：1指定用户 2指定角色 3部门负责人 4上级部门负责人 5财务负责人 */
    private Integer approverType;

    /** 审批人取值：用户ID或角色编码，按类型解释 */
    private String approverValue;

    /** 节点生效条件，空表示必走，如 total_amount>10000 */
    private String conditionExpr;

    /** 是否允许驳回：0否 1是 */
    private Integer allowReject;

    /** 超时提醒时长(小时) */
    private Integer timeoutHours;

    /** 状态：0启用 1停用 */
    private Integer status;
}
