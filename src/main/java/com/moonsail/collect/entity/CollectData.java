package com.moonsail.collect.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import com.moonsail.orm.entity.BaseEntity;

import java.sql.Timestamp;

/**
 * 采集数据实体类
 * 对应TDengine数据库中的collect_data表
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("collect_data")
public class CollectData extends BaseEntity {
    private static final long serialVersionUID = 1L;
    
    /**
     * 时间戳
     */
    private Timestamp ts;
    
    /**
     * 数据值
     */
    private String data;
    
    /**
     * 设备编码标签
     */
    private String deviceCode;
    
    /**
     * 传感器编码标签
     */
    private String sensorCode;
    
    /**
     * 标准化键标签
     */
    private String normalizedKey;
    /**
     * 键描述标签
     */
    private String keyDesc;
    /**
     * 键类型标签
     */
    private String keyType;
}