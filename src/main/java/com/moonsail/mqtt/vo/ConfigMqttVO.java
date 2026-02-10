package com.moonsail.mqtt.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * MQTT配置VO（向前端返回详情）
 */
@Data
@Schema(description = "MQTT配置VO")
public class ConfigMqttVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 配置ID
     */
    @Schema(description = "配置ID")
    private Long id;

    /**
     * MQTT主题
     */
    @Schema(description = "MQTT主题")
    private String topic;

    /**
     * 配置描述
     */
    @Schema(description = "配置描述")
    private String desc;

    /**
     * 状态（0：禁用，1：启用）
     */
    @Schema(description = "状态（0：禁用，1：启用）")
    private Integer status;

    /**
     * MQTT服务器地址
     */
    @Schema(description = "MQTT服务器地址")
    private String serverUri;

    /**
     * 连接用户名
     */
    @Schema(description = "连接用户名")
    private String username;

    /**
     * 关联的明细表数据
     */
    @Schema(description = "配置明细表数据列表")
    private List<ConfigMqttDetailVO> detailList;

    /**
     * MQTT连接密码（解密后）
     */
    @Schema(description = "MQTT连接密码（明文）")
    private String password;

    /**
     * 规则链ID（消费后自动执行这个规则链，对应rule_chain表的主键ID）
     */
    @Schema(description = "规则链ID（消费后自动执行这个规则链，对应rule_chain表的主键ID）")
    private Long ruleChainId;

    /**
     * 规则链编码（消费后自动执行这个规则链，对应rule_chain表的chain_code字段）
     */
    @Schema(description = "规则链编码（消费后自动执行这个规则链，对应rule_chain表的chain_code字段）")
    private String ruleChainCode;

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