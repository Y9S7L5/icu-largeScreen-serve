package com.jiangbei.icu.board.config;

import com.mongodb.ConnectionString;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 双 MongoDB 数据源装配（不使用 spring.data.mongodb 自动配置）。
 */
@Configuration
public class MongoConfig {

    @Bean(destroyMethod = "close")
    public MongoClient smartcareMongoClient(SmartcareMongoProperties properties) {
        return MongoClients.create(new ConnectionString(properties.getUri()));
    }

    @Bean(destroyMethod = "close")
    public MongoClient datacenterMongoClient(DatacenterMongoProperties properties) {
        return MongoClients.create(new ConnectionString(properties.getUri()));
    }

    /** 从 uri 中解析默认数据库名（uri 必须携带库名，如 .../SmartCare） */
    public static String databaseOf(String uri) {
        String db = new ConnectionString(uri).getDatabase();
        if (db == null || db.isEmpty()) {
            throw new IllegalStateException("MongoDB uri 缺少数据库名: " + uri);
        }
        return db;
    }
}
