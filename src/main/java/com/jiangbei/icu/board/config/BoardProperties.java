package com.jiangbei.icu.board.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 看板业务配置（yml 前缀 board）。
 */
@ConfigurationProperties(prefix = "board")
public class BoardProperties {

    /** SmartCare 缺少 customScoreRecord 集合时回退的数据库名，空表示不回退 */
    private String scoreFallbackDb = "SmartCareJB";

    /** 手工录入数据持久化文件 */
    private String manualFile = "./data/board-manual.json";

    /** 时区，固定东八区 */
    private String zoneId = "Asia/Shanghai";

    /** 夜间模式开始时间 HH:mm（默认 21:00） */
    private String nightStart = "21:00";

    /** 夜间模式结束时间 HH:mm（默认 06:00，次日凌晨），支持跨零点 */
    private String nightEnd = "06:00";

    public String getScoreFallbackDb() {
        return scoreFallbackDb;
    }

    public void setScoreFallbackDb(String scoreFallbackDb) {
        this.scoreFallbackDb = scoreFallbackDb;
    }

    public String getManualFile() {
        return manualFile;
    }

    public void setManualFile(String manualFile) {
        this.manualFile = manualFile;
    }

    public String getZoneId() {
        return zoneId;
    }

    public void setZoneId(String zoneId) {
        this.zoneId = zoneId;
    }

    public String getNightStart() {
        return nightStart;
    }

    public void setNightStart(String nightStart) {
        this.nightStart = nightStart;
    }

    public String getNightEnd() {
        return nightEnd;
    }

    public void setNightEnd(String nightEnd) {
        this.nightEnd = nightEnd;
    }
}
