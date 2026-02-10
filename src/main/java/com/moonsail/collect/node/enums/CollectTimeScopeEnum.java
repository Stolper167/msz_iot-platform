package com.moonsail.collect.node.enums;

/**
 * @program: iot-platform
 * @description: 采集时间范围
 * @author: 席璐伟
 * @create: 2025-10-16 15:13
 **/
public enum CollectTimeScopeEnum {

    ONE_MINUTE("1min", 1l),
    FIVE_MINUTE("5min", 5l),
    ONE_HOUR("1h", 60l);


    final String options;// 选项
    final Long time;// 时间(分钟)
    final String tableName;// 表名

    CollectTimeScopeEnum(String options, Long time) {
        this.options = options;
        this.time = time;
        this.tableName = "wide_" + options;
    }


    public String getOptions() {
        return options;
    }

    public Long getTime() {
        return time;
    }

    public String getTableName() {
        return tableName;
    }




}
