package com.jiangbei.icu.board.service;

import com.jiangbei.icu.board.config.BoardProperties;
import com.jiangbei.icu.board.config.DatacenterMongoProperties;
import com.jiangbei.icu.board.config.MongoConfig;
import com.jiangbei.icu.board.config.SmartcareMongoProperties;
import com.jiangbei.icu.board.dto.BoardResponse;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Projections;
import com.mongodb.client.model.Sorts;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.bson.types.ObjectId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * 护理工作一览表数据聚合。
 *
 * <p>时间规则：MongoDB 中时间以 UTC 的 ISODate 保存，业务“当天”按东八区（Asia/Shanghai）计算。</p>
 */
@Service
public class BoardService {

    private static final Logger log = LoggerFactory.getLogger(BoardService.class);

    /** 防跌倒/坠床 评估表 */
    private static final String FORM_FALL = "form_20261124180033_21f8";
    /** 防压力性损伤 评估表 */
    private static final String FORM_PRESSURE = "form_20261125093759_2d43";
    /** 防导管滑脱（非计划拔管）评估表 */
    private static final String FORM_TUBE_SLIP = "form_20261124150745_3d80";

    /** 血糖监测固定展示频次（顺序即展示顺序） */
    private static final List<String> STANDARD_FREQS =
            List.of("Q1H", "Q2H", "Q4H", "Q6H", "Q8H", "Q12H", "QD", "BID", "TID", "QID");

    private static final DateTimeFormatter DATE_TEXT = DateTimeFormatter.ofPattern("yyyy年M月d日");
    private static final DateTimeFormatter DATE_KEY = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter TIME_KEY = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final DateTimeFormatter EXPIRY_FMT = DateTimeFormatter.ofPattern("MM-dd");
    private static final DateTimeFormatter WEEKDAY_FMT = DateTimeFormatter.ofPattern("EEEE", Locale.CHINA);

    private final MongoClient smartcareClient;
    private final MongoClient datacenterClient;
    private final String smartcareDbName;
    private final String datacenterDbName;
    private final BoardProperties properties;
    private final ManualDataService manualDataService;

    public BoardService(MongoClient smartcareMongoClient,
                        MongoClient datacenterMongoClient,
                        SmartcareMongoProperties smartcareProperties,
                        DatacenterMongoProperties datacenterProperties,
                        BoardProperties properties,
                        ManualDataService manualDataService) {
        this.smartcareClient = smartcareMongoClient;
        this.datacenterClient = datacenterMongoClient;
        this.smartcareDbName = MongoConfig.databaseOf(smartcareProperties.getUri());
        this.datacenterDbName = MongoConfig.databaseOf(datacenterProperties.getUri());
        this.properties = properties;
        this.manualDataService = manualDataService;
    }

