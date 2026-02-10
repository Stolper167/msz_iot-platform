package com.moonsail.mqtt.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * MQTT配置DTO（接收前端新增/更新请求）
 */
@Data
@Schema(description = "MQTT配置DTO")
public class ConfigMqttDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 配置ID（新增无需传递，更新必传）
     */
    @Schema(description = "配置ID（新增无需传，更新必传）")
    private Long id;

    /**
     * MQTT主题（非空，最大255字符）
     */
    @Schema(description = "MQTT主题", example = "iot/temperature")
    @NotBlank(message = "MQTT主题不能为空")
    @Size(max = 255, message = "MQTT主题长度不能超过255字符")
    private String topic;

    /**
     * 配置描述（最大255字符）
     */
    @Schema(description = "配置描述", example = "温度传感器MQTT配置")
    @Size(max = 255, message = "配置描述长度不能超过255字符")
    private String desc;

    /**
     * 状态（0：禁用，1：启用，非空）
     */
    @Schema(description = "状态（0：禁用，1：启用）", example = "1")
    @NotNull(message = "配置状态不能为空")
    @Min(value = 0, message = "状态只能是0（禁用）或1（启用）")
    @Max(value = 1, message = "状态只能是0（禁用）或1（启用）")
    private Integer status;

    /**
     * MQTT服务器地址（非空，最大255字符）
     */
    @Schema(description = "MQTT服务器地址", example = "tcp://127.0.0.1:1883")
    @NotBlank(message = "MQTT服务器地址不能为空")
    @Size(max = 255, message = "服务器地址长度不能超过255字符")
    private String serverUri;

    /**
     * 连接用户名（最大100字符）
     */
    @Schema(description = "连接用户名", example = "admin")
    @Size(max = 100, message = "用户名长度不能超过100字符")
    private String username;

    /**
     * 连接密码（最大100字符）
     */
    @Schema(description = "连接密码", example = "123456")
    @Size(max = 100, message = "密码长度不能超过100字符")
    private String password;

    /**
     * 规则链ID（消费后自动执行这个规则链，对应rule_chain表的主键ID）
     */
    @Schema(description = "规则链ID（消费后自动执行这个规则链，对应rule_chain表的主键ID）")
    private Long ruleChainId;

    /**
     * 关联的配置明细表数据（新增/更新时同步传递）
     */
    @Schema(description = "配置明细表数据列表")
    private List<ConfigMqttDetailDTO> detailList;
    
}