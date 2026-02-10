package com.moonsail.mqtt.service;

import com.alibaba.fastjson.JSONObject;
import com.baomidou.dynamic.datasource.annotation.DS;
import com.moonsail.collect.mapper.CollectDataMapper;
import com.moonsail.collect.entity.CollectData;
import com.moonsail.core.exception.CustomException;
import com.moonsail.core.exception.ResultCodeEnum;
import com.moonsail.mqtt.vo.ConfigMqttDetailVO;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.sql.Timestamp;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * TDengine时序数据库服务类
 *
 * 负责处理MQTT消息数据的存储和查询操作，将数据按照设备和传感器维度存储到TDengine中，
 * 通过超级表写入数据并自动创建子表的方式实现高效的数据写入和查询
 */
@Slf4j
@Service
public class TDengineDataService {

    @Resource
    private CollectDataMapper collectDataMapper;

    /**
     * 将MQTT消息数据保存到TDengine时序数据库
     *
     * 该方法会根据配置的字段定义，将JSON格式的MQTT消息解析并存储到TDengine中。
     * 存储过程包括：
     * 1. 解析设备ID
     * 2. 遍历字段定义，对每个字段进行处理
     * 3. 通过超级表插入数据并自动创建子表
     * 4. 插入数据
     *
     * @param configId 配置ID，用于日志记录和错误追踪
     * @param topic MQTT主题
     * @param jsonPayload JSON格式的MQTT消息体
     * @param fieldDefinitions 字段定义列表
     */
    @Transactional(rollbackFor = Exception.class)
    @DS("tdengine")
    public void saveDataToTDengine(Long configId, String topic, JSONObject jsonPayload, List<ConfigMqttDetailVO> fieldDefinitions) {
        // 检查字段定义是否为空
        if (fieldDefinitions.isEmpty()) {
            log.warn("字段定义为空，跳过存储（configId：{}）", configId);
            return;
        }

        // 检查是否有重复的paramKey
        Set<String> paramKeys = new HashSet<>();
        for (ConfigMqttDetailVO detail : fieldDefinitions) {
            if (paramKeys.contains(detail.getParamKey())) {
                log.warn("发现重复的paramKey配置，configId: {}, 重复的paramKey: {}", configId, detail.getParamKey());
            }
            paramKeys.add(detail.getParamKey());
        }

        // ※ 设备编码（deviceCode)
        String deviceCode = null;
        boolean hasDeviceCode = false;
        // 尝试从两个可能的字段获取设备编码
        String[] deviceCodeFields = {"deviceCode", "device_code"};
        for (String field : deviceCodeFields) {
            String code = jsonPayload.getString(field);
            if (code != null && !code.trim().isEmpty()) {
                deviceCode = code.trim();
                hasDeviceCode = true;
                log.debug("使用{}字段获取设备编码: {}", field, deviceCode);
                break;
            }
        }
        if (!hasDeviceCode) {
            deviceCode = "";
            log.debug("消息无有效deviceCode（configId：{}）", configId);
        }

        try {
            // 遍历字段定义，处理每个字段
            for (ConfigMqttDetailVO detail : fieldDefinitions) {
                String paramKey = detail.getParamKey();
                // 检查消息中是否包含该字段
                if (!jsonPayload.containsKey(paramKey) || jsonPayload.get(paramKey) == null) {
                    log.debug("字段{}在消息中不存在或值为空，跳过（configId：{}）", paramKey, configId);
                    continue;
                }

                // 1. 类型转换 + 处理空值和长度
                Object rawValue = jsonPayload.get(paramKey);
                Object convertedValue = convertValue(rawValue, detail.getParamType());
                if (convertedValue == null) {
                    log.warn("字段{}值转换失败，跳过（configId：{}，原始值：{}）", paramKey, configId, rawValue);
                    continue;
                }
                String tempDataValue = String.valueOf(convertedValue);
                // 空值填充
                if (tempDataValue.trim().isEmpty()) {
                    tempDataValue = "0";
                    log.debug("字段{}转换后为空，填充为：{}（configId：{}）", paramKey, tempDataValue, configId);
                }
                // 长度截断（避免SQL过长或字段限制）
                if (tempDataValue.length() > 1024) {
                    tempDataValue = tempDataValue.substring(0, 1024);
                    log.debug("字段{}值过长，截断为1024字符（configId：{}）", paramKey, configId);
                }
                // 关键：转义单引号（避免SQL语法错误，如数据中包含'）
                String escapedDataValue = tempDataValue.replace("'", "''");

                // normalized_key 应该使用 normalize_key（标准化键），如果为空则使用 param_key
                String normalizedKey = StringUtils.hasText(detail.getNormalizeKey()) ? detail.getNormalizeKey() : paramKey;
                int normalizedKeyMaxLen = Math.min(normalizedKey.length(), 64);
                String tagNormalizedKey = normalizedKey.substring(0, normalizedKeyMaxLen).replace("'", "''");
                log.debug("处理标准化键标签：原始值='{}', 处理后='{}'", normalizedKey, tagNormalizedKey);

                // 2. ※ 构建子表名
                String subTableName = buildSubTableName(hasDeviceCode, deviceCode, tagNormalizedKey);
                
                // 3. 处理标签值（避免越界 + 转义单引号）
                // 设备Code处理（最大长度64）
                String tagDeviceCode = "";
                if (hasDeviceCode && deviceCode != null) {
                    int deviceCodeMaxLen = Math.min(deviceCode.length(), 64);
                    tagDeviceCode = deviceCode.substring(0, deviceCodeMaxLen).replace("'", "''");
                }
                log.debug("处理设备Code标签：原始值='{}', 处理后='{}'", deviceCode != null ? deviceCode : "", tagDeviceCode);

                // sensor_code处理：如果MQTT消息中包含sensorCode字段，则使用该值，否则为空
                String sensorCode = jsonPayload.getString("sensorCode");
                String tagSensorCode = "";
                if (StringUtils.hasText(sensorCode)) {
                    int sensorCodeMaxLen = Math.min(sensorCode.length(), 64);
                    tagSensorCode = sensorCode.substring(0, sensorCodeMaxLen).replace("'", "''");
                    log.debug("处理传感器编码标签：原始值='{}', 处理后='{}'", sensorCode, tagSensorCode);
                } else {
                    log.debug("MQTT消息中未包含sensorCode字段，传感器编码标签将为空");
                }

                // 字段说明处理（最大长度255）
                String paramDesc = StringUtils.hasText(detail.getParamDesc()) ? detail.getParamDesc() : "";
                int paramDescMaxLen = Math.min(paramDesc.length(), 255);
                String tagKeyDesc = paramDesc.substring(0, paramDescMaxLen).replace("'", "''");
                log.debug("处理字段说明标签：原始值='{}', 处理后='{}'", paramDesc, tagKeyDesc);

                // 字段类型处理（最大长度20）
                String paramType = StringUtils.hasText(detail.getParamType()) ? detail.getParamType() : "string";
                int paramTypeMaxLen = Math.min(paramType.length(), 20);
                String keyType = paramType.substring(0, paramTypeMaxLen).replace("'", "''");
                log.debug("处理字段类型标签：原始值='{}', 处理后='{}'", paramType, keyType);

                // 4. 执行插入SQL到超级表，自动创建子表
                log.debug("准备执行插入SQL（configId：{}，子表：{}）", configId, subTableName);
                // 使用显式时区的时间戳，避免时区转换问题
                ZonedDateTime now = ZonedDateTime.now(ZoneId.of("Asia/Shanghai"));
                Timestamp currentTimestamp = Timestamp.from(now.toInstant());
                // 通过超级表插入数据并自动创建子表
                collectDataMapper.insertSubTableWithLowercaseName(subTableName, currentTimestamp, escapedDataValue, tagNormalizedKey, tagDeviceCode, tagSensorCode, tagKeyDesc, keyType);
                log.debug("插入SQL执行完成（configId：{}，子表：{}）", configId, subTableName);

                log.debug("字段处理完成（子表：{}，数据：{}）", subTableName, tempDataValue);
            }

        } catch (Exception e) {
            log.error("TDengine存储失败（configId：{}，设备ID：{}）", configId, deviceCode, e);
            throw new CustomException(ResultCodeEnum.UNKNOWN.getCode(), "TDengine存储失败", e);
        }
    }

