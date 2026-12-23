package com.expense.mapper.rule;

import com.expense.dto.rule.RuleLogVo;
import com.expense.entity.rule.RuleExecuteLog;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 规则执行日志 Mapper。
 */
@Mapper
public interface RuleExecuteLogMapper {

    /** 日志分页筛选条件（别名 l 为日志表，c 为报销单表） */
    String PAGE_WHERE = """
            <where>
                l.data_delete_flag = 0
                <if test="keyword != null and keyword != ''">
                    and (
                        l.rule_code like concat('%', #{keyword}, '%')
                        or l.rule_name like concat('%', #{keyword}, '%')
                        or l.batch_no like concat('%', #{keyword}, '%')
                        or c.claim_no like concat('%', #{keyword}, '%')
                    )
                </if>
                <if test="hitFlag != null">
                    and l.hit_flag = #{hitFlag}
                </if>
                <if test="action != null">
                    and l.action = #{action}
                </if>
            </where>
            """;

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

    /** 报销单详情页展示：按单据查日志（关联报销单号） */
    @Select("""
            select l.id, l.batch_no, l.claim_id, c.claim_no, l.rule_id, l.rule_code, l.rule_name, l.rule_version,
                   l.hit_flag, l.action, l.risk_score, l.target_type, l.target_id,
                   l.actual_value, l.expect_value, l.message, l.cost_ms, l.execute_time, l.create_time
            from rule_execute_log l
            left join expense_claim c on c.id = l.claim_id
            where l.claim_id = #{claimId} and l.data_delete_flag = 0
            order by l.id
            """)
    List<RuleLogVo> selectVoByClaimId(Integer claimId);

    @Select("""
            select * from rule_execute_log
            where claim_id = #{claimId} and hit_flag = 1
            order by id
            """)
    List<RuleExecuteLog> selectHitsByClaimId(Integer claimId);

    @Select("""
            <script>
            select l.id, l.batch_no, l.claim_id, c.claim_no, l.rule_id, l.rule_code, l.rule_name, l.rule_version,
                   l.hit_flag, l.action, l.risk_score, l.target_type, l.target_id,
                   l.actual_value, l.expect_value, l.message, l.cost_ms, l.execute_time, l.create_time
            from rule_execute_log l
            left join expense_claim c on c.id = l.claim_id
            """ + PAGE_WHERE + """
            order by l.id desc
            limit #{offset}, #{pageSize}
            </script>
            """)
    List<RuleLogVo> page(@Param("keyword") String keyword, @Param("hitFlag") Integer hitFlag,
                         @Param("action") Integer action, @Param("offset") int offset,
                         @Param("pageSize") int pageSize);

    @Select("""
            <script>
            select count(*)
            from rule_execute_log l
            left join expense_claim c on c.id = l.claim_id
            """ + PAGE_WHERE + """
            </script>
            """)
    long count(@Param("keyword") String keyword, @Param("hitFlag") Integer hitFlag,
               @Param("action") Integer action);
}
