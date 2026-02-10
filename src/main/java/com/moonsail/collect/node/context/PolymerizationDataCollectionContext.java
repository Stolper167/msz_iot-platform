package com.moonsail.collect.node.context;

import com.moonsail.collect.entity.AcquisitionEntity;
import com.yomahub.liteflow.slot.DefaultContext;
import lombok.Data;

import java.util.List;

/**
 * @program: iot-platform
 * @description: 聚合数据采集上下文
 * @author: 席璐伟
 * @create: 2025-10-14 15:33
 **/
@Data
public class PolymerizationDataCollectionContext extends DefaultContext {

    private List<AcquisitionEntity> acquisitionList;//数据采集列表

}
