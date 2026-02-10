package com.moonsail.collect.node;

import cn.hutool.core.date.DateTime;
import cn.hutool.core.date.DateUtil;
import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import cn.hutool.json.JSONUtil;
import com.moonsail.collect.entity.AcquisitionEntity;
import com.moonsail.collect.node.enums.CollectTimeScopeEnum;
import com.moonsail.core.exception.CustomException;
import com.moonsail.core.exception.ResultCodeEnum;
import com.moonsail.core.utils.StringUtils;
import com.moonsail.collect.dto.WeatherRequestDTO;
import com.moonsail.collect.dto.WeatherResponseDTO;
import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import com.yomahub.liteflow.slot.DefaultContext;
import lombok.extern.slf4j.Slf4j;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 气象数据采集节点
 * 负责调用第三方接口获取气象数据，并将数据转换为宽表格式供存储节点使用
 */
@LiteflowComponent("weatherDataCollectionNode")
@Slf4j
public class WeatherDataCollectionNode extends NodeComponent {

    // 接口地址的上下文键名
    private static final String WEATHER_API_URL_KEY = "weatherApiUrl";

    @Override
    public void process() throws Exception {
        log.info("开始执行气象数据采集任务");

        // 获取上下文
        DefaultContext context = this.getContextBean(DefaultContext.class);
        ConcurrentHashMap<String, Object> dataMap = context.getDataMap();
        log.debug("获取到上下文数据Map，大小: {}", dataMap != null ? dataMap.size() : 0);
        
        List<AcquisitionEntity> acquisitionEntityList = (List<AcquisitionEntity>) dataMap.get("acquisitionEntities");
        log.debug("获取到acquisitionEntities，大小: {}", acquisitionEntityList != null ? acquisitionEntityList.size() : 0);

        // 从acquisitionEntities中提取经纬度信息
        Double lon = null;
        Double lat = null;

        // 遍历acquisitionEntities查找经纬度信息
        if (acquisitionEntityList != null) {
            for (AcquisitionEntity acquisitionEntity : acquisitionEntityList) {
                if ("Lon".equals(acquisitionEntity.getNormalizedKey())) {
                    lon = getDoubleValue(acquisitionEntity.getData());
                    log.debug("提取到经度信息: {}", lon);
                }
                if ("Lat".equals(acquisitionEntity.getNormalizedKey())) {
                    lat = getDoubleValue(acquisitionEntity.getData());
                    log.debug("提取到纬度信息: {}", lat);
                }
            }
        }

        // 检查是否获取到有效的经纬度信息
        if (lon == null || lat == null) {
            log.warn("无法从acquisitionEntities中获取到有效的经纬度信息");
            return;
        }

        try {
            // 获取统一的气象数据（当前时间）
            // WeatherResponseDTO weatherData = getAllWeatherData(lon, lat);
            log.debug("准备获取气象数据，经度: {}, 纬度: {}", lon, lat);
            WeatherResponseDTO weatherData = getAllWeatherData(113.5986328125, 18.97902595325528);

            if (weatherData == null || weatherData.getCode() != 200) {
                log.warn("获取气象数据失败: code={}, msg={}",
                        weatherData != null ? weatherData.getCode() : "N/A",
                        weatherData != null ? weatherData.getMsg() : "Unknown error");
                // 失败时直接跳过，不影响主流程
            } else {
                log.info("成功获取气象数据: {}", weatherData);

                // 转换数据为宽表格式
                Map<String, Object> convertedResult = convertWeatherDataToWideFormat(weatherData);
                log.debug("转换后的气象数据字段数量: {}", convertedResult.size());

                // 如果上下文中已存在convertedResult，则在此基础上增加新的气象数据字段
                Map<String, Object> existingResult = context.getData("convertedResult");
                if (existingResult != null) {
                    log.debug("上下文中已存在convertedResult，合并前字段数量: {}", existingResult.size());
                    existingResult.putAll(convertedResult);
                    convertedResult = existingResult;
                    log.debug("合并后字段数量: {}", convertedResult.size());
                }

                // 设置上下文数据供DataStorageNode使用
                context.setData("convertedResult", convertedResult);
                log.debug("已将convertedResult设置到上下文中");
            }
        } catch (Exception e) {
            // 捕获所有异常，确保不影响主流程
            log.error("获取气象数据时发生异常，跳过气象数据处理以避免影响主流程: lon={}, lat={}", lon, lat, e);
        }

        // 封装采集的请求参数
        Map<String, Object> requestData = this.getRequestData();
        log.debug("获取到请求数据: {}", requestData);
        String options = requestData != null && requestData.get("options") != null ? requestData.get("options").toString() : null;

        Long time = 0L;
        String tableName = "";
        
        // 检查options是否为null
        if (options != null) {
            log.debug("处理options参数: {}", options);
            // 遍历CollectTimeScopeEnum找到对应的时间范围
            for (CollectTimeScopeEnum e : CollectTimeScopeEnum.values()) {
                if (e.getOptions().equals(options)) {
                    time = e.getTime();
                    tableName = e.getTableName();
                    log.debug("匹配到时间范围: time={}, tableName={}", time, tableName);
                }
            }
        }

        if (time.equals(0L) || StringUtils.isEmpty(tableName)) {
            log.warn("未匹配到获取的时间范围: time={}, tableName={}", time, tableName);
            throw new CustomException(ResultCodeEnum.UNKNOWN.getCode(), "未匹配到获取的时间范围");
        }
        context.setData("tableName", tableName);
        log.debug("已设置tableName到上下文: {}", tableName);

        log.info("气象数据转换完成，准备存储");
    }