    public BoardResponse build() {
        ZoneId zone = ZoneId.of(properties.getZoneId());
        LocalDate today = LocalDate.now(zone);
        Instant dayStart = today.atStartOfDay(zone).toInstant();
        Instant dayEnd = today.plusDays(1).atStartOfDay(zone).toInstant();
        Date dayStartDate = Date.from(dayStart);
        Date dayEndDate = Date.from(dayEnd);
        Date now = new Date();

        MongoDatabase sc = smartcareClient.getDatabase(smartcareDbName);
        MongoDatabase dc = datacenterClient.getDatabase(datacenterDbName);

        BoardResponse resp = new BoardResponse();
        resp.setDate(today.format(DATE_KEY));
        resp.setDateText(today.format(DATE_TEXT));
        resp.setWeekday(today.format(WEEKDAY_FMT));
        resp.setGeneratedAt(ZonedDateTime.now(zone).format(TIME_KEY));
        // 夜间模式时间段配置（下发给前端）
        resp.setNightStart(properties.getNightStart());
        resp.setNightEnd(properties.getNightEnd());

        // ===== 服务器时间驱动：展示与判断都不依赖客户端（电视）时钟 =====
        long nowMs = System.currentTimeMillis();
        resp.setServerTimeMs(nowMs);

        // 下一个 3 分钟对齐刷新点（服务器时间）
        long intervalMs = 3 * 60_000L;
        long nextRefreshMs = (nowMs / intervalMs + 1) * intervalMs;
        resp.setNextRefreshMs(nextRefreshMs);
        resp.setNextRefreshAt(ZonedDateTime.ofInstant(Instant.ofEpochMilli(nextRefreshMs), zone)
                .format(TIME_KEY));

        // 服务器时间判定的夜间模式 + 下一个切换点
        int startMin = parseHm(properties.getNightStart(), 21 * 60);
        int endMin = parseHm(properties.getNightEnd(), 6 * 60);
        ZonedDateTime nowZ = ZonedDateTime.ofInstant(Instant.ofEpochMilli(nowMs), zone);
        int curMin = nowZ.getHour() * 60 + nowZ.getMinute();
        boolean night = startMin <= endMin
                ? (curMin >= startMin && curMin < endMin)
                : (curMin >= startMin || curMin < endMin);
        resp.setMode(night ? "night" : "day");
        int targetMin = night ? endMin : startMin;
        LocalDateTime target = LocalDateTime.of(nowZ.toLocalDate(),
                LocalTime.of(targetMin / 60, targetMin % 60));
        if (!target.atZone(zone).toInstant().isAfter(Instant.ofEpochMilli(nowMs))) {
            target = target.plusDays(1);
        }
        resp.setNextSwitchMs(target.atZone(zone).toInstant().toEpochMilli());

        // ---- 床号映射：patient.hisBed -> configBed.showName ----
        Map<String, String> bedMap = loadBedMap(sc);

        // ---- 在科患者 ----
        List<Document> admitted = sc.getCollection("patient")
                .find(Filters.eq("status", "admitted"))
                .into(new ArrayList<>());
        admitted.sort(Comparator.comparing(p -> showBed(p.getString("hisBed"), bedMap), bedComparator()));

        Map<String, Document> admittedByPid = new HashMap<>();
        Map<String, Document> admittedByMrn = new HashMap<>();
        List<String> pids = new ArrayList<>();
        List<String> mrns = new ArrayList<>();
        List<String> allBeds = new ArrayList<>();
        for (Document p : admitted) {
            String pid = pidOf(p);
            admittedByPid.put(pid, p);
            String mrn = p.getString("mrn");
            if (mrn != null && !mrn.isEmpty()) {
                admittedByMrn.put(mrn, p);
                mrns.add(mrn);
            }
            pids.add(pid);
            allBeds.add(showBed(p.getString("hisBed"), bedMap));
        }

        resp.setTotal(admitted.size());
        resp.setIoBeds(allBeds);

        // ---- 今日入科 / 出科 / 转床（东八区当天） ----
        fillInOutTransfer(resp, sc, dayStartDate, dayEndDate, bedMap);

        // ---- 风险评估（高风险） ----
        MongoCollection<Document> scoreColl = scoreCollection(sc);
        resp.setFallRiskBeds(highRiskBeds(scoreColl, pids, FORM_FALL, admittedByPid, bedMap));
        resp.setPressureRiskBeds(highRiskBeds(scoreColl, pids, FORM_PRESSURE, admittedByPid, bedMap));
        resp.setTubeSlipRiskBeds(highRiskBeds(scoreColl, pids, FORM_TUBE_SLIP, admittedByPid, bedMap));

        // ---- 责任护士分管床位 ----
        resp.setNurseGroups(buildNurseGroups(admitted, bedMap));

        // ---- 医嘱（DataCenter.VI_ICU_ZYYZ，按 mrn 匹配在科患者，停止的不展示） ----
        if (!mrns.isEmpty()) {
            List<Document> activeOrders = loadActiveOrders(dc, mrns, now);
            fillOrders(resp, activeOrders, admittedByMrn, bedMap);
        }

        // ---- 管道 ----
        resp.setTubes(buildTubes(sc, pids, admittedByPid, bedMap));

        // ---- 手工录入 ----
        resp.setManual(manualDataService.get());

        return resp;
    }

    // ==================================================================
    // 今日入院 / 出院 / 转床
    // ==================================================================

