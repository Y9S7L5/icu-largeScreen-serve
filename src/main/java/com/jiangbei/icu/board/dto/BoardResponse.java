package com.jiangbei.icu.board.dto;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 护理工作一览表聚合结果。
 */
public class BoardResponse {

    /** 日期 yyyy-MM-dd */
    private String date;
    /** 中文日期 2026年12月14日 */
    private String dateText;
    /** 星期一 */
    private String weekday;
    /** 数据生成时间 HH:mm:ss（东八区） */
    private String generatedAt;

    private int total;

    private int admissionCount;
    private List<String> admissionBeds = new ArrayList<>();
    private int dischargeCount;
    private List<String> dischargeBeds = new ArrayList<>();
    private int transferCount;
    private List<String> transferBeds = new ArrayList<>();

    private List<String> fallRiskBeds = new ArrayList<>();
    private List<String> pressureRiskBeds = new ArrayList<>();
    private List<String> tubeSlipRiskBeds = new ArrayList<>();

    private List<NurseGroup> nurseGroups = new ArrayList<>();

    private int level1Count;
    private List<String> level1Beds = new ArrayList<>();
    private int criticalCount;
    private List<String> criticalBeds = new ArrayList<>();
    private int severeCount;
    private List<String> severeBeds = new ArrayList<>();
    private List<String> ecgBeds = new ArrayList<>();

    /** 管道：按床分组 */
    private List<TubeGroup> tubes = new ArrayList<>();

    /** 血糖监测：频次 -> 床号列表（保持固定频次顺序） */
    private Map<String, List<String>> bloodSugar = new LinkedHashMap<>();

    private List<String> ioBeds = new ArrayList<>();
    private List<String> mdrBeds = new ArrayList<>();

    /** 手工录入部分 */
    private ManualData manual = new ManualData();

    /** 夜间模式时间段（yml board.night-start / night-end，HH:mm） */
    private String nightStart;
    private String nightEnd;

    /** 服务器当前时间（epoch ms），前端据此校正本机时钟偏差 */
    private long serverTimeMs;
    /** 服务器判定的当前自动模式：night / day */
    private String mode;
    /** 下一个模式切换点（epoch ms，服务器时间） */
    private long nextSwitchMs;
    /** 下一个自动刷新点（epoch ms，服务器时间，3 分钟对齐） */
    private long nextRefreshMs;
    /** 下一个自动刷新点展示文本 HH:mm:ss（服务器时区） */
    private String nextRefreshAt;

    public long getServerTimeMs() {
        return serverTimeMs;
    }

    public void setServerTimeMs(long serverTimeMs) {
        this.serverTimeMs = serverTimeMs;
    }

    public String getMode() {
        return mode;
    }

    public void setMode(String mode) {
        this.mode = mode;
    }

    public long getNextSwitchMs() {
        return nextSwitchMs;
    }

    public void setNextSwitchMs(long nextSwitchMs) {
        this.nextSwitchMs = nextSwitchMs;
    }

    public long getNextRefreshMs() {
        return nextRefreshMs;
    }

    public void setNextRefreshMs(long nextRefreshMs) {
        this.nextRefreshMs = nextRefreshMs;
    }

    public String getNextRefreshAt() {
        return nextRefreshAt;
    }

