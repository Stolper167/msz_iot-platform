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
 * MQTT配置主表实体（对应config_mqtt表）
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "config_mqtt")
@Schema(description = "MQTT配置主表实体")
public class ConfigMqttEntity extends BaseEntity {

    private static final long serialVersionUID = 1L;

    /**
     * 主键ID（雪花算法生成）
     */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * MQTT主题
     */
    @Schema(description = "MQTT主题")
    @TableField(value = "topic")
    private String topic;

    /**
     * 配置描述（desc是SQL关键字，需转义）
     */
    @Schema(description = "配置描述")
    @TableField(value = "`desc`")
    private String desc;

    /**
     * 状态（0：禁用，1：启用）
     */
    @Schema(description = "状态（0：禁用，1：启用）")
    @TableField(value = "status")
    private Integer status;

    /**
     * MQTT服务器地址（必填）
     */
    @Schema(description = "MQTT服务器地址（如tcp://127.0.0.1:1883）")
    @TableField(value = "server_uri")
    private String serverUri;

    /**
     * 连接用户名
     */
    @Schema(description = "连接用户名")
    @TableField(value = "username")
    private String username;

    /**
     * 连接密码
     */
    @Schema(description = "连接密码")
    @TableField(value = "password")
    private String password;

    /**
     * 规则链ID（消费后自动执行这个规则链，对应rule_chain表的主键ID）
     */
    @Schema(description = "规则链ID（消费后自动执行这个规则链，对应rule_chain表的主键ID）")
    @TableField(value = "rule_chain_id")
    private Long ruleChainId;

}