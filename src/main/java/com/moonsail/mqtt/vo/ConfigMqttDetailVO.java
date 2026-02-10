package com.moonsail.mqtt.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * MQTT配置明细表VO
 */
@Data
@Schema(description = "MQTT配置明细表VO")
public class ConfigMqttDetailVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 明细ID
     */
    @Schema(description = "明细ID")
    private Long id;

    /**
     * 关联的MQTT配置ID（主表ID）
     */
    @Schema(description = "关联的MQTT配置ID")
    private Long configId;

    /**
     * 字段名
     */
    @Schema(description = "字段名")
    private String paramKey;

    /**
     * 字段说明
     */
    @Schema(description = "字段说明")
    private String paramDesc;

    /**
     * 字段类型（string，float，double，int，long，boolean）
     */
    @Schema(description = "字段类型（string，float，double，int，long，boolean）")
    private String paramType;

    /**
     * 标准化key
     */
    @Schema(description = "标准化key")
    private String normalizeKey;

    /**
     * 创建时间
     */
    @Schema(description = "创建时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    @Schema(description = "更新时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime updateTime;

    /**
     * 创建人ID
     */
    @Schema(description = "创建人ID")
    private Long createBy;

    /**
     * 更新人ID
     */
    @Schema(description = "更新人ID")
    private Long updateBy;

}