    public void setNextRefreshAt(String nextRefreshAt) {
        this.nextRefreshAt = nextRefreshAt;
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

    public String getDate() {
        return date;
    }

    public void setDate(String date) {
        this.date = date;
    }

    public String getDateText() {
        return dateText;
    }

    public void setDateText(String dateText) {
        this.dateText = dateText;
    }

    public String getWeekday() {
        return weekday;
    }

    public void setWeekday(String weekday) {
        this.weekday = weekday;
    }

    public String getGeneratedAt() {
        return generatedAt;
    }

    public void setGeneratedAt(String generatedAt) {
        this.generatedAt = generatedAt;
    }

    public int getTotal() {
        return total;
    }

    public void setTotal(int total) {
        this.total = total;
    }

    public int getAdmissionCount() {
        return admissionCount;
    }

    public void setAdmissionCount(int admissionCount) {
        this.admissionCount = admissionCount;
    }

    public List<String> getAdmissionBeds() {
        return admissionBeds;
    }

    public void setAdmissionBeds(List<String> admissionBeds) {
        this.admissionBeds = admissionBeds;
    }

    public int getDischargeCount() {
        return dischargeCount;
    }

    public void setDischargeCount(int dischargeCount) {
        this.dischargeCount = dischargeCount;
    }

    public List<String> getDischargeBeds() {
        return dischargeBeds;
    }

    public void setDischargeBeds(List<String> dischargeBeds) {
        this.dischargeBeds = dischargeBeds;
    }

    public int getTransferCount() {
        return transferCount;
    }

    public void setTransferCount(int transferCount) {
        this.transferCount = transferCount;
    }

    public List<String> getTransferBeds() {
        return transferBeds;
    }

    public void setTransferBeds(List<String> transferBeds) {
        this.transferBeds = transferBeds;
    }

    public List<String> getFallRiskBeds() {
        return fallRiskBeds;
    }

    public void setFallRiskBeds(List<String> fallRiskBeds) {
        this.fallRiskBeds = fallRiskBeds;
    }

    public List<String> getPressureRiskBeds() {
        return pressureRiskBeds;
    }

    public void setPressureRiskBeds(List<String> pressureRiskBeds) {
        this.pressureRiskBeds = pressureRiskBeds;
    }

    public List<String> getTubeSlipRiskBeds() {
        return tubeSlipRiskBeds;
    }

    public void setTubeSlipRiskBeds(List<String> tubeSlipRiskBeds) {
        this.tubeSlipRiskBeds = tubeSlipRiskBeds;
    }

    public List<NurseGroup> getNurseGroups() {
        return nurseGroups;
    }

    public void setNurseGroups(List<NurseGroup> nurseGroups) {
        this.nurseGroups = nurseGroups;
    }

    public int getLevel1Count() {
        return level1Count;
    }

    public void setLevel1Count(int level1Count) {
        this.level1Count = level1Count;
    }

    public List<String> getLevel1Beds() {
        return level1Beds;
    }

    public void setLevel1Beds(List<String> level1Beds) {
        this.level1Beds = level1Beds;
    }

    public int getCriticalCount() {
        return criticalCount;
    }

    public void setCriticalCount(int criticalCount) {
        this.criticalCount = criticalCount;
    }

    public List<String> getCriticalBeds() {
        return criticalBeds;
    }

    public void setCriticalBeds(List<String> criticalBeds) {
        this.criticalBeds = criticalBeds;
    }

    public int getSevereCount() {
        return severeCount;
    }

    public void setSevereCount(int severeCount) {
        this.severeCount = severeCount;
    }

    public List<String> getSevereBeds() {
        return severeBeds;
    }

    public void setSevereBeds(List<String> severeBeds) {
        this.severeBeds = severeBeds;
    }

    public List<String> getEcgBeds() {
        return ecgBeds;
    }

    public void setEcgBeds(List<String> ecgBeds) {
        this.ecgBeds = ecgBeds;
    }

    public List<TubeGroup> getTubes() {
        return tubes;
    }

    public void setTubes(List<TubeGroup> tubes) {
        this.tubes = tubes;
    }

    public Map<String, List<String>> getBloodSugar() {
        return bloodSugar;
    }

    public void setBloodSugar(Map<String, List<String>> bloodSugar) {
        this.bloodSugar = bloodSugar;
    }

    public List<String> getIoBeds() {
        return ioBeds;
    }

    public void setIoBeds(List<String> ioBeds) {
        this.ioBeds = ioBeds;
    }

    public List<String> getMdrBeds() {
        return mdrBeds;
    }

    public void setMdrBeds(List<String> mdrBeds) {
        this.mdrBeds = mdrBeds;
    }

    public ManualData getManual() {
        return manual;
    }

    public void setManual(ManualData manual) {
        this.manual = manual;
    }

    /** 责责护士分管床位 */
    public static class NurseGroup {
        private String nurse;
        private List<String> beds = new ArrayList<>();

        public NurseGroup() {
        }

        public NurseGroup(String nurse, List<String> beds) {
            this.nurse = nurse;
            this.beds = beds;
        }

        public String getNurse() {
            return nurse;
        }

        public void setNurse(String nurse) {
            this.nurse = nurse;
        }

        public List<String> getBeds() {
            return beds;
        }

        public void setBeds(List<String> beds) {
            this.beds = beds;
        }
    }

    /** 一个床位的管道集合 */
    public static class TubeGroup {
        private String bed;
        private List<TubeLine> items = new ArrayList<>();

        public TubeGroup() {
        }

        public TubeGroup(String bed, List<TubeLine> items) {
            this.bed = bed;
            this.items = items;
        }

        public String getBed() {
            return bed;
        }

        public void setBed(String bed) {
            this.bed = bed;
        }

        public List<TubeLine> getItems() {
            return items;
        }

        public void setItems(List<TubeLine> items) {
            this.items = items;
        }
    }

    /** 单条管道：类型 + 有效期 */
    public static class TubeLine {
        private String type;
        /** 有效期 MM-dd，无值时为空 */
        private String expiry;
        /** validDate 为空值 → 前端红色提示“有效期 未填” */
        private boolean noExpiry;
        /** validDate 填写为“无” → 前端正常蓝色显示“有效期 无”（不标红） */
        private boolean markedNone;
        /** 有效期刚好是今天（东八区），前端标红 */
        private boolean expiringToday;

        public TubeLine() {
        }

        public TubeLine(String type, String expiry, boolean noExpiry, boolean markedNone, boolean expiringToday) {
            this.type = type;
            this.expiry = expiry;
            this.noExpiry = noExpiry;
            this.markedNone = markedNone;
            this.expiringToday = expiringToday;
        }

        public String getType() {
            return type;
        }

        public void setType(String type) {
            this.type = type;
        }

        public String getExpiry() {
            return expiry;
        }

        public void setExpiry(String expiry) {
            this.expiry = expiry;
        }

        public boolean isNoExpiry() {
            return noExpiry;
        }

        public void setNoExpiry(boolean noExpiry) {
            this.noExpiry = noExpiry;
        }

        public boolean isMarkedNone() {
            return markedNone;
        }

        public void setMarkedNone(boolean markedNone) {
            this.markedNone = markedNone;
        }

        public boolean isExpiringToday() {
            return expiringToday;
        }

        public void setExpiringToday(boolean expiringToday) {
            this.expiringToday = expiringToday;
        }
    }
}
