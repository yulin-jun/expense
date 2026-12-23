package com.expense.mapper.rule;

import com.expense.entity.rule.RuleExecuteLog;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 规则执行日志 Mapper。
 */
@Mapper
public interface RuleExecuteLogMapper {

    @Insert("""
            insert into rule_execute_log(
                batch_no, claim_id, rule_id, rule_code, rule_name, rule_version,
                hit_flag, action, risk_score, target_type, target_id, actual_value, expect_value, message,
                cost_ms, execute_time, create_time, update_time
            ) values(
                #{batchNo}, #{claimId}, #{ruleId}, #{ruleCode}, #{ruleName}, #{ruleVersion},
                #{hitFlag}, #{action}, #{riskScore}, #{targetType}, #{targetId}, #{actualValue},
                #{expectValue}, #{message}, #{costMs}, now(), now(), now()
            )
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(RuleExecuteLog log);

    @Delete("delete from rule_execute_log where claim_id = #{claimId}")
    int deleteByClaimId(Integer claimId);

    @Select("select * from rule_execute_log where claim_id = #{claimId} order by id")
    List<RuleExecuteLog> selectByClaimId(Integer claimId);

    @Select("""
            select * from rule_execute_log
            where claim_id = #{claimId} and hit_flag = 1
            order by id
            """)
    List<RuleExecuteLog> selectHitsByClaimId(Integer claimId);
}
