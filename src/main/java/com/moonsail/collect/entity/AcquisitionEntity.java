package com.moonsail.collect.entity;

import lombok.Data;
import java.io.Serializable;

/**
 * 采集数据实体类
 * 用于接收TDengine查询结果
 */
@Data
public class AcquisitionEntity implements Serializable {
    private static final long serialVersionUID = 1L;
    
    /**
     * 标准化键
     */
    private String normalizedKey;
    
    /**
     * 数据值
     */
    private String data;
}