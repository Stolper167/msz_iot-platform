package com.moonsail.collect.dto;

import lombok.Data;

/**
 * 天气数据请求DTO
 */
@Data
public class WeatherRequestDTO {
    /**
     * 经度
     */
    private double lon;
    
    /**
     * 纬度
     */
    private double lat;
    
    /**
     * 时间
     */
    private String time;
}