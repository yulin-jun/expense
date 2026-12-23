package com.expense.entity.system;

import com.expense.entity.common.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.time.LocalDateTime;

/**
 * 操作日志表 operation_log
 * <p>记录规则维护、单据审批、权限变更等敏感操作，满足合规审计。</p>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class OperationLog extends BaseEntity {

    /** 操作人用户ID */
    private Integer userId;

    /** 操作人账号快照 */
    private String username;

    /** 业务模块，如 报销单/规则引擎 */
    private String module;

    /** 操作描述 */
    private String operation;

    /** 请求方法签名 */
    private String method;

    /** 请求地址 */
    private String requestUri;

    /** 请求参数（敏感字段脱敏） */
    private String params;

    /** 返回业务码：0成功 1失败 */
    private Integer resultCode;

    /** 异常信息 */
    private String errorMsg;

    /** 来源IP */
    private String ip;

    /** 耗时(毫秒) */
    private Integer costMs;

    /** 操作时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime operateTime;
}
