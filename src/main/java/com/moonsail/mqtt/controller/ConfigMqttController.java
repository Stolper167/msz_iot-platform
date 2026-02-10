package com.moonsail.mqtt.controller;

import com.moonsail.core.bean.IdsParam;
import com.moonsail.core.bean.Result;
import com.moonsail.core.exception.ResultCodeEnum;
import com.moonsail.core.handler.CurrentUserHandler;
import com.moonsail.mqtt.dto.ConfigMqttDTO;
import com.moonsail.mqtt.dto.ConfigMqttQueryDTO;
import com.moonsail.mqtt.service.ConfigMqttService;
import com.moonsail.mqtt.service.TDengineDataService;
import com.moonsail.mqtt.vo.ConfigMqttDetailVO;
import com.moonsail.mqtt.vo.ConfigMqttVO;
import com.moonsail.orm.entity.BasePage;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.util.CollectionUtils;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * MQTT配置Controller（提供增删改查接口）
 */
@Tag(name = "MQTT配置管理")
@RestController
@RequestMapping("/mqtt/config")
@Slf4j
public class ConfigMqttController {

    @Resource
    private ConfigMqttService configMqttService;

    @Resource
    private TDengineDataService tdengineDataService;


    /**
     * 查询TDengine中的时序数据（按设备、传感器、时间范围）
     */
    @Operation(summary = "查询TDengine时序数据", description = "按设备编码、传感器编码、时间范围查询数据")
    @GetMapping("/tdengine/query")
    public Result<List<Map<String, Object>>> queryTDengineData(
            @Parameter(description = "设备编码") @RequestParam String deviceCode,
            @Parameter(description = "传感器编码（对应MQTT字段名）") @RequestParam String sensorCode,
            @Parameter(description = "开始时间戳（毫秒）") @RequestParam Long startTime,
            @Parameter(description = "结束时间戳（毫秒）") @RequestParam Long endTime) {

        log.info("查询TDengine数据：deviceCode={}, sensorCode={}, startTime={}, endTime={}",
                deviceCode, sensorCode, startTime, endTime);

        List<Map<String, Object>> data = tdengineDataService.queryTDengineData(deviceCode, sensorCode, startTime, endTime);
        return Result.ok(data);
    }

    /**
     * 新增MQTT配置（含明细）
     */
    @Operation(summary = "新增MQTT配置", description = "一次性保存主表和明细表数据")
    @PostMapping
    public Result<ConfigMqttVO> createConfig(@Valid @RequestBody ConfigMqttDTO configMqttDTO) {
        log.info("新增MQTT配置，主题：{}", configMqttDTO.getTopic());
        Long operatorId = CurrentUserHandler.getUserId();
        return configMqttService.createConfig(configMqttDTO, operatorId);
    }

    /**
     * 更新MQTT配置（含明细增删改）
     */
    @Operation(summary = "更新MQTT配置", description = "同步更新主表和明细表（支持明细新增/修改/删除）")
    @PutMapping
    public Result<ConfigMqttVO> updateConfig(@Valid @RequestBody ConfigMqttDTO configMqttDTO) {
        log.info("更新MQTT配置，ID：{}", configMqttDTO.getId());
        Long operatorId = CurrentUserHandler.getUserId();
        return configMqttService.updateConfig(configMqttDTO, operatorId);
    }

    /**
     * 查询配置详情（含明细）
     */
    @Operation(summary = "查询MQTT配置详情", description = "根据配置ID查询主表和关联的明细表数据")
    @GetMapping("/{id}")
    public Result<ConfigMqttVO> getConfigById(
            @Parameter(description = "MQTT配置ID") @PathVariable Long id) {
        log.info("查询MQTT配置详情，ID：{}", id);
        if (id == null) {
            return Result.fail(ResultCodeEnum.PARAMS_CHECK_FAIL.getCode(), "配置ID不能为空");
        }
        return configMqttService.getConfigById(id);
    }

    /**
     * 分页查询MQTT配置（包括配置明细列表）
     */
    @Operation(summary = "分页查询MQTT配置（包括配置明细列表）", description = "支持主题模糊查询和状态筛选")
    @PostMapping("/page")
    public Result<BasePage<ConfigMqttVO>> pageConfig(@Valid @RequestBody ConfigMqttQueryDTO queryDTO) {
        log.info("分页查询MQTT配置，条件：{}", queryDTO);
        return configMqttService.pageConfig(queryDTO);
    }

    /**
     * 根据配置ID查询明细列表
     */
    @Operation(summary = "查询配置明细列表", description = "根据配置ID查询关联的所有明细表数据（详情页专用）")
    @GetMapping("/{configId}/details")
    public Result<List<ConfigMqttDetailVO>> getDetailByConfigId(
            @Parameter(description = "MQTT配置ID") @PathVariable Long configId) {
        log.info("查询配置明细列表，配置ID：{}", configId);
        if (configId == null) {
            return Result.fail(ResultCodeEnum.PARAMS_CHECK_FAIL.getCode(), "配置ID不能为空");
        }
        return configMqttService.getDetailByConfigId(configId);
    }

    /**
     * 批量删除MQTT配置（含关联明细）
     */
    @Operation(summary = "批量删除MQTT配置", description = "逻辑删除多个配置主表及关联的所有明细表数据")
    @PostMapping("/batchDelete") // 用Post接收ID列表，符合前端传参习惯
    public Result<Void> batchDeleteConfig(@Valid @RequestBody IdsParam idsParam) {
        List<Long> deleteIds = idsParam.getIds();
        log.info("批量删除MQTT配置，IDs：{}", deleteIds);

        // 获取当前操作人ID
        Long operatorId = CurrentUserHandler.getUserId();
        if (CollectionUtils.isEmpty(deleteIds)) {
            return Result.fail(ResultCodeEnum.PARAMS_CHECK_FAIL.getCode(), "请选择要删除的配置");
        }
        return configMqttService.batchDeleteConfig(deleteIds, operatorId);
    }

}