    /**
     * 将气象数据转换为宽表格式
     *
     * @param weatherResponseDTO 气象数据
     * @return 转换后的数据Map
     */
    private Map<String, Object> convertWeatherDataToWideFormat(WeatherResponseDTO weatherResponseDTO) {
        log.debug("开始转换气象数据为宽表格式");
        Map<String, Object> resultMap = new HashMap<>();

        // 提取风速和风向数据
        if (weatherResponseDTO.getData() != null && weatherResponseDTO.getData().getWind() != null) {
            if (weatherResponseDTO.getData().getWind().getSpeed() != null) {
                resultMap.put("weather_windSpeed", weatherResponseDTO.getData().getWind().getSpeed());
                log.debug("提取风速: {}", weatherResponseDTO.getData().getWind().getSpeed());
            }
            if (weatherResponseDTO.getData().getWind().getDirection() != null) {
                resultMap.put("weather_windDirection", weatherResponseDTO.getData().getWind().getDirection());
                log.debug("提取风向: {}", weatherResponseDTO.getData().getWind().getDirection());
            }
        }
        
        // 提取时间信息并设置为时间戳
        if (weatherResponseDTO.getData() != null && weatherResponseDTO.getData().getTime() != null) {
            // 同时设置ts字段用于数据库存储
            String timeStr = weatherResponseDTO.getData().getTime();
            DateTime dateTime = DateUtil.parse(timeStr);
            Timestamp timestamp = new Timestamp(dateTime.getTime());
            resultMap.put("ts", timestamp);
            log.debug("提取时间信息: {}", timeStr);
        }

        // 提取能见度和气压信息
        if (weatherResponseDTO.getData() != null && weatherResponseDTO.getData().getVisibility() != null) {
            if (weatherResponseDTO.getData().getVisibility().getVis() != null) {
                // 能见度  米
                resultMap.put("weather_vis", weatherResponseDTO.getData().getVisibility().getVis());
                log.debug("提取能见度: {}", weatherResponseDTO.getData().getVisibility().getVis());
            }
            if (weatherResponseDTO.getData().getVisibility().getPres() != null) {
                // 气压  百帕（hPa）
                resultMap.put("weather_pres", weatherResponseDTO.getData().getVisibility().getPres());
                log.debug("提取气压: {}", weatherResponseDTO.getData().getVisibility().getPres());
            }
        }

        // 提取温度和湿度信息
        if (weatherResponseDTO.getData() != null && weatherResponseDTO.getData().getRhTmp() != null) {
            if (weatherResponseDTO.getData().getRhTmp().getTmp() != null) {
                // 气温
                resultMap.put("weather_tmp", weatherResponseDTO.getData().getRhTmp().getTmp());
                log.debug("提取气温: {}", weatherResponseDTO.getData().getRhTmp().getTmp());
            }
            if (weatherResponseDTO.getData().getRhTmp().getRh() != null) {
                // 相对湿度
                resultMap.put("weather_rh", weatherResponseDTO.getData().getRhTmp().getRh());
                log.debug("提取相对湿度: {}", weatherResponseDTO.getData().getRhTmp().getRh());
            }
        }

        // 提取浪高信息
        if (weatherResponseDTO.getData() != null && weatherResponseDTO.getData().getWave() != null
                && weatherResponseDTO.getData().getWave().getHeight() != null) {
            resultMap.put("weather_wave", weatherResponseDTO.getData().getWave().getHeight());
            log.debug("提取浪高: {}", weatherResponseDTO.getData().getWave().getHeight());
        }

        // 提取浪涌信息
        if (weatherResponseDTO.getData() != null && weatherResponseDTO.getData().getSwell() != null
                && weatherResponseDTO.getData().getSwell().getHeight() != null) {
            resultMap.put("weather_swell", weatherResponseDTO.getData().getSwell().getHeight());
            log.debug("提取浪涌: {}", weatherResponseDTO.getData().getSwell().getHeight());
        }

        // 提取海流信息
        if (weatherResponseDTO.getData() != null && weatherResponseDTO.getData().getCurrent() != null) {
            if (weatherResponseDTO.getData().getCurrent().getSpeed() != null) {
                resultMap.put("weather_currentSpeed", weatherResponseDTO.getData().getCurrent().getSpeed());
                log.debug("提取海流速度: {}", weatherResponseDTO.getData().getCurrent().getSpeed());
            }
            if (weatherResponseDTO.getData().getCurrent().getDirection() != null) {
                resultMap.put("weather_currentDirection", weatherResponseDTO.getData().getCurrent().getDirection());
                log.debug("提取海流方向: {}", weatherResponseDTO.getData().getCurrent().getDirection());
            }
        }

        // 提取冰龄信息
        if (weatherResponseDTO.getData() != null && weatherResponseDTO.getData().getIceAge() != null 
                && weatherResponseDTO.getData().getIceAge().getAge() != null) {
            resultMap.put("weather_iceAge", weatherResponseDTO.getData().getIceAge().getAge());
            log.debug("提取冰龄: {}", weatherResponseDTO.getData().getIceAge().getAge());
        }

        // 提取冰面积分数信息
        if (weatherResponseDTO.getData() != null && weatherResponseDTO.getData().getIceAreaFraction() != null
                && weatherResponseDTO.getData().getIceAreaFraction().getFraction() != null) {
            resultMap.put("weather_iceAreaFraction", weatherResponseDTO.getData().getIceAreaFraction().getFraction());
            log.debug("提取冰面积分数: {}", weatherResponseDTO.getData().getIceAreaFraction().getFraction());
        }

        // 提取冰厚度信息
        if (weatherResponseDTO.getData() != null && weatherResponseDTO.getData().getIceThickness() != null
                && weatherResponseDTO.getData().getIceThickness().getThickness() != null) {
            resultMap.put("weather_iceThickness", weatherResponseDTO.getData().getIceThickness().getThickness());
            log.debug("提取冰厚度: {}", weatherResponseDTO.getData().getIceThickness().getThickness());
        }

        // 提取冰速度信息
        if (weatherResponseDTO.getData() != null && weatherResponseDTO.getData().getIceVelocity() != null) {
            if (weatherResponseDTO.getData().getIceVelocity().getSpeed() != null) {
                resultMap.put("weather_iceVelocitySpeed", weatherResponseDTO.getData().getIceVelocity().getSpeed());
                log.debug("提取冰速度: {}", weatherResponseDTO.getData().getIceVelocity().getSpeed());
            }
            if (weatherResponseDTO.getData().getIceVelocity().getDirection() != null) {
                resultMap.put("weather_iceVelocityDirection", weatherResponseDTO.getData().getIceVelocity().getDirection());
                log.debug("提取冰方向: {}", weatherResponseDTO.getData().getIceVelocity().getDirection());
            }
        }

        log.debug("气象数据转换完成，共转换 {} 个字段", resultMap.size());
        return resultMap;
    }

