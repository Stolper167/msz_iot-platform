package com.moonsail.collect.node;

import com.moonsail.collect.mapper.CollectDataMapper;
import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import com.yomahub.liteflow.slot.DefaultContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;

import java.sql.Timestamp;
import java.util.List;
import java.util.Map;

/**
 * @program: iot-platform
 * @description: 采集数据保存子表
 * @author: 席璐伟
 * @create: 2025-10-24 14:09
 **/
@LiteflowComponent("collectionDataStorageSubtable")
@Slf4j
public class CollectionDataStorageSubtable extends NodeComponent {

    @Autowired
    private CollectDataMapper collectDataMapper;

    @Override
    public void process() throws Exception {
//        // 获取上下文
        DefaultContext context = this.getContextBean(DefaultContext.class);

        Map<String, Object> requestData = (Map<String, Object>) this.getRequestData();

//        // 获取计算后的数据
        Map<String, Object> resultMap = context.getData("countData");

        log.info("将保存数据到子表：{}", resultMap);
//
//        //遍历保存数据
        for (Map.Entry<String, Object> entry : resultMap.entrySet()) {
            //获取数据
            String key = entry.getKey();
            Timestamp timestamp = new Timestamp(System.currentTimeMillis());
            List value = (List) entry.getValue();
            String data = value.get(0).toString();

            String keyType = value.get(1).toString();

            // 保存到子表
            collectDataMapper.insertSubTableWithLowercaseName(key, timestamp, data,key,"","","",keyType);
        }

        log.info("保存数据完成");

    }
}
