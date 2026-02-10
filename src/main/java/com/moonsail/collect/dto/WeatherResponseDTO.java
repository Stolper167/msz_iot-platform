package com.moonsail.collect.dto;

import lombok.Data;

/**
 * 天气数据响应DTO
 */
@Data
public class WeatherResponseDTO {
    /**
     * 状态码
     */
    private int code;
    
    /**
     * 消息
     */
    private String msg;
    
    /**
     * 数据
     */
    private WeatherData data;
    
    /**
     * 天气数据
     */
    @Data
    public static class WeatherData {
        /**
         * 时间
         */
        private String time;
        
        /**
         * 位置信息
         */
        private Location location;
        
        /**
         * 风力信息
         */
        private Wind wind;
        
        /**
         * 波浪信息
         */
        private Wave wave;
        
        /**
         * 涌浪信息
         */
        private Swell swell;
        
        /**
         * 海流信息
         */
        private Current current;
        
        /**
         * 能见度信息
         */
        private Visibility visibility;
        
        /**
         * 湿度温度信息
     */
        private RhTmp rhTmp;
        
        /**
         * 冰龄
         */
        private IceAge iceAge;
        
        /**
         * 冰面积分数
         */
        private IceAreaFraction iceAreaFraction;
        
        /**
         * 冰厚度
         */
        private IceThickness iceThickness;
        
        /**
         * 冰速度
         */
        private IceVelocity iceVelocity;
    }
    
    /**
     * 位置信息
     */
    @Data
    public static class Location {
        /**
         * 经度
         */
        private Double lon;
        
        /**
         * 纬度
         */
        private Double lat;
    }
    
    /**
     * 风信息
     */
    @Data
    public static class Wind {
        /**
         * 风速
         */
        private Double speed;
        
        /**
         * 风向
         */
        private Double direction;
    }
    
    /**
     * 波浪信息
     */
    @Data
    public static class Wave {
        /**
         * 高度
         */
        private Double height;
    }
    
    /**
     * 涌浪信息
     */
    @Data
    public static class Swell {
        /**
         * 高度
         */
        private Double height;
    }
    
    /**
     * 能见度信息
     */
    @Data
    public static class Visibility {
        /**
         * 能见度
         */
        private Double vis;
        
        /**
         * 气压
         */
        private Double pres;
    }
    
    /**
     * 湿度温度信息
     */
    @Data
    public static class RhTmp {
        /**
         * 温度
         */
        private Double tmp;
        
        /**
         * 湿度
         */
        private Double rh;
    }
    
    /**
     * 冰龄信息
     */
    @Data
    public static class IceAge {
        /**
         * 年龄
         */
        private Double age;
    }
    
    /**
     * 冰面积分数信息
     */
    @Data
    public static class IceAreaFraction {
        /**
         * 分数
         */
        private Double fraction;
    }
    
    /**
     * 冰厚度信息
     */
    @Data
    public static class IceThickness {
        /**
         * 厚度
         */
        private Double thickness;
    }
    
    /**
     * 冰信息
     */
    @Data
    public static class IceVelocity {
        /**
         * 速度
         */
        private Double speed;
        
        /**
         * 方向
         */
        private Double direction;
    }
    
    /**
     * 海流信息
     */
    @Data
    public static class Current {
        /**
         * 流速
         */
        private Double speed;
        
        /**
         * 流向
         */
        private Double direction;
    }
}