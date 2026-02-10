package com.moonsail.mqtt.dto;

import com.moonsail.core.bean.PageRequest;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/**
 * MQTT配置分页查询DTO
 */
@Data
@Schema(description = "MQTT配置查询DTO")
public class ConfigMqttQueryDTO extends PageRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主题模糊查询（支持部分匹配）
     */
    @Schema(description = "MQTT主题（模糊查询）", example = "iot/temp")
    @Size(max = 255, message = "主题查询条件长度不能超过255字符")
    private String topic;

    /**
     * 状态筛选（0：禁用，1：启用，null：查询全部）
     */
    @Schema(description = "状态筛选（0：禁用，1：启用，不传则查询全部）", example = "1")
    @Min(value = 0, message = "状态只能是0（禁用）或1（启用）")
    @Max(value = 1, message = "状态只能是0（禁用）或1（启用）")
    private Integer status;

    /**
     * 服务器地址模糊查询（可选，根据业务需求添加）
     */
    @Schema(description = "MQTT服务器地址（模糊查询）", example = "tcp://127.0.0.1")
    @Size(max = 255, message = "服务器地址查询条件长度不能超过255字符")
    private String serverUri;

}