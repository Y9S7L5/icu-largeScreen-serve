package com.jiangbei.icu.board.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * SmartCare 数据源配置，对应 yml：data.mongodb.smartcare.uri
 */
@ConfigurationProperties(prefix = "data.mongodb.smartcare")
public class SmartcareMongoProperties {

    private String uri;

    public String getUri() {
        return uri;
    }

    public void setUri(String uri) {
        this.uri = uri;
    }
}
