package com.moonsail.mqtt.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.CollectionUtils;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.moonsail.core.bean.Result;
import com.moonsail.core.exception.CustomException;
import com.moonsail.core.exception.ResultCodeEnum;
import com.moonsail.flow.entity.RuleChainEntity;
import com.moonsail.flow.service.RuleChainService;
import com.moonsail.mqtt.dto.ConfigMqttDTO;
import com.moonsail.mqtt.dto.ConfigMqttDetailDTO;
import com.moonsail.mqtt.dto.ConfigMqttQueryDTO;
import com.moonsail.mqtt.entity.ConfigMqttDetailEntity;
import com.moonsail.mqtt.entity.ConfigMqttEntity;
import com.moonsail.mqtt.mapper.ConfigMqttDetailMapper;
import com.moonsail.mqtt.mapper.ConfigMqttMapper;
import com.moonsail.mqtt.service.ConfigMqttService;
import com.moonsail.mqtt.service.MqttConsumerService;
import com.moonsail.mqtt.vo.ConfigMqttDetailVO;
import com.moonsail.mqtt.vo.ConfigMqttVO;
import com.moonsail.orm.entity.BasePage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.annotation.Resource;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Slf4j
public class ConfigMqttServiceImpl extends ServiceImpl<ConfigMqttMapper, ConfigMqttEntity> implements ConfigMqttService {

    @Resource
    private ConfigMqttMapper configMqttMapper;

    @Resource
    private ConfigMqttDetailMapper configMqttDetailMapper;

    @Resource
    @Lazy
    private MqttConsumerService mqttConsumerService;

    @Resource
    private RuleChainService rulechainService;

