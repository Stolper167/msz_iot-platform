package com.moonsail.collect.mapper.provider;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * @program: iot-platform
 * @description: 宽表动态sql
 * @author: 席璐伟
 * @create: 2025-11-20 14:25
 **/
public class WideSqlProvider {
    public String insertDynamic(Map<String, Object> params) {
        List<String> cols = (List<String>) params.get("columns");
        StringBuilder sql = new StringBuilder("insert into ")
                .append(params.get("tableName")).append(" (")
                .append(String.join(",", cols)).append(") values (")
                .append(cols.stream()
                        .map(c -> "#{data." + c + "}")
                        .collect(Collectors.joining(",")))
                .append(")");
        return sql.toString();
    }

}