    private void fillInOutTransfer(BoardResponse resp, MongoDatabase sc,
                                   Date dayStart, Date dayEnd,
                                   Map<String, String> bedMap) {
        MongoCollection<Document> patient = sc.getCollection("patient");

        List<Document> admissions = patient.find(Filters.and(
                        Filters.ne("status", "invalid"),
                        Filters.gte("icuAdmissionTime", dayStart),
                        Filters.lt("icuAdmissionTime", dayEnd)))
                .projection(Projections.include("hisBed"))
                .into(new ArrayList<>());
        resp.setAdmissionCount(admissions.size());
        resp.setAdmissionBeds(sortedBeds(admissions.stream()
                .map(d -> showBed(d.getString("hisBed"), bedMap))
                .collect(Collectors.toList())));

        List<Document> discharges = patient.find(Filters.and(
                        Filters.ne("status", "invalid"),
                        Filters.gte("icuDischargeTime", dayStart),
                        Filters.lt("icuDischargeTime", dayEnd)))
                .projection(Projections.include("hisBed"))
                .into(new ArrayList<>());
        resp.setDischargeCount(discharges.size());
        resp.setDischargeBeds(sortedBeds(discharges.stream()
                .map(d -> showBed(d.getString("hisBed"), bedMap))
                .collect(Collectors.toList())));

        // 转床：patBedHistories 数组中当天有床位变动（排除 invalid）
        List<Document> transferred = patient.find(Filters.and(
                        Filters.ne("status", "invalid"),
                        Filters.elemMatch("patBedHistories",
                                Filters.and(
                                        Filters.gte("time", dayStart),
                                        Filters.lt("time", dayEnd)))))
                .projection(Projections.include("patBedHistories", "hisBed"))
                .into(new ArrayList<>());
        List<String> transferBeds = new ArrayList<>();
        for (Document p : transferred) {
            String newBed = null;
            Date lastTime = null;
            List<?> histories = p.get("patBedHistories") instanceof List
                    ? (List<?>) p.get("patBedHistories") : null;
            // 取当天最后一次变动后的床位
            if (histories != null) {
                for (Object item : histories) {
                    if (!(item instanceof Map)) {
                        continue;
                    }
                    @SuppressWarnings("unchecked")
                    Map<String, Object> h = (Map<String, Object>) item;
                    Object t = h.get("time");
                    if (!(t instanceof Date)) {
                        continue;
                    }
                    Date time = (Date) t;
                    if (!time.before(dayStart) && time.before(dayEnd)) {
                        if (lastTime == null || time.after(lastTime)) {
                            lastTime = time;
                            Object bed = h.get("hisBed");
                            newBed = bed == null ? null : String.valueOf(bed);
                        }
                    }
                }
            }
            if (newBed == null || newBed.isEmpty()) {
                newBed = p.getString("hisBed");
            }
            transferBeds.add(showBed(newBed, bedMap));
        }
        resp.setTransferCount(transferred.size());
        resp.setTransferBeds(sortedBeds(transferBeds));
    }

    // ==================================================================
    // 风险评估：高风险
    // ==================================================================

    /**
     * 在科患者中，按 pid + formCode 取最新一条评估记录，riskLevelName 包含“高风险”的患者床位。
     */
    private List<String> highRiskBeds(MongoCollection<Document> coll, List<String> pids, String formCode,
                                      Map<String, Document> admittedByPid,
                                      Map<String, String> bedMap) {
        if (pids.isEmpty() || coll == null) {
            return new ArrayList<>();
        }
        Map<String, Document> latest = new HashMap<>();
        for (Document d : coll.find(Filters.and(
                        Filters.in("pid", pids),
                        Filters.eq("formCode", formCode),
                        // 排除 valid=false；字段缺失/null 仍算有效
                        Filters.ne("valid", false)))
                .sort(Sorts.descending("time"))
                .into(new ArrayList<>())) {
            String pid = d.getString("pid");
            if (pid != null && !latest.containsKey(pid)) {
                latest.put(pid, d);
            }
        }
        Set<String> beds = new LinkedHashSet<>();
        for (Map.Entry<String, Document> e : latest.entrySet()) {
            Document rec = e.getValue();
            String risk = rec.getString("riskLevelName");
            if (risk != null && risk.contains("高风险")) {
                Document patient = admittedByPid.get(e.getKey());
                if (patient != null) {
                    beds.add(showBed(patient.getString("hisBed"), bedMap));
                }
            }
        }
        return sortedBeds(new ArrayList<>(beds));
    }

