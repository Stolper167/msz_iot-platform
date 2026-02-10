package com.moonsail.collect.mapper;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.moonsail.collect.mapper.provider.WideSqlProvider;
import com.moonsail.orm.mapper.BaseMapperPlus;
import org.apache.ibatis.annotations.InsertProvider;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/**
 * @program: iot-platform
 * @description: 宽表mapper
 * @author: 席璐伟
 * @create: 2025-10-15 14:02
 **/
@Mapper
@DS("tdengine")// 切换到 TDengine 数据源
public interface WideMapper extends BaseMapperPlus<Object, Object> {


    /**
     * 插入动态数据
     *
     * @param tableName 表名
     * @param columns   列名
     * @param data      数据
     * @return 影响行数
     */
    @InsertProvider(type = WideSqlProvider.class, method = "insertDynamic")
    int insertDynamic(@Param("tableName") String tableName,
                      @Param("columns") List<String> columns,
                      @Param("data") Map<String, String> data);

}
