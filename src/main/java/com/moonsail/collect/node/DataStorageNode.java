package com.moonsail.collect.node;

import com.moonsail.collect.mapper.WideMapper;
import com.yomahub.liteflow.core.NodeComponent;
import com.yomahub.liteflow.slot.DefaultContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.sql.Timestamp;
import java.util.List;
import java.util.Map;

/**
 * @program: iot-platform
 * @description: 数据保存节点
 * @author: 席璐伟
 * @create: 2025-10-14 16:18
 **/
@Component("dataStorageNode")
@Slf4j
public class DataStorageNode extends NodeComponent {

    @Autowired
    private WideMapper wideMapper;

    @Override
    public void process() throws Exception {

        // 1. 获取自定义上下文,使用默认获取上下文
        DefaultContext context = this.getContextBean(DefaultContext.class);

        // 2. 从上下文读取转换后的结果（注意类型转换）
        Map<String, String> resultMap = context.getData("convertedResult");

        // 获取表名
        String tableName = context.getData("tableName");
        // 获取选择的字段
        List<String> chooseWideField = context.getData("chooseWideField");

        // 动态sql
        if (chooseWideField != null && !chooseWideField.isEmpty()) {
            log.info("开始存储数据到宽表: {}", tableName);
            // 添加宽表的ts
            chooseWideField.add("ts");
            Timestamp ts = new Timestamp(System.currentTimeMillis());
            resultMap.put("ts", ts.toString());

            wideMapper.insertDynamic(tableName,chooseWideField, resultMap);
        }else {
            log.debug("未选择字段，跳过存储");
        }


    }
}