    /**
     * 构建TDengine子表名
     * 
     * @param hasDeviceCode 是否有设备编码
     * @param deviceCode 设备编码
     * @param tagNormalizedKey 标准化键标签
     * @return 处理后的子表名
     */
    private String buildSubTableName(boolean hasDeviceCode, String deviceCode, String tagNormalizedKey) {
        // 构建子表名
        String subTableName;
        if (hasDeviceCode) {
            // 有设备Code时，使用设备Code+参数键作为表名
            subTableName = deviceCode + "_" + tagNormalizedKey;
        } else {
            // 没有设备Code时，直接使用参数键作为表名
            subTableName = tagNormalizedKey;
        }
        
        // 记录原始表名
        String originalSubTableName = subTableName;
        
        // 确保表名是小写的
        subTableName = subTableName.toLowerCase();
        if (!originalSubTableName.equals(subTableName)) {
            log.debug("子表名已转换为小写：'{}' -> '{}'", originalSubTableName, subTableName);
        }
        
        // 确保表名符合TDengine命名规范（只包含字母、数字和下划线）
        subTableName = subTableName.replaceAll("[^a-zA-Z0-9_]", "_");
        
        // 确保表名不超过192个字符
        if (subTableName.length() > 192) {
            subTableName = subTableName.substring(0, 192);
        }
        
        // 确保表名不以数字开头
        if (!subTableName.isEmpty() && Character.isDigit(subTableName.charAt(0))) {
            subTableName = "t_" + subTableName;
            // 重新检查长度
            if (subTableName.length() > 192) {
                subTableName = subTableName.substring(0, 192);
            }
        }
        
        // 确保表名不以下划线开头
        if (subTableName.startsWith("_")) {
            subTableName = "t" + subTableName;
            // 重新检查长度
            if (subTableName.length() > 192) {
                subTableName = subTableName.substring(0, 192);
            }
        }
        
        log.debug("最终子表名：'{}'", subTableName);
        return subTableName;
    }