    /**
     * 获取指定位置和时间的气象数据（统一接口）
     *
     * @param lon 经度
     * @param lat 纬度
     * @param time 时间
     * @return 气象数据响应
     */
    private WeatherResponseDTO getWeatherData(double lon, double lat, String time) {
        log.debug("开始获取气象数据: lon={}, lat={}, time={}", lon, lat, time);
        // 构造请求体
        WeatherRequestDTO requestDTO = new WeatherRequestDTO();
        requestDTO.setLon(lon);
        requestDTO.setLat(lat);
        requestDTO.setTime(time);
        log.debug("构造请求DTO完成: {}", requestDTO);

        // 将请求体转换为JSON字符串
        String requestBody = JSONUtil.toJsonStr(requestDTO);
        log.debug("请求体JSON: {}", requestBody);

        // 从上下文获取接口地址
        DefaultContext context = this.getContextBean(DefaultContext.class);
        String apiUrl = (String) context.getData(WEATHER_API_URL_KEY);
        
        if (StringUtils.isEmpty(apiUrl)) {
            apiUrl = "http://47.115.47.184:8098/weather/point/all-data"; // 默认地址
            log.warn("未配置气象数据接口地址，使用默认地址: {}", apiUrl);
        }
        
        log.info("开始请求气象数据服务: url={}, lon={}, lat={}, time={}", apiUrl, lon, lat, time);
        
        // 使用Hutool发送POST请求到统一气象数据接口
        HttpResponse response = HttpRequest.post(apiUrl)
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .body(requestBody)
                .timeout(30000) // 设置超时时间30秒
                .execute();

        // 解析响应
        String responseBody = response.body();
        log.debug("气象数据服务响应状态码: {}, 响应体长度: {}", response.getStatus(), responseBody != null ? responseBody.length() : 0);
        return JSONUtil.toBean(responseBody, WeatherResponseDTO.class);
    }

