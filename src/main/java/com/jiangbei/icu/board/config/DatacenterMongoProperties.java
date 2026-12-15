package com.jiangbei.icu.board.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * DataCenter 数据源配置，对应 yml：data.mongodb.datacenter.uri
 */
@ConfigurationProperties(prefix = "data.mongodb.datacenter")
public class DatacenterMongoProperties {

    private String uri;

    public String getUri() {
        return uri;
    }

    public void setUri(String uri) {
        this.uri = uri;
    }
}
