package com.moonsail.collect.mapper;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.moonsail.collect.entity.AcquisitionEntity;
import com.moonsail.collect.entity.CollectData;
import com.moonsail.orm.mapper.BaseMapperPlus;
import org.apache.ibatis.annotations.*;

import java.sql.Timestamp;
import java.util.List;

/**
 * 采集数据Mapper接口
 * 提供对采集数据表的操作方法，包括查询最新数据、创建表和插入数据等操作
 */
@DS("tdengine")
@Mapper
public interface CollectDataMapper extends BaseMapperPlus<CollectData, CollectData> {

    /**
     * TDengine超级表名（固定值，由运维部署时创建）
     */
    String TDENGINE_STABLE_NAME = "collect_data";

    /**
     * 自定义查询：获取每个 normalized_key 的最新 data
     * 使用TDengine的 last_row 函数，取分组内最后一条 data
     *
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @return 采集数据列表
     */
    @Select("select normalized_key, last_row(data) data from " + TDENGINE_STABLE_NAME + " where ts BETWEEN #{startTime} AND #{endTime} group by normalized_key")
    List<AcquisitionEntity> selectLastDataByKey(@Param("startTime") String startTime, @Param("endTime") String endTime);

    /**
     * 通过超级表插入数据并自动创建子表（确保子表名为小写）
     *
     * @param tbname 子表名
     * @param ts 时间戳
     * @param data 数据值
     * @param normalizedKey 标准化键
     * @param deviceCode 设备Code
     * @param sensorCode 传感器Code
     * @param keyDesc 参数说明
     * @param keyType 参数类型
     */
    default void insertSubTableWithLowercaseName(String tbname,
                                                 Timestamp ts,
                                                 String data,
                                                 String normalizedKey,
                                                 String deviceCode,
                                                 String sensorCode,
                                                 String keyDesc,
                                                 String keyType) {
        insertSubTable(tbname.toLowerCase(), ts, data, normalizedKey, deviceCode, sensorCode, keyDesc, keyType);
    }

    /**
     * 通过超级表插入数据并自动创建子表
     *
     * @param tbname 子表名
     * @param ts 时间戳
     * @param data 数据值
     * @param normalizedKey 标准化键
     * @param deviceCode 设备Code
     * @param sensorCode 传感器Code
     * @param keyDesc 参数说明
     * @param keyType 参数类型
     */
    @Insert("insert into " + TDENGINE_STABLE_NAME + " (tbname,ts, data,normalized_key,device_code, sensor_code,key_desc,key_type) values (#{tbname} ,#{ts},#{data},#{normalizedKey},#{deviceCode},#{sensorCode},#{keyDesc},#{keyType})")
    void insertSubTable(@Param("tbname") String tbname, 
                       @Param("ts") Timestamp ts, 
                       @Param("data") String data, 
                       @Param("normalizedKey") String normalizedKey, 
                       @Param("deviceCode") String deviceCode, 
                       @Param("sensorCode") String sensorCode, 
                       @Param("keyDesc") String keyDesc, 
                       @Param("keyType") String keyType);

    /**
     * 查询TDengine中的时序数据
     *
     * @param subTableName 子表名
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @return 查询结果列表
     */
    @Select("SELECT ts, data FROM ${subTableName} " +
            "WHERE ts BETWEEN #{startTime} AND #{endTime} " +
            "ORDER BY ts DESC")
    List<CollectData> queryTDengineData(
            @Param("subTableName") String subTableName,
            @Param("startTime") Timestamp startTime,
            @Param("endTime") Timestamp endTime);

    /**
     * 查询指定一组 normalized_key 在时间范围内的最大值
     * 使用TDengine的 MAX 函数，取分组内最大值
     *
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @param keyList normalized_key列表
     * @return 采集数据列表
     */
    @Select("<script>" +
            "SELECT normalized_key, MAX(CAST(data AS DOUBLE)) AS data " +
            "FROM " + TDENGINE_STABLE_NAME + " " +
            "WHERE ts BETWEEN #{startTime} AND #{endTime} " +
            "<if test='keyList != null and keyList.size() > 0'>" +
            "  AND normalized_key IN " +
            "  <foreach collection='keyList' item='key' open='(' separator=',' close=')'>" +
            "    #{key}" +
            "  </foreach>" +
            "</if> " +
            "GROUP BY normalized_key" +
            "</script>")
    List<AcquisitionEntity> selectMaxDataByKeys(
            @Param("startTime") String startTime,
            @Param("endTime") String endTime,
            @Param("keyList") List<String> keyList
    );
}