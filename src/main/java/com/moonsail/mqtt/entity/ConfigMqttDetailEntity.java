package com.moonsail.mqtt.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.moonsail.orm.entity.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * MQTT配置明细表实体（对应config_mqtt_detail表）
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "config_mqtt_detail")
@Schema(description = "MQTT配置明细表实体")
public class ConfigMqttDetailEntity extends BaseEntity {

    private static final long serialVersionUID = 1L;

    /**
     * 主键ID（雪花算法生成）
     */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 关联配置主表ID（外键）
     */
    @Schema(description = "关联配置主表ID")
    @TableField(value = "config_id")
    private Long configId;

    /**
     * 字段名
     */
    @Schema(description = "字段名")
    @TableField(value = "param_key")
    private String paramKey;

    /**
     * 字段说明
     */
    @Schema(description = "字段说明")
    @TableField(value = "param_desc")
    private String paramDesc;

    /**
     * 字段类型（string，float，double，int，long，boolean）
     */
    @Schema(description = "字段类型（string，float，double，int，long，boolean）")
    @TableField(value = "param_type")
    private String paramType;

    /**
     * 标准化key
     */
    @Schema(description = "标准化key")
    @TableField(value = "normalize_key")
    private String normalizeKey;

}