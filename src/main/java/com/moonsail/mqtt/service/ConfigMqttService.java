package com.moonsail.mqtt.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.moonsail.core.bean.Result;
import com.moonsail.mqtt.dto.ConfigMqttDTO;
import com.moonsail.mqtt.dto.ConfigMqttQueryDTO;
import com.moonsail.mqtt.entity.ConfigMqttEntity;
import com.moonsail.mqtt.vo.ConfigMqttDetailVO;
import com.moonsail.mqtt.vo.ConfigMqttVO;
import com.moonsail.orm.entity.BasePage;

import java.util.List;

/**
 * MQTT配置Service接口
 */
public interface ConfigMqttService extends IService<ConfigMqttEntity> {

    /**
     * 新增MQTT配置（含明细）
     * @param configMqttDTO 配置DTO
     * @param operatorId 操作人ID
     * @return 新增的配置实体
     */
    Result<ConfigMqttVO> createConfig(ConfigMqttDTO configMqttDTO, Long operatorId);

    /**
     * 更新MQTT配置（含明细：新增/修改/删除）
     * @param configMqttDTO 配置DTO
     * @param operatorId 操作人ID
     * @return 更新后的配置VO（含明细列表）
     */
    Result<ConfigMqttVO> updateConfig(ConfigMqttDTO configMqttDTO, Long operatorId);

    /**
     * 根据ID查询配置详情（含明细）
     * @param id 配置ID
     * @return 配置VO（含明细）
     */
    Result<ConfigMqttVO> getConfigById(Long id);

    /**
     * 分页查询配置列表
     * @param configMqttQueryDTO 查询条件
     * @return 分页结果（ConfigMqttVO列表）
     */
    Result<BasePage<ConfigMqttVO>> pageConfig(ConfigMqttQueryDTO configMqttQueryDTO);

    /**
     * 根据配置ID查询明细列表
     * @param configId 配置ID
     * @return 明细列表
     */
    Result<List<ConfigMqttDetailVO>> getDetailByConfigId(Long configId);

    /**
     * 批量删除配置（含关联明细）
     * @param ids 配置ID列表
     * @param operatorId 操作人ID
     * @return 操作结果
     */
    Result<Void> batchDeleteConfig(List<Long> ids, Long operatorId);

}