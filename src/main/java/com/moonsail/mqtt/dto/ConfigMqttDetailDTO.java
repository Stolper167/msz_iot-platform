package com.moonsail.mqtt.dto;

import com.moonsail.core.bean.PageRequest;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/**
 * MQTT配置明细表DTO
 */
@Data
@Schema(description = "MQTT配置明细表DTO")
public class ConfigMqttDetailDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 明细ID（新增无需传，更新/删除必传）
     */
    @Schema(description = "明细ID（新增无需传，更新必传）")
    private Long id;

    /**
     * 字段名（非空，最大255字符）
     */
    @Schema(description = "字段名", example = "temperature")
    @NotBlank(message = "字段名不能为空")
    @Size(max = 255, message = "字段名长度不能超过255字符")
    private String paramKey;

    /**
     * 字段说明（最大255字符）
     */
    @Schema(description = "字段说明", example = "温度值")
    @Size(max = 255, message = "字段说明长度不能超过255字符")
    private String paramDesc;

    /**
     * 字段类型（只能是指定类型）
     */
    @Schema(description = "字段类型", example = "float")
    @NotBlank(message = "字段类型不能为空")
    @Pattern(regexp = "^(string|float|double|int|long|boolean)$", message = "字段类型只能是string/float/double/int/long/boolean")
    private String paramType;

    /**
     * 标准化key（最大20字符）
     */
    @Schema(description = "标准化key", example = "temp")
    @Size(max = 20, message = "标准化key长度不能超过20字符")
    private String normalizeKey;

}