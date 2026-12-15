# ICU 大屏 · 重症医学科护理工作一览表（icu-largeScreen-serve）

JDK 11 + Spring Boot 2.7 实现的护理工作一览表服务。启动后通过 **ip + port** 访问大屏页面（默认 `http://IP:8080/`）。

## 运行

```bash
# 需要 JDK 11、Maven 3.6+
mvn -DskipTests package
java -jar target/icu-large-screen-serve-1.0.0.jar
```

浏览器访问 `http://<服务器IP>:8080/`。

## 数据源配置（src/main/resources/application.yml）

双 MongoDB 数据源使用原生 mongo 驱动手动装配，**不使用 spring.data.mongodb 自动配置**：

```yaml
data:
  mongodb:
    smartcare:
      uri: mongodb://127.0.0.1:27017/SmartCare?maxPoolSize=100&waitQueueTimeoutMS=2000&connectTimeoutMS=3000&socketTimeoutMS=5000
    datacenter:
      uri: mongodb://127.0.0.1:27017/DataCenter?maxPoolSize=100&waitQueueTimeoutMS=2000&connectTimeoutMS=3000&socketTimeoutMS=5000
```

- **本地测试**：`127.0.0.1` 无账号密码验证（默认配置）。
- **真实环境账密不入库**：把带账密的 uri 写到仓库根目录 `./config/application.yml`（已 gitignore，Spring Boot 自动加载且优先级更高），例如
  `mongodb://<user>:<password>@<host>:<port>/SmartCare?...`、
  `mongodb://<user>:<password>@<host>:<port>/DataCenter?...`。
- `board.score-fallback-db`：`SmartCare` 库没有 `customScoreRecord` 集合时回退的库（本地测试数据在 `SmartCareJB`，生产有集合则直接用），置空则不回退。
- `board.manual-file`：手工录入数据的持久化 json（默认 `./data/board-manual.json`）。

## 时间规则（东八区）

MongoDB 中时间为 UTC 的 `ISODate("2026-12-04T04:59:10.000Z")`。
所有“今日”判断（入科、出科、转床）统一按 **Asia/Shanghai（东八区）** 的当天 00:00 ~ 次日 00:00 换算成 UTC 区间后查询；管道有效期按东八区日期展示。

## 统计逻辑

| 看板项 | 逻辑 |
| --- | --- |
| 总人数 | `SmartCare.patient.status = admitted` 的人数 |
| 入院 | `patient.icuAdmissionTime` 在今天（东八区）的人数 |
| 出院 | `patient.icuDischargeTime` 在今天的人数 |
| 转床 | `patient.patBedHistories` 数组中 `time` 在今天的人数（取当天最后变动后的床位） |
| 手术 | 输入框手填（设置面板） |
| 防跌倒/坠床 | 在科患者 `patient._id == customScoreRecord.pid` 且 `formCode == form_20261124180033_21f8`，**最新**一条 `riskLevelName` 包含“高风险”的床位 |
| 防压力性损伤 | 同上，`formCode == form_20261125093759_2d43` |
| 防导管滑脱 | 同上，`formCode == form_20261124150745_3d80` |
| 责任护士 | 按 `patient.responsibleNurse` 分组展示 名字 + 床位 |
| 一级护理 / 病危 / 病重 / 心电监测 / 多重耐药 | 在科患者 `patient.mrn == DataCenter.VI_ICU_ZYYZ.mrn`，`orderName` 包含「特级护理/Ⅰ级护理」「病危」「病重」「心电监测」「接触隔离」；**`stopTime` 有值且已过期的不统计**（停止后重新开立会生成新记录，自然重新纳入） |
| 血糖 | `orderName` 包含“血糖”且 `orderType != 临时`，每个患者取**最新**一条在用医嘱的 `freq` 分组展示床号 |
| 管道 | 在科患者 `patient._id == tubeExe.pid`（hex 字符串），展示 `床号 - type - 有效期`；有效期 = `startTime + validDate 天`，**没有 `validDate` 的红色提示“有效期：无”** |
| 出入量 | 在科患者床位号 |
| 床号展示 | `patient.hisBed -> configBed.hisName 对应 showName` |
| 备注 / 特殊治疗 / 今日重点 / 三个值班电话 / 值班医生 | 手工录入，保存后一直展示修改后的值（电话默认白板上的号码：13883320342 / 17726630779 / 67735894） |

## 自动刷新

前端按 **每 3 分钟对齐时钟（:00、:03、:06 …）** 自动重新拉取 `/api/board` 刷新界面；页面右上角显示下次刷新时间，也可点“立即刷新”。

## 接口

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/board` | 看板全量数据（计算项 + 手工项） |
| GET | `/api/board/manual` | 手工录入数据 |
| POST | `/api/board/manual` | 保存手工录入数据（json，UTF-8） |

## 电视屏（安卓）部署建议

页面已内置三重支持：

1. **空闲自动全屏**：10 秒无鼠标/触摸/按键操作后自动 `requestFullscreen`。
   - 电视自带浏览器 / WebView 壳（如乐播、商显壳）通常允许无手势全屏，直接生效；
   - **Chrome 安卓版要求手势**，自动请求会被拒绝（静默失败），可用右上角 **⛶ 按钮**手动进全屏（点一次即全屏，再点退出）。
2. **PWA 安装**：安卓 Chrome 菜单 →“添加到主屏幕/安装应用”，安装后从桌面图标打开即为 `display: fullscreen` 的独立窗口，**没有地址栏**（推荐电视长期运行方式）。
3. **Kiosk 模式（最稳）**：
   - 有 adb 的盒子：`adb shell am start -a android.intent.action.VIEW -d "http://<IP>:10242/"` 配合 kiosk 启动器；
   - 或使用 **Fully Kiosk Browser**（应用商店可装），设置启动 URL 和“Kiosk Mode”，地址栏完全隐藏、可定时重载。

## 目录结构

```
src/main/java/com/jiangbei/icu/board/
├── NurseBoardApplication.java      # 启动类
├── config/                         # 双数据源 + 看板配置
├── dto/                            # BoardResponse / ManualData
├── service/BoardService.java       # 聚合统计（东八区时间、医嘱、风险、管道…）
├── service/ManualDataService.java  # 手工录入持久化
└── web/BoardController.java        # REST 接口
src/main/resources/static/          # 大屏页面（index.html / style.css / app.js）
```
