package com.jiangbei.icu.board;

import com.jiangbei.icu.board.config.DatacenterMongoProperties;
import com.jiangbei.icu.board.config.MongoConfig;
import com.jiangbei.icu.board.config.SmartcareMongoProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

/**
 * 重症医学科护理工作一览表（大屏）服务。
 *
 * <p>双 MongoDB 数据源采用原生 mongo 驱动手动装配，不依赖 spring.data.mongodb 自动配置。
 */
@SpringBootApplication
@EnableConfigurationProperties({
        SmartcareMongoProperties.class,
        DatacenterMongoProperties.class,
        com.jiangbei.icu.board.config.BoardProperties.class
})
public class NurseBoardApplication {

    public static void main(String[] args) {
        SpringApplication.run(NurseBoardApplication.class, args);
    }
}
