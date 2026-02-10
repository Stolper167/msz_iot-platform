package com.moonsail.collect.node;

import com.moonsail.core.exception.CustomException;
import com.moonsail.core.exception.ResultCodeEnum;
import com.moonsail.core.utils.StringUtils;
import com.moonsail.collect.mapper.CollectDataMapper;
import com.moonsail.collect.entity.AcquisitionEntity;
import com.moonsail.collect.node.enums.CollectTimeScopeEnum;
import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import com.yomahub.liteflow.slot.DefaultContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * @program: iot-platform
 * @description: 采集数据节点
 * @author: 席璐伟
 * @create: 2025-10-14 15:23
 **/
@LiteflowComponent("dataCollectionNode")
@Slf4j
public class DataCollectionNode extends NodeComponent {

    @Autowired
    private CollectDataMapper collectDataMapper;


    @Override
    public void process() throws Exception {

        // 获取默认上下文
        DefaultContext context = this.getContextBean(DefaultContext.class);

        // 获取请求数据
        Map<String, Object> requestData = (Map<String, Object>) this.getRequestData();
        // 封装采集的请求参数
        String options = requestData.get("options").toString();

        Long time = 0L;
        String tableName = "";
        // 根据请求的时间范围查询数据
        // 遍历CollectTimeScopeEnum找到对应的时间范围
        for (CollectTimeScopeEnum e : CollectTimeScopeEnum.values()) {
            if (e.getOptions().equals(options)) {
                time = e.getTime();
                tableName = e.getTableName();
            }
        }

        if (time.equals(0L) || StringUtils.isEmpty(tableName)) {
            throw new CustomException(ResultCodeEnum.UNKNOWN.getCode(), "未匹配到获取的时间范围");
        }

        // 格式化开始时间
        String startTime = LocalDateTime.now().minusMinutes(time).format((DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));

        // 格式化结束时间
        String endTime = LocalDateTime.now().format((DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));

        // 查询采集的数据
        List<AcquisitionEntity> acquisitionEntities = collectDataMapper.selectLastDataByKey(startTime,endTime);

        if (acquisitionEntities == null || acquisitionEntities.size() == 0) {
            log.info("没有采集到数据");
            // 无数据停止执行之后的节点
            context.setData("chooseExecute", true);
        } else {
            log.info("采集到数据");
            // 有数据继续执行之后的节点
            context.setData("chooseExecute", false);
        }

        // 对特殊key的处理
        // 获取特殊key列表
        List<String> specialKey = context.getData("specialKey");
        List<AcquisitionEntity> specialKeyData= null;
        if (specialKey == null || specialKey.isEmpty()) {
            specialKeyData = collectDataMapper.selectMaxDataByKeys(startTime, endTime, specialKey);
        }

        // 替换特殊key的数据
        if (specialKeyData != null && specialKeyData.size() > 0) {
            Map<String, String> specialKeyDataMap = specialKeyData.stream()
                    .collect(Collectors.toMap(
                            AcquisitionEntity::getNormalizedKey,
                            AcquisitionEntity::getData
                    ));
            for (AcquisitionEntity entity : acquisitionEntities) {
                String normalizedKey = entity.getNormalizedKey();
                if (specialKeyDataMap.containsKey(normalizedKey)) {
                    String maxData = specialKeyDataMap.get(normalizedKey);
                    entity.setData(maxData);
                }
            }
        }

        context.setData("tableName", tableName); // 存储列表
        context.setData("acquisitionEntities", acquisitionEntities); // 存储列表
    }

    @Override
    public boolean isEnd() {
        // 获取默认上下文
        DefaultContext context = this.getContextBean(DefaultContext.class);
        Boolean chooseExecute = context.getData("chooseExecute");
        // 判断是否执行之后的节点，添加null检查
        // 默认为true，即结束流程
        return chooseExecute != null ? chooseExecute : true;
    }


}