    /**
     * 新增MQTT配置（含明细）
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<ConfigMqttVO> createConfig(ConfigMqttDTO configMqttDTO, Long operatorId) {
        log.info("新增MQTT配置，主题：{}，操作人：{}", configMqttDTO.getTopic(), operatorId);

        // 1. 校验主题唯一性
        LambdaQueryWrapper<ConfigMqttEntity> topicWrapper = new LambdaQueryWrapper<>();
        topicWrapper.eq(ConfigMqttEntity::getTopic, configMqttDTO.getTopic())
                .eq(ConfigMqttEntity::getIsDeleted, 0);
        if (configMqttMapper.exists(topicWrapper)) {
            log.warn("MQTT主题已存在，主题：{}", configMqttDTO.getTopic());
            return Result.fail(ResultCodeEnum.CONFIG_SAVE_FAIL.getCode(), "该MQTT主题已存在");
        }

        // 2. DTO转Entity
        ConfigMqttEntity configMqttEntity = new ConfigMqttEntity();
        BeanUtils.copyProperties(configMqttDTO, configMqttEntity);
        configMqttEntity.setCreateBy(operatorId);
        configMqttEntity.setUpdateBy(operatorId);
        configMqttEntity.setCreateTime(LocalDateTime.now());
        configMqttEntity.setUpdateTime(LocalDateTime.now());
        configMqttEntity.setPassword(configMqttDTO.getPassword());

        // 3. 保存mqtt配置
        boolean saveResult = save(configMqttEntity);
        if (!saveResult) {
            log.warn("MQTT配置保存失败，主题：{}", configMqttDTO.getTopic());
            return Result.fail(ResultCodeEnum.CONFIG_SAVE_FAIL.getCode(), "配置保存失败");
        }
        Long configId = configMqttEntity.getId();

        // 4. 保存明细表
        List<ConfigMqttDetailDTO> configMqttDetailDTOList = Optional.ofNullable(configMqttDTO.getDetailList()).orElseGet(ArrayList::new);
        if (!configMqttDetailDTOList.isEmpty()) {
            List<ConfigMqttDetailEntity> configMqttDetailEntityList = configMqttDetailDTOList.stream().map(configMqttDetailDTO -> {
                ConfigMqttDetailEntity configMqttDetailEntity = new ConfigMqttDetailEntity();
                BeanUtils.copyProperties(configMqttDetailDTO, configMqttDetailEntity);
                configMqttDetailEntity.setConfigId(configId);
                configMqttDetailEntity.setCreateBy(operatorId);
                configMqttDetailEntity.setUpdateBy(operatorId);
                configMqttDetailEntity.setCreateTime(LocalDateTime.now());
                configMqttDetailEntity.setUpdateTime(LocalDateTime.now());
                return configMqttDetailEntity;
            }).collect(Collectors.toList());

            int insertCount = configMqttDetailMapper.batchInsert(configMqttDetailEntityList);
            if (insertCount <= 0) {
                log.warn("明细表保存失败，配置ID：{}", configId);
                return Result.fail(ResultCodeEnum.CONFIG_SAVE_FAIL.getCode(), "明细表保存失败");
            }
        }

        // 5. 启动消费者
        if (Objects.nonNull(configMqttDTO.getStatus()) && configMqttDTO.getStatus() == 1) {
            try {
                mqttConsumerService.startConsumer(configMqttEntity);
            } catch (Exception e) {
                log.error("启动MQTT消费者失败，配置ID：{}", configId, e);
                throw new CustomException(ResultCodeEnum.UNKNOWN.getCode(), "启动MQTT消费者失败");
            }
        }

        // 简化返回值：只返回核心信息（ID、主题、状态等），不重复查询数据库
        ConfigMqttVO configMqttVO = new ConfigMqttVO();
        configMqttVO.setId(configId);
        configMqttVO.setTopic(configMqttEntity.getTopic());
        configMqttVO.setStatus(configMqttEntity.getStatus());
        configMqttVO.setServerUri(configMqttEntity.getServerUri());
        configMqttVO.setCreateTime(configMqttEntity.getCreateTime());
        configMqttVO.setDesc(configMqttEntity.getDesc());
        if (configMqttDTO.getRuleChainId() != null) {
            configMqttVO.setRuleChainId(configMqttEntity.getRuleChainId());
            RuleChainEntity ruleChain = rulechainService.getRuleChainById(configMqttDTO.getRuleChainId());
            if (ruleChain != null) {
                configMqttVO.setRuleChainCode(ruleChain.getChainCode());
            } else {
                log.warn("规则链不存在，ID：{}", configMqttDTO.getRuleChainId());
            }
        }
        // 不返回密码（敏感信息）和明细列表（前端可通过详情接口单独获取）

        log.info("新增MQTT配置成功，配置ID：{}", configId);
        return Result.ok(configMqttVO);
    }

    /**
     * 更新MQTT配置（含明细）
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<ConfigMqttVO> updateConfig(ConfigMqttDTO configMqttDTO, Long operatorId) {
        Long configId = configMqttDTO.getId();
        if (Objects.isNull(configId)) {
            throw new CustomException(ResultCodeEnum.PARAMS_CHECK_FAIL.getCode(), "配置ID不能为空");
        }
        log.info("更新MQTT配置，ID：{}，操作人：{}", configId, operatorId);

        // 1. 校验主表存在性
        ConfigMqttEntity existConfigMqttEntity = getById(configId);
        if (Objects.isNull(existConfigMqttEntity)) {
            throw new CustomException(ResultCodeEnum.CONFIG_NOT_EXIST.getCode(), "配置不存在");
        }

        // 2. 校验主题唯一性
        LambdaQueryWrapper<ConfigMqttEntity> topicWrapper = new LambdaQueryWrapper<>();
        topicWrapper.eq(ConfigMqttEntity::getTopic, configMqttDTO.getTopic())
                .ne(ConfigMqttEntity::getId, configId)
                .eq(ConfigMqttEntity::getIsDeleted, 0);
        if (configMqttMapper.exists(topicWrapper)) {
            log.warn("该MQTT主题已被其他配置使用，主题：{}，配置ID：{}", configMqttDTO.getTopic(), configId);
            throw new CustomException(ResultCodeEnum.CONFIG_UPDATE_FAIL.getCode(), "该MQTT主题已被其他配置使用");
        }

        // 3. 更新主表 config_mqtt
        LambdaUpdateWrapper<ConfigMqttEntity> mainUpdateWrapper = new LambdaUpdateWrapper<>();
        mainUpdateWrapper.eq(ConfigMqttEntity::getId, configId)
                .set(ConfigMqttEntity::getUpdateBy, operatorId)
                .set(ConfigMqttEntity::getUpdateTime, LocalDateTime.now())
                .set(Objects.nonNull(configMqttDTO.getTopic()), ConfigMqttEntity::getTopic, configMqttDTO.getTopic())
                .set(Objects.nonNull(configMqttDTO.getDesc()), ConfigMqttEntity::getDesc, configMqttDTO.getDesc())
                .set(Objects.nonNull(configMqttDTO.getStatus()), ConfigMqttEntity::getStatus, configMqttDTO.getStatus())
                .set(Objects.nonNull(configMqttDTO.getServerUri()), ConfigMqttEntity::getServerUri, configMqttDTO.getServerUri())
                .set(Objects.nonNull(configMqttDTO.getUsername()), ConfigMqttEntity::getUsername, configMqttDTO.getUsername())
                .set(Objects.nonNull(configMqttDTO.getPassword()), ConfigMqttEntity::getPassword, configMqttDTO.getPassword())
                .set(ConfigMqttEntity::getRuleChainId, configMqttDTO.getRuleChainId());

        boolean updateMain = update(mainUpdateWrapper);
        if (!updateMain) {
            throw new CustomException(ResultCodeEnum.CONFIG_UPDATE_FAIL.getCode(), "MQTT配置更新失败");
        }

        // 4. 处理明细表
        List<ConfigMqttDetailVO> oldDetailVoList = configMqttDetailMapper.selectVoByConfigId(configId);
        List<ConfigMqttDetailDTO> newDetailDTOList = Optional.ofNullable(configMqttDTO.getDetailList()).orElseGet(ArrayList::new);

        // 物理删除所有旧明细记录
        if (!oldDetailVoList.isEmpty()) {
            configMqttDetailMapper.physicalDeleteByConfigId(configId);
        }

        // 插入所有新明细记录
        if (!newDetailDTOList.isEmpty()) {
            List<ConfigMqttDetailEntity> newDetailEntities = newDetailDTOList.stream().map(detailDTO -> {
                ConfigMqttDetailEntity detailEntity = new ConfigMqttDetailEntity();
                BeanUtils.copyProperties(detailDTO, detailEntity);
                detailEntity.setConfigId(configId);
                detailEntity.setCreateBy(operatorId);
                detailEntity.setUpdateBy(operatorId);
                detailEntity.setCreateTime(LocalDateTime.now());
                detailEntity.setUpdateTime(LocalDateTime.now());
                // 清除所有记录的ID，让数据库生成新的ID，避免主键冲突
                detailEntity.setId(null);
                return detailEntity;
            }).collect(Collectors.toList());

            configMqttDetailMapper.batchInsert(newDetailEntities);
        }

        // 5. 重启消费者
        try {
            ConfigMqttEntity updatedMain = getById(configId);
            // 使用同步块确保重启操作的原子性
            synchronized (String.valueOf(configId).intern()) {
                mqttConsumerService.restartConsumer(updatedMain);
            }
        } catch (Exception e) {
            log.error("重启MQTT消费者失败，配置ID：{}", configId, e);
            String errMsg = "配置更新成功，但消费者重启失败";
            if (e.getMessage() != null && !e.getMessage().isEmpty()) {
                errMsg += "：" + e.getMessage();
            } else {
                errMsg += "，请重试";
            }
            throw new CustomException(ResultCodeEnum.UNKNOWN.getCode(), errMsg, e);
        }

        // 简化返回值
        ConfigMqttVO resultVO = new ConfigMqttVO();
        resultVO.setId(configId);
        resultVO.setTopic(Objects.nonNull(configMqttDTO.getTopic()) ? configMqttDTO.getTopic() : existConfigMqttEntity.getTopic());
        resultVO.setStatus(Objects.nonNull(configMqttDTO.getStatus()) ? configMqttDTO.getStatus() : existConfigMqttEntity.getStatus());
        resultVO.setServerUri(Objects.nonNull(configMqttDTO.getServerUri()) ? configMqttDTO.getServerUri() : existConfigMqttEntity.getServerUri());
        resultVO.setUpdateTime(LocalDateTime.now());
        resultVO.setDesc(Objects.nonNull(configMqttDTO.getDesc()) ? configMqttDTO.getDesc() : existConfigMqttEntity.getDesc());
        resultVO.setUsername(Objects.nonNull(configMqttDTO.getUsername()) ? configMqttDTO.getUsername() : existConfigMqttEntity.getUsername());
        resultVO.setPassword(Objects.nonNull(configMqttDTO.getPassword()) ? configMqttDTO.getPassword() : existConfigMqttEntity.getPassword());
        resultVO.setRuleChainId(configMqttDTO.getRuleChainId());

        if (configMqttDTO.getRuleChainId() != null) {
            RuleChainEntity ruleChain = rulechainService.getRuleChainById(configMqttDTO.getRuleChainId());
            if (ruleChain != null) {
                resultVO.setRuleChainCode(ruleChain.getChainCode());
            }
        } else {
            resultVO.setRuleChainCode(null);
        }

        // 查询并设置明细列表
        List<ConfigMqttDetailVO> detailVOList = configMqttDetailMapper.selectVoByConfigId(configId);
        resultVO.setDetailList(detailVOList);

        log.info("更新MQTT配置成功，配置ID：{}", configId);
        return Result.ok(resultVO);
    }

    /**
     * 查询配置详情（含明细）
     */
    @Override
    public Result<ConfigMqttVO> getConfigById(Long id) {
        log.debug("查询MQTT配置详情，ID：{}", id);
        // 1. 查主表Entity
        ConfigMqttEntity configMqttEntity = getById(id);
        if (Objects.isNull(configMqttEntity)) {
            log.warn("查询MQTT配置详情失败，配置不存在，ID：{}", id);
            return Result.fail(ResultCodeEnum.CONFIG_NOT_EXIST.getCode(), "配置不存在");
        }

        // 2. 将Entity转换为VO
        ConfigMqttVO configMqttVO = new ConfigMqttVO();
        configMqttVO.setId(configMqttEntity.getId());
        configMqttVO.setTopic(configMqttEntity.getTopic());
        configMqttVO.setDesc(configMqttEntity.getDesc());
        configMqttVO.setStatus(configMqttEntity.getStatus());
        configMqttVO.setServerUri(configMqttEntity.getServerUri());
        configMqttVO.setUsername(configMqttEntity.getUsername());
        configMqttVO.setCreateTime(configMqttEntity.getCreateTime());
        configMqttVO.setUpdateTime(configMqttEntity.getUpdateTime());
        configMqttVO.setCreateBy(configMqttEntity.getCreateBy());
        configMqttVO.setUpdateBy(configMqttEntity.getUpdateBy());
        configMqttVO.setPassword(configMqttEntity.getPassword());
        if (configMqttEntity.getRuleChainId() != null) {
            configMqttVO.setRuleChainId(configMqttEntity.getRuleChainId());
            RuleChainEntity ruleChain = rulechainService.getRuleChainById(configMqttEntity.getRuleChainId());
            if (ruleChain != null) {
                configMqttVO.setRuleChainCode(ruleChain.getChainCode());
            } else {
                log.warn("规则链不存在，ID：{}", configMqttEntity.getRuleChainId());
            }
        }

        // 3. 查明细  直接返回VO列表
        List<ConfigMqttDetailVO> configMqttDetailVOList = configMqttDetailMapper.selectVoByConfigId(id);
        configMqttVO.setDetailList(configMqttDetailVOList);

        return Result.ok(configMqttVO);
    }

