package com.expense.entity.claim;

import com.expense.entity.common.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.time.LocalDateTime;

/**
 * 审批记录表 approval_record
 * <p>同时承担待办任务：action=0 表示该节点待处理；每次审批动作写一行，
 * 驳回后重新提交会新增 roundNo 自增的同序号记录，保留完整轨迹。</p>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class ApprovalRecord extends BaseEntity {

    /** 报销单ID */
    private Integer claimId;

    /** 流程编码快照 */
    private String flowCode;

    /** 节点序号 */
    private Integer nodeNo;

    /** 节点名称快照 */
    private String nodeName;

    /** 审批轮次，驳回重提后自增 */
    private Integer roundNo;

    /** 审批人用户ID */
    private Integer approverId;

    /** 审批人姓名快照 */
    private String approverName;

    /** 审批人角色编码快照 */
    private String approverRole;

    /** 处理结果：0待处理 1同意 2驳回 3转办 4加签 */
    private Integer action;

    /** 审批意见 */
    private String opinion;

    /** 任务到达时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime arriveTime;

    /** 处理时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime handleTime;
}
