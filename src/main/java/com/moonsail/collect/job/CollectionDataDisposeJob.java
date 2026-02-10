package com.moonsail.collect.job;

import com.moonsail.core.bean.Result;
import com.moonsail.core.utils.JsonUtils;
import com.moonsail.flow.dto.RuleChainExecuteResultDTO;
import com.moonsail.flow.service.RuleChainService;
import com.moonsail.job.annotation.JobMetadata;
import com.moonsail.job.base.AbstractJob;
import com.moonsail.job.constant.JobConstant;
import lombok.extern.slf4j.Slf4j;
import org.quartz.JobDataMap;
import org.quartz.JobExecutionContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * @program: iot-platform
 * @description: 数据采集处理定时任务
 * @author: 席璐伟
 * @create: 2025-10-16 16:35
 **/
@JobMetadata(
        name = "数据采集处理定时任务",
        description = "数据采集处理定时任务",
        module = "数据采集处理定时任务"
)
@Component
@Slf4j
public class CollectionDataDisposeJob extends AbstractJob {

    @Autowired
    private RuleChainService ruleChainService;

    @Override
    public void doExecute(JobExecutionContext context) throws Exception {

        //获取执行参数
        JobDataMap jobDataMap = context.getJobDetail().getJobDataMap();
        String jobParam = jobDataMap.getString(JobConstant.JOB_PARAM);

        Map jobParamMap = JsonUtils.parseObject(jobParam, Map.class);

        //获取规则链编号
        String chainCode = jobParamMap.get("chainCode").toString();

        Map<String, Object> paramsInf = (Map<String, Object>) jobParamMap.get("params");

        try {
            Result<RuleChainExecuteResultDTO> ruleChainExecuteResultDTOResult = ruleChainService.executeRuleChain(chainCode,paramsInf);

            if (!ruleChainExecuteResultDTOResult.getSuccess()) {
                log.warn("数据处理失败：{}", ruleChainExecuteResultDTOResult.getMsg());
            }
        } catch (Exception e) {
            log.error("调用规则链：{}时发生异常，跳过规则链避免影响主流程,异常信息：{} ", chainCode,e.getMessage());
        }





    }
}