    /**
     * 分页查询配置列表
     */
    @Override
    public Result<BasePage<ConfigMqttVO>> pageConfig(ConfigMqttQueryDTO configMqttQueryDTO) {
        log.info("分页查询MQTT配置，条件：{}", configMqttQueryDTO);
        // 1. 构建分页和查询条件
        Page<ConfigMqttEntity> page = new Page<>(configMqttQueryDTO.getPageNum(), configMqttQueryDTO.getPageSize());
        LambdaQueryWrapper<ConfigMqttEntity> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.like(Objects.nonNull(configMqttQueryDTO.getTopic()), ConfigMqttEntity::getTopic, configMqttQueryDTO.getTopic())
                .eq(Objects.nonNull(configMqttQueryDTO.getStatus()), ConfigMqttEntity::getStatus, configMqttQueryDTO.getStatus())
                .eq(ConfigMqttEntity::getIsDeleted, 0)
                .orderByDesc(ConfigMqttEntity::getUpdateTime);

        // 2. 执行分页查询（主表Entity）
        Page<ConfigMqttEntity> entityPage = configMqttMapper.selectPage(page, queryWrapper);
        if (entityPage.getRecords().isEmpty()) {
            return Result.ok(BasePage.init(entityPage.getCurrent(), entityPage.getSize(), 0L, new ArrayList<>()));
        }

        // 3. 批量查明细
        List<Long> configIdList = entityPage.getRecords().stream()
                .map(ConfigMqttEntity::getId)
                .collect(Collectors.toList());
        // 批量查VO
        List<ConfigMqttDetailVO> detailVOList = configMqttDetailMapper.selectVoBatchByConfigIds(configIdList);
        // 分组：configId → 明细VO列表（便于后续关联）
        Map<Long, List<ConfigMqttDetailVO>> detailVoMap = detailVOList.stream().collect(Collectors.groupingBy(ConfigMqttDetailVO::getConfigId));

        // 4. 主表Entity转VO + 关联明细
        List<ConfigMqttVO> resultVoList = entityPage.getRecords().stream().map(entity -> {
            ConfigMqttVO configMqttVo = new ConfigMqttVO();
            BeanUtils.copyProperties(entity, configMqttVo);
            // 关联明细（从分组map中取，无需再查库）
            configMqttVo.setDetailList(detailVoMap.getOrDefault(entity.getId(), new ArrayList<>()));
            // 添加ruleChainId到返回值
            if (entity.getRuleChainId() != null) {
                RuleChainEntity ruleChain = rulechainService.getRuleChainById(entity.getRuleChainId());
                if (ruleChain != null) {
                    configMqttVo.setRuleChainCode(ruleChain.getChainCode());
                } else {
                    log.warn("规则链不存在，ID：{}", entity.getRuleChainId());
                }
            }
            return configMqttVo;
        }).collect(Collectors.toList());

        // 5. 封装分页结果
        BasePage<ConfigMqttVO> resultPage = BasePage.init(
                entityPage.getCurrent(),
                entityPage.getSize(),
                entityPage.getTotal(),
                resultVoList
        );

        return Result.ok(resultPage);
    }