    /**
     * 查询TDengine中的时序数据
     *
     * @param deviceCode 设备编码
     * @param sensorCode 传感器编码
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @return 查询结果列表
     */
    @DS("tdengine")
    public List<Map<String, Object>> queryTDengineData(String deviceCode, String sensorCode, Long startTime, Long endTime) {
        try {
            // 构建子表名并进行规范化处理
            String subTableName = (deviceCode + "_" + sensorCode).replaceAll("[^a-zA-Z0-9_]", "_");
            if (subTableName.length() > 192) {
                subTableName = subTableName.substring(0, 192);
            }

            // 使用MyBatis注解方式执行查询
            List<CollectData> dataList = collectDataMapper.queryTDengineData(
                    subTableName,
                    new Timestamp(startTime),
                    new Timestamp(endTime)
            );

            // 处理查询结果
            List<Map<String, Object>> result = new java.util.ArrayList<>();
            for (CollectData data : dataList) {
                Map<String, Object> row = new HashMap<>(2);
                row.put("ts", data.getTs());
                row.put("data", data.getData());
                result.add(row);
            }

            return result;
        } catch (Exception e) {
            log.error("查询TDengine数据失败", e);
            throw new CustomException(ResultCodeEnum.UNKNOWN.getCode(), "查询TDengine数据失败", e);
        }
    }

    /**
     * 将值转换为指定的数据类型
     *
     * @param value 原始值
     * @param paramType 目标类型
     * @return 转换后的值
     */
    private Object convertValue(Object value, String paramType) {
        // 空值检查
        if (value == null) {
            return null;
        }
        paramType = paramType.toLowerCase();

        try {
            switch (paramType) {
                case "int":
                    return value instanceof Number ? ((Number) value).intValue() : Integer.parseInt(value.toString());
                case "long":
                    return value instanceof Number ? ((Number) value).longValue() : Long.parseLong(value.toString());
                case "float":
                    return value instanceof Number ? ((Number) value).floatValue() : Float.parseFloat(value.toString());
                case "double":
                    return value instanceof Number ? ((Number) value).doubleValue() : Double.parseDouble(value.toString());
                case "boolean":
                    return Boolean.parseBoolean(value.toString()) ? 1 : 0;
                default:
                    return value.toString();
            }
        } catch (Exception e) {
            log.warn("值转换失败，使用原始值（值：{}，类型：{}）", value, paramType);
            return value.toString();
        }
    }

    /**
     * 测试方法：验证子表标签值是否正确设置
     *
     * @param subTableName 子表名
     */
    public void validateSubTableTags(String subTableName) {
        log.info("验证子表标签值：{}", subTableName);
        // 这个方法可以用于手动验证标签是否正确设置
        // 在实际的TDengine客户端中执行：DESCRIBE table_name
    }
}