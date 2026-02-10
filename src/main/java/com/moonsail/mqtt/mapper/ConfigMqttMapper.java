package com.moonsail.mqtt.mapper;

import com.moonsail.mqtt.entity.ConfigMqttEntity;
import com.moonsail.mqtt.vo.ConfigMqttVO;
import com.moonsail.orm.mapper.BaseMapperPlus;
import org.apache.ibatis.annotations.Mapper;

/**
 * MQTT配置主表Mapper
 */
@Mapper
public interface ConfigMqttMapper extends BaseMapperPlus<ConfigMqttEntity, ConfigMqttVO> {

}