    /**
     * 评分集合：优先 SmartCare.customScoreRecord；本地测试库没有该集合时回退到可配置库
     * （本地测试数据在 SmartCareJB，生产 SmartCare 中存在则直接使用）。
     */
    private MongoCollection<Document> scoreCollection(MongoDatabase sc) {
        MongoCollection<Document> coll = sc.getCollection("customScoreRecord");
        if (coll.find().limit(1).first() != null) {
            return coll;
        }
        String fallback = properties.getScoreFallbackDb();
        if (fallback != null && !fallback.trim().isEmpty()) {
            try {
                MongoCollection<Document> fbc = smartcareClient
                        .getDatabase(fallback.trim())
                        .getCollection("customScoreRecord");
                if (fbc.find().limit(1).first() != null) {
                    log.info("customScoreRecord 不在 {}，回退到 {}", sc.getName(), fallback);
                    return fbc;
                }
            } catch (Exception e) {
                log.warn("回退评分库 {} 失败: {}", fallback, e.getMessage());
            }
        }
        return null;
    }

    // ==================================================================
    // 责任护士
    // ==================================================================

    private List<BoardResponse.NurseGroup> buildNurseGroups(List<Document> admitted,
                                                            Map<String, String> bedMap) {
        Map<String, TreeSet<String>> groups = new LinkedHashMap<>();
        for (Document p : admitted) {
            String nurse = p.getString("responsibleNurse");
            if (nurse == null || nurse.trim().isEmpty()) {
                nurse = "未分配";
            }
            groups.computeIfAbsent(nurse, k -> new TreeSet<>(bedComparator()))
                    .add(showBed(p.getString("hisBed"), bedMap));
        }
        List<BoardResponse.NurseGroup> result = new ArrayList<>();
        groups.forEach((nurse, beds) -> result.add(new BoardResponse.NurseGroup(nurse, new ArrayList<>(beds))));
        return result;
    }

    // ==================================================================
    // 医嘱
    // ==================================================================

    /**
     * 在科患者的在用医嘱：stopTime 为空（未停止）或晚于当前时间。
     * 停止后再重新开立会生成新的医嘱记录（无 stopTime），自然重新纳入统计。
     */
    private List<Document> loadActiveOrders(MongoDatabase dc, List<String> mrns, Date now) {
        Bson active = Filters.or(
                Filters.eq("stopTime", null),
                Filters.gt("stopTime", now));
        return dc.getCollection("VI_ICU_ZYYZ")
                .find(Filters.and(Filters.in("mrn", mrns), active))
                .projection(Projections.include("mrn", "orderName", "freq", "orderType", "orderTime"))
                .into(new ArrayList<>());
    }

    private void fillOrders(BoardResponse resp, List<Document> orders,
                            Map<String, Document> admittedByMrn,
                            Map<String, String> bedMap) {
        Set<String> level1 = new LinkedHashSet<>();
        Set<String> critical = new LinkedHashSet<>();
        Set<String> severe = new LinkedHashSet<>();
        Set<String> ecg = new LinkedHashSet<>();
        Set<String> mdr = new LinkedHashSet<>();
        // 血糖：每个患者取“最新”的一条在用非临时医嘱的频次
        Map<String, Document> latestSugar = new HashMap<>();

        for (Document o : orders) {
            String orderName = o.getString("orderName");
            if (orderName == null || orderName.isEmpty()) {
                continue;
            }
            String mrn = o.getString("mrn");
            Document patient = admittedByMrn.get(mrn);
            if (patient == null) {
                continue;
            }
            String bed = showBed(patient.getString("hisBed"), bedMap);

            if (containsLevel1(orderName)) {
                level1.add(bed);
            }
            if (orderName.contains("病危")) {
                critical.add(bed);
            }
            if (orderName.contains("病重")) {
                severe.add(bed);
            }
            if (orderName.contains("心电监测")) {
                ecg.add(bed);
            }
            if (orderName.contains("接触隔离")) {
                mdr.add(bed);
            }
            if (orderName.contains("血糖") && !"临时".equals(o.getString("orderType"))) {
                Document existing = latestSugar.get(mrn);
                if (existing == null) {
                    latestSugar.put(mrn, o);
                } else {
                    Date a = existing.getDate("orderTime");
                    Date b = o.getDate("orderTime");
                    if (b != null && (a == null || b.after(a))) {
                        latestSugar.put(mrn, o);
                    }
                }
            }
        }

        resp.setLevel1Count(level1.size());
        resp.setLevel1Beds(sortedBeds(new ArrayList<>(level1)));
        resp.setCriticalCount(critical.size());
        resp.setCriticalBeds(sortedBeds(new ArrayList<>(critical)));
        resp.setSevereCount(severe.size());
        resp.setSevereBeds(sortedBeds(new ArrayList<>(severe)));
        resp.setEcgBeds(sortedBeds(new ArrayList<>(ecg)));
        resp.setMdrBeds(sortedBeds(new ArrayList<>(mdr)));

        // 血糖：固定频次顺序 + 其他频次
        Map<String, List<String>> byFreq = new LinkedHashMap<>();
        for (String f : STANDARD_FREQS) {
            byFreq.put(f, new ArrayList<>());
        }
        for (Document o : latestSugar.values()) {
            Document patient = admittedByMrn.get(o.getString("mrn"));
            if (patient == null) {
                continue;
            }
            String freq = normalizeFreq(o.getString("freq"));
            byFreq.computeIfAbsent(freq, k -> new ArrayList<>())
                    .add(showBed(patient.getString("hisBed"), bedMap));
        }
        Map<String, List<String>> ordered = new LinkedHashMap<>();
        byFreq.forEach((freq, beds) -> ordered.put(freq, sortedBeds(beds)));
        resp.setBloodSugar(ordered);
    }

