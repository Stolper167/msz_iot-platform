package com.moonsail.mqtt.mapper;

import com.moonsail.mqtt.entity.ConfigMqttDetailEntity;
import com.moonsail.mqtt.vo.ConfigMqttDetailVO;
import com.moonsail.orm.mapper.BaseMapperPlus;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Delete;

import java.util.List;

/**
 * MQTT配置明细表Mapper
 */
@Mapper
public interface ConfigMqttDetailMapper extends BaseMapperPlus<ConfigMqttDetailEntity, ConfigMqttDetailVO> {

    /**
     * 根据配置ID查询未删除的明细VO列表（直接返回VO，无需手动转换）
     */
    @Select("SELECT * FROM config_mqtt_detail WHERE config_id = #{configId} AND is_deleted = 0 ORDER BY id")
    List<ConfigMqttDetailVO> selectVoByConfigId(Long configId);

    /**
     * 批量查询明细VO列表（解决N+1查询问题）
     */
    @Select("<script>" +
            "SELECT * FROM config_mqtt_detail WHERE config_id IN " +
            "<foreach collection='configIds' item='id' open='(' separator=',' close=')'>#{id}</foreach> " +
            "AND is_deleted = 0 ORDER BY id" +
            "</script>")
    List<ConfigMqttDetailVO> selectVoBatchByConfigIds(@Param("configIds") List<Long> configIds);

    /**
     * 物理删除指定配置ID的所有明细记录
     */
    @Delete("DELETE FROM config_mqtt_detail WHERE config_id = #{configId}")
    int physicalDeleteByConfigId(@Param("configId") Long configId);

    /**
     * 批量插入明细（保留原有批量插入逻辑）
     */
    @Insert({"<script>",
            "INSERT INTO config_mqtt_detail (",
            "id, config_id, param_key, param_desc, param_type, normalize_key, ",
            "is_deleted, create_by, create_time, update_by, update_time",
            ")",
            "VALUES ",
            "<foreach collection='list' item='item' separator=','>",
            "(",
            "#{item.id,jdbcType=BIGINT}, #{item.configId,jdbcType=BIGINT}, #{item.paramKey,jdbcType=VARCHAR}, ",
            "#{item.paramDesc,jdbcType=VARCHAR}, #{item.paramType,jdbcType=VARCHAR}, #{item.normalizeKey,jdbcType=VARCHAR}, ",
            "#{item.isDeleted,jdbcType=TINYINT}, #{item.createBy,jdbcType=BIGINT}, #{item.createTime,jdbcType=TIMESTAMP}, ",
            "#{item.updateBy,jdbcType=BIGINT}, #{item.updateTime,jdbcType=TIMESTAMP}",
            ")",
            "</foreach>",
            "</script>"})
    int batchInsert(@Param("list") List<ConfigMqttDetailEntity> detailList);
}