    /**
     * 获取指定位置当前时间的气象数据（统一接口）
     *
     * @param lon 经度
     * @param lat 纬度
     * @return 气象数据响应
     */
    private WeatherResponseDTO getAllWeatherData(double lon, double lat) {
        log.debug("获取指定位置当前时间的气象数据: lon={}, lat={}", lon, lat);
        // 使用当前时间作为默认时间参数，精确到秒
        String currentTime = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        log.debug("生成当前时间参数: {}", currentTime);
        return getWeatherData(lon, lat, currentTime);
    }

    /**
     * 安全地将对象转换为Double类型
     *
     * @param value 值对象
     * @return Double值，如果value为null则返回null，解析失败也返回null
     */
    private Double getDoubleValue(Object value) {
        log.debug("转换值为Double类型: {}", value);
        if (value == null) {
            log.debug("值为null，返回null");
            return null;
        }
        if (value instanceof Double) {
            log.debug("值已为Double类型: {}", value);
            return (Double) value;
        }
        if (value instanceof Number) {
            double result = ((Number) value).doubleValue();
            log.debug("值为Number类型，转换为Double: {}", result);
            return result;
        }
        try {
            Double result = Double.parseDouble(value.toString());
            log.debug("值转换为Double成功: {}", result);
            return result;
        } catch (NumberFormatException e) {
            log.warn("无法将经纬度值转换为Double类型: {}", value);
            return null;
        }
    }
}