    private boolean containsLevel1(String orderName) {
        return orderName.contains("特级护理")
                || orderName.contains("Ⅰ级护理")
                || orderName.contains("I级护理")
                || orderName.contains("一级护理");
    }

    private String normalizeFreq(String freq) {
        if (freq == null) {
            return "未注明";
        }
        String f = freq.trim().toUpperCase(Locale.ROOT);
        return f.isEmpty() ? "未注明" : f;
    }

    // ==================================================================
    // 管道
    // ==================================================================

    /**
     * 管道：床号 - 管道名称（tubeExe.type）- 有效期（startTime + validDate 天）。
     * 没有 validDate 的管道标记 noExpiry，前端红色提示“有效期：无”。
     */
    private List<BoardResponse.TubeGroup> buildTubes(MongoDatabase sc, List<String> pids,
                                                     Map<String, Document> admittedByPid,
                                                     Map<String, String> bedMap) {
        if (pids.isEmpty()) {
            return new ArrayList<>();
        }
        ZoneId zone = ZoneId.of(properties.getZoneId());
        Map<String, List<BoardResponse.TubeLine>> byPid = new HashMap<>();
        for (Document t : sc.getCollection("tubeExe")
                .find(Filters.and(
                        Filters.in("pid", pids),
                        // 排除 valid=false；字段缺失/null 仍算有效
                        Filters.ne("valid", false),
                        // 拔管（endTime 已到）不再展示；无 endTime 或 endTime 未到仍展示
                        Filters.or(
                                Filters.eq("endTime", null),
                                Filters.gt("endTime", new Date()))))
                .into(new ArrayList<>())) {
            String pid = t.getString("pid");
            Document patient = admittedByPid.get(pid);
            if (patient == null) {
                continue;
            }
            // 管道名称取 tubeExe.name，缺失时回退 type
            String type = t.getString("name");
            if (type == null || type.isEmpty()) {
                type = t.getString("type");
            }
            if (type == null || type.isEmpty()) {
                type = "未知管道";
            }
            Date startTime = t.getDate("startTime");
            // 有效期可能存两个字段：validDate（数字天数）/ validDateStr（“无”或天数字符串）
            Object rawValid = t.get("validDate");
            Number validDate = asNumber(rawValid);
            Object rawStr = t.get("validDateStr");
            String validStr = rawStr instanceof String ? ((String) rawStr).trim() : null;
            if (validDate == null && validStr != null && !validStr.isEmpty()) {
                try {
                    validDate = Double.parseDouble(validStr);   // 数字字符串按天数处理
                } catch (NumberFormatException ignore) {
                    // 非数字（如“无”），走下面的判断
                }
            }
            String expiry = null;
            boolean noExpiry = false;      // 空值 → 红色“有效期 未填”
            boolean markedNone = false;    // 填写“无” → 蓝色“有效期 无”（不标红）
            boolean expiringToday = false;
            if (validDate != null && startTime != null) {
                LocalDate expiryDate = Instant.ofEpochMilli(startTime.getTime())
                        .atZone(zone)
                        .toLocalDate()
                        .plusDays(validDate.longValue());
                expiry = expiryDate.format(EXPIRY_FMT);
                // 有效期刚好是今天（东八区）→ 前端标红
                expiringToday = expiryDate.equals(LocalDate.now(zone));
            } else if ((validStr != null && validStr.contains("无"))
                    || (rawValid instanceof String && ((String) rawValid).trim().contains("无"))) {
                // 明确填写了“无”
                markedNone = true;
            } else {
                // 空值（null / 缺失 / 非数字且非“无”）
                noExpiry = true;
            }
            byPid.computeIfAbsent(pid, k -> new ArrayList<>())
                    .add(new BoardResponse.TubeLine(type, expiry, noExpiry, markedNone, expiringToday));
        }

        Map<String, List<BoardResponse.TubeLine>> byBed = new LinkedHashMap<>();
        for (Map.Entry<String, List<BoardResponse.TubeLine>> e : byPid.entrySet()) {
            Document patient = admittedByPid.get(e.getKey());
            String bed = showBed(patient.getString("hisBed"), bedMap);
            byBed.computeIfAbsent(bed, k -> new ArrayList<>()).addAll(e.getValue());
        }

        List<String> beds = new ArrayList<>(byBed.keySet());
        beds.sort(bedComparator());
        List<BoardResponse.TubeGroup> result = new ArrayList<>();
        for (String bed : beds) {
            List<BoardResponse.TubeLine> lines = byBed.get(bed);
            lines.sort(Comparator.comparing(BoardResponse.TubeLine::getType));
            result.add(new BoardResponse.TubeGroup(bed, lines));
        }
        return result;
    }

