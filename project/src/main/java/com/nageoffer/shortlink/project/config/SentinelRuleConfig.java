

package com.nageoffer.shortlink.project.config;

import com.alibaba.csp.sentinel.slots.block.RuleConstant;
import com.alibaba.csp.sentinel.slots.block.flow.FlowRule;
import com.alibaba.csp.sentinel.slots.block.flow.FlowRuleManager;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Sentinel 限流规则初始化配置。
 *
 * <p>短链接创建接口在公网环境下可能被刷爆，所以这里用 Sentinel 对 create_short-link 资源做 QPS 限流。
 * 当前规则写在代码里，适合教学演示；生产环境通常会接入 Sentinel Dashboard 或配置中心动态管理规则。</p>
 */
@Component
public class SentinelRuleConfig implements InitializingBean {

    /**
     * Spring 初始化 Bean 后回调，在这里加载 Sentinel 流控规则。
     */
    @Override
    public void afterPropertiesSet() throws Exception {
        List<FlowRule> rules = new ArrayList<>();
        FlowRule createOrderRule = new FlowRule();
        createOrderRule.setResource("create_short-link");
        createOrderRule.setGrade(RuleConstant.FLOW_GRADE_QPS);
        createOrderRule.setCount(1);
        rules.add(createOrderRule);
        FlowRuleManager.loadRules(rules);
    }
}
