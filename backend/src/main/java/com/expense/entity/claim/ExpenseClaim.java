package com.expense.entity.claim;

import com.expense.entity.common.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 报销单主表 expense_claim
 * <pre>
 * 流程状态机：
 *   0草稿 --提交--> 1待机审 --规则拦截--> 2机审拦截
 *                              |--通过/警告--> 3待审批 --> 4审批中 --> 5审批通过 --> 7已支付
 *                                                         |--驳回--> 6审批驳回
 *   任何非支付态 -> 8已作废
 * </pre>
 * <p>auditResult / riskLevel / hitRuleCount / auditSummary 为规则引擎结论的冗余落库，
 * 避免列表页每次回查 rule_execute_log。</p>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class ExpenseClaim extends BaseEntity {

    /** 报销单号，如 BX202612130001 */
    private String claimNo;

    /** 报销人用户ID */
    private Integer applicantId;

    /** 报销人姓名快照 */
    private String applicantName;

    /** 报销人部门ID快照 */
    private Integer deptId;

    /** 归属公司ID（报销按公司整体归集） */
    private Integer companyId;

    /** 报销类型：1差旅费 2办公费 3业务招待费 4交通费 5其他 */
    private Integer claimType;

    /** 报销事由标题 */
    private String title;

    /** 详细事由说明 */
    private String reason;

    /** 报销总金额（明细汇总） */
    private BigDecimal totalAmount;

    /** 发票合计金额（识别结果汇总） */
    private BigDecimal invoiceAmount;

    /** 发票张数 */
    private Integer invoiceCount;

    /** 状态：0草稿 1待机审 2机审拦截 3待审批 4审批中 5审批通过 6审批驳回 7已支付 8已作废 */
    private Integer status;

    /** 机审结论：0未执行 1通过 2通过但有警告 3拦截 */
    private Integer auditResult;

    /** 风险等级：1低 2中 3高 */
    private Integer riskLevel;

    /** 风险评分（命中规则分值累加） */
    private Integer riskScore;

    /** 命中规则条数 */
    private Integer hitRuleCount;

    /** 机审结论摘要 */
    private String auditSummary;

    /** 当前审批节点序号，0表示未进入审批 */
    private Integer currentNodeNo;

    /** 当前待审批人用户ID */
    private Integer currentApproverId;

    /** 提交时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime submitTime;

    /** 机审完成时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime auditTime;

    /** 审批结束时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime finishTime;

    /** 付款时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime payTime;

    /** 实际付款金额 */
    private BigDecimal payAmount;

    /** 备注 */
    private String remark;
}