    // ==================================================================
    // 工具
    // ==================================================================

    private Map<String, String> loadBedMap(MongoDatabase sc) {
        Map<String, String> map = new HashMap<>();
        for (Document d : sc.getCollection("configBed").find().into(new ArrayList<>())) {
            String his = d.getString("hisName");
            String show = d.getString("showName");
            if (his != null && show != null && !show.isEmpty()) {
                map.put(his, show);
            }
        }
        return map;
    }

    private String showBed(String hisBed, Map<String, String> bedMap) {
        if (hisBed == null) {
            return "-";
        }
        String show = bedMap.get(hisBed);
        return show == null || show.isEmpty() ? hisBed : show;
    }

    private String pidOf(Document patient) {
        Object id = patient.get("_id");
        if (id instanceof ObjectId) {
            return ((ObjectId) id).toHexString();
        }
        return id == null ? "" : String.valueOf(id);
    }

    /** 床号排序（不��重：同床多人次按数据原样展示） */
    private static List<String> sortedBeds(List<String> beds) {
        beds.sort(bedComparator());
        return beds;
    }

    /** 床号排序：优先按数字段（“5” < “10”，“ICU007” 按 7），否则字典序 */
    private static Comparator<String> bedComparator() {
        return (a, b) -> {
            Integer na = leadingNumber(a);
            Integer nb = leadingNumber(b);
            if (na != null && nb != null) {
                int c = Integer.compare(na, nb);
                return c != 0 ? c : String.valueOf(a).compareTo(String.valueOf(b));
            }
            if (na != null) {
                return -1;
            }
            if (nb != null) {
                return 1;
            }
            return String.valueOf(a).compareTo(String.valueOf(b));
        };
    }

    private static Integer leadingNumber(String s) {
        if (s == null) {
            return null;
        }
        int start = -1;
        for (int i = 0; i < s.length(); i++) {
            if (Character.isDigit(s.charAt(i))) {
                start = i;
                break;
            }
        }
        if (start < 0) {
            return null;
        }
        int end = start;
        while (end < s.length() && Character.isDigit(s.charAt(end))) {
            end++;
        }
        try {
            return Integer.parseInt(s.substring(start, end));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static Number asNumber(Object value) {
        return value instanceof Number ? (Number) value : null;
    }

    /** 解析 "HH:mm" 为分钟数，失败返回默认值 */
    private static int parseHm(String s, int defMinutes) {
        if (s == null || s.trim().isEmpty()) {
            return defMinutes;
        }
        String[] parts = s.trim().split(":");
        try {
            return Integer.parseInt(parts[0].trim()) * 60 + Integer.parseInt(parts[1].trim());
        } catch (Exception e) {
            return defMinutes;
        }
    }
}