    /**
     * 根据配置ID查询明细列表
     */
    @Override
    public Result<List<ConfigMqttDetailVO>> getDetailByConfigId(Long configId) {
        log.info("查询配置明细列表，配置ID：{}", configId);
        if (Objects.isNull(configId)) {
            log.warn("查询配置明细列表失败，配置ID为空");
            return Result.fail(ResultCodeEnum.PARAMS_CHECK_FAIL.getCode(), "配置ID不能为空");
        }

        List<ConfigMqttDetailVO> detailVOs = configMqttDetailMapper.selectVoByConfigId(configId);

        log.info("查询配置明细列表成功，配置ID：{}，查询到{}条明细", configId, detailVOs.size());
        return Result.ok(detailVOs);
    }

    /**
     * 批量删除配置（含关联明细）
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<Void> batchDeleteConfig(List<Long> ids, Long operatorId) {
        log.info("批量删除MQTT配置，IDs：{}，操作人：{}", ids, operatorId);
        if (CollectionUtils.isEmpty(ids)) {
            log.warn("批量删除MQTT配置失败，ID列表为空");
            return Result.fail(ResultCodeEnum.PARAMS_CHECK_FAIL.getCode(), "请选择要删除的配置");
        }

        // 1. 校验存在的ID（优化：避免删除已删除的ID导致计数不准）
        LambdaQueryWrapper<ConfigMqttEntity> existWrapper = new LambdaQueryWrapper<>();
        existWrapper.in(ConfigMqttEntity::getId, ids)
                .eq(ConfigMqttEntity::getIsDeleted, 0);
        List<Long> existIds = configMqttMapper.selectList(existWrapper).stream()
                .map(ConfigMqttEntity::getId)
                .collect(Collectors.toList());
        if (existIds.isEmpty()) {
            return Result.fail(ResultCodeEnum.CONFIG_BATCH_DELETE_FAIL.getCode(), "所选配置均已删除或不存在");
        }

        // 2. 批量删除主表
        LambdaUpdateWrapper<ConfigMqttEntity> mainUpdateWrapper = new LambdaUpdateWrapper<>();
        mainUpdateWrapper.set(ConfigMqttEntity::getIsDeleted, 1)
                .set(ConfigMqttEntity::getUpdateBy, operatorId)
                .set(ConfigMqttEntity::getUpdateTime, LocalDateTime.now()) // 若自动填充则删除
                .in(ConfigMqttEntity::getId, existIds);
        int updateMainCount = configMqttMapper.update(null, mainUpdateWrapper);

        // 3. 物理删除明细表记录
        for (Long configId : existIds) {
            configMqttDetailMapper.physicalDeleteByConfigId(configId);
        }

        // 4. 停止消费者（优化：单条失败不影响整体，记录日志）
        existIds.forEach(id -> {
            try {
                mqttConsumerService.stopConsumer(id);
            } catch (Exception e) {
                log.error("停止MQTT消费者失败，配置ID：{}", id, e);
                // 不抛异常，仅记录错误（避免一个消费者失败导致删除回滚）
            }
        });

        log.info("批量删除MQTT配置成功，请求IDs：{}，实际删除IDs：{}，影响主表记录数：{}", ids, existIds, updateMainCount);
        return Result.ok();
    }
}