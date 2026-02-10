package com.moonsail;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.freemarker.FreeMarkerAutoConfiguration;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.transaction.annotation.EnableTransactionManagement;

import java.util.TimeZone;

@SpringBootApplication(exclude = {FreeMarkerAutoConfiguration.class})
@EnableScheduling
@MapperScan("com.moonsail.**.mapper")
@ComponentScan("com.moonsail.**")
@EnableTransactionManagement
public class IotPlatformApplication {

    public static void main(String[] args) {
        // 设置JVM默认时区为东八区（北京时间）
//        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Shanghai"));
        SpringApplication.run(IotPlatformApplication.class, args);
    }

}