/* ================= 看板前端 ================= */

function $(id) {
    return document.getElementById(id);
}

function setText(id, text) {
    const el = $(id);
    if (el) {
        el.textContent = (text === null || text === undefined || text === '') ? '-' : String(text);
    }
}

function bedsText(beds) {
    if (!beds || beds.length === 0) {
        return '';
    }
    // 所有床号统一加“床”
    return beds.map(function (b) {
        b = String(b);
        return b.indexOf('床') >= 0 ? b : b + '床';
    }).join('、');
}

/* ---------------- 夜间/白间模式 ---------------- */
/* 时间段来自 yml（board.night-start / night-end，默认 21:00~06:00，支持跨零点）；
   右上角图标可手动切换 */
let nightStartMin = 21 * 60;
let nightEndMin = 6 * 60;

// ===== 服务器时间驱动（电视本机时钟不准也不影响） =====
let serverOffsetMs = 0;        // 服务器时间 - 本机时间
let serverAutoMode = null;     // 服务器判定的模式 night/day
let nextSwitchAtMs = 0;        // 下一个模式切换点（服务器 epoch）
let nextRefreshAtMs = 0;       // 下一个刷新点（服务器 epoch）

/** 服务器当前时间（epoch ms） */
function serverNowMs() {
    return Date.now() + serverOffsetMs;
}

function parseHm(s, defMin) {
    if (!s) {
        return defMin;
    }
    const m = /^(\d{1,2}):(\d{1,2})$/.exec(String(s).trim());
    if (!m) {
        return defMin;
    }
    return parseInt(m[1], 10) * 60 + parseInt(m[2], 10);
}

function autoMode() {
    // 优先用服务器判定结果；首屏数据到达前用本机时间兜底
    if (serverAutoMode) {
        return serverAutoMode;
    }
    const now = new Date();
    const cur = now.getHours() * 60 + now.getMinutes();
    let night;
    if (nightStartMin <= nightEndMin) {
        night = cur >= nightStartMin && cur < nightEndMin;
    } else {
        night = cur >= nightStartMin || cur < nightEndMin;   // 跨零点
    }
    return night ? 'night' : 'day';
}

let modeOverride = null;
let modeOverrideUntil = 0;   // 手动覆盖失效时间（下一个自动切换点）
try {
    const saved = localStorage.getItem('icuBoardMode');
    if (saved === 'day' || saved === 'night') {
        modeOverride = saved;
        modeOverrideUntil = parseInt(localStorage.getItem('icuBoardModeUntil') || '0', 10) || 0;
    }
} catch (e) { /* 忽略 */ }

/** 下一个自动切换点（epoch ms）：优先服务器下发，兜底本机计算 */
function nextSwitchTime() {
    if (nextSwitchAtMs) {
        return nextSwitchAtMs;
    }
    const now = new Date();
    const inNight = autoMode() === 'night';
    const target = inNight ? nightEndMin : nightStartMin;
    const d = new Date(now.getTime());
    d.setHours(Math.floor(target / 60), target % 60, 0, 0);
    if (d.getTime() <= now.getTime()) {
        d.setDate(d.getDate() + 1);
    }
    return d.getTime();
}

function clearModeOverride() {
    modeOverride = null;
    modeOverrideUntil = 0;
    try {
        localStorage.removeItem('icuBoardMode');
        localStorage.removeItem('icuBoardModeUntil');
    } catch (e) { /* 忽略 */ }
}

function applyMode() {
    // 手动覆盖只在当前时段有效（失效时间按服务器时钟比较）：跨过切换点后恢复跟随
    // （没有失效时间的旧残留覆盖也一并清除）
    if (modeOverride && (!modeOverrideUntil || serverNowMs() >= modeOverrideUntil)) {
        clearModeOverride();
    }
    const mode = modeOverride || autoMode();
    document.body.setAttribute('data-mode', mode);
    const btn = $('modeBtn');
    if (btn) {
        btn.textContent = mode === 'night' ? '☀️' : '🌙';
        btn.title = mode === 'night'
            ? '当前：夜间模式（手动切换仅本时段有效，到点自动恢复）'
            : '当前：白间模式（手动切换仅本时段有效，到点自动恢复）';
    }
}

function toggleMode() {
    const cur = modeOverride || autoMode();
    const next = cur === 'night' ? 'day' : 'night';
    if (next === autoMode()) {
        // 切回到当前时段自动应有的模式 → 清除手动覆盖，恢复自动
        clearModeOverride();
    } else {
        // 手动覆盖：有效到下一个自动切换点（如白天手动切夜间 → 21:00 起恢复自动）
        modeOverride = next;
        modeOverrideUntil = nextSwitchTime();
        try {
            localStorage.setItem('icuBoardMode', modeOverride);
            localStorage.setItem('icuBoardModeUntil', String(modeOverrideUntil));
        } catch (e) { /* 忽略 */ }
    }
    applyMode();
}

/* ---------------- 全屏（电视安卓浏览器） ---------------- */
function isFullscreen() {
    return !!(document.fullscreenElement || document.webkitFullscreenElement);
}

function enterFullscreen() {
    const el = document.documentElement;
    const req = el.requestFullscreen || el.webkitRequestFullscreen;
    if (!req) {
        return;
    }
    try {
        const p = req.call(el);
        if (p && typeof p.catch === 'function') {
            p.catch(function () { /* 浏览器要求手势时静默失败，可用右上角 ⛶ 手动进 */ });
        }
    } catch (e) { /* 忽略 */ }
}

function exitFullscreen() {
    const exit = document.exitFullscreen || document.webkitExitFullscreen;
    if (exit && isFullscreen()) {
        try { exit.call(document); } catch (e) { /* 忽略 */ }
    }
}

function toggleFullscreen() {
    if (isFullscreen()) {
        exitFullscreen();
    } else {
        enterFullscreen();
    }
}

/* 空闲检测：一段时间无操作自动进入全屏（部分电视浏览器/WebView 允许无手势全屏） */
const IDLE_FULLSCREEN_MS = 10000;
let idleFsTimer = null;

function scheduleIdleFullscreen() {
    if (idleFsTimer) {
        clearTimeout(idleFsTimer);
    }
    idleFsTimer = setTimeout(function () {
        if (!isFullscreen()) {
            enterFullscreen();
        }
    }, IDLE_FULLSCREEN_MS);
}

/* ---------------- 数据渲染 ---------------- */

function render(data) {
    setText('dateText', data.dateText + '　' + (data.weekday || ''));
    setText('lastRefresh', data.generatedAt || nowTimeStr());

    // 计数后统一加“人”
    setText('total', data.total + '人');
    setText('admissionCount', data.admissionCount + '人');
    setText('admissionBeds', bedsText(data.admissionBeds));
    setText('dischargeCount', data.dischargeCount + '人');
    setText('dischargeBeds', bedsText(data.dischargeBeds));
    setText('transferCount', data.transferCount + '人');
    setText('transferBeds', bedsText(data.transferBeds));

    const manual = data.manual || {};
    window.__manual = manual;
    setText('surgery', manual.surgery + '人');

    setText('fallRiskBeds', bedsText(data.fallRiskBeds));
    setText('pressureRiskBeds', bedsText(data.pressureRiskBeds));
    setText('tubeSlipRiskBeds', bedsText(data.tubeSlipRiskBeds));

    renderNurses(data.nurseGroups);
    // 备注空时留白，不显示占位符
    $('remark').textContent = manual.remark || '';

    setText('level1Count', data.level1Count + '人');
    setText('level1Beds', bedsText(data.level1Beds));
    setText('criticalCount', data.criticalCount + '人');
    setText('criticalBeds', bedsText(data.criticalBeds));
    setText('severeCount', data.severeCount + '人');
    setText('severeBeds', bedsText(data.severeBeds));

    renderTubes(data.tubes);
    renderBloodSugar(data.bloodSugar);

    setText('specialTreatment', manual.specialTreatment);
    setText('focus', manual.focus);

    setText('inpatientDutyPhone', manual.inpatientDutyPhone);
    setText('nursingDutyPhone', manual.nursingDutyPhone);
    setText('securityPhone', manual.securityPhone);
    setText('dutyDoctor', manual.dutyDoctor);

    // ===== 服务器时间驱动：校正本机时钟偏差，展示与判断都用服务器时间 =====
    if (data.serverTimeMs) {
        serverOffsetMs = data.serverTimeMs - Date.now();
    }
    if (data.mode) {
        serverAutoMode = data.mode;
    }
    if (data.nextSwitchMs) {
        nextSwitchAtMs = data.nextSwitchMs;
    }
    if (data.nextRefreshMs) {
        nextRefreshAtMs = data.nextRefreshMs;
    }
    if (data.nextRefreshAt) {
        $('nextRefresh').textContent = data.nextRefreshAt;   // 服务器时区的下次刷新时间
    }
    // 时间段配置兜底（首屏数据到达前本地判定用）
    nightStartMin = parseHm(data.nightStart, 21 * 60);
    nightEndMin = parseHm(data.nightEnd, 6 * 60);
    applyMode();
}

function renderNurses(groups) {
    const box = $('nurseGroups');
    box.innerHTML = '';
    if (!groups || groups.length === 0) {
        box.innerHTML = '<span class="empty">-</span>';
        return;
    }
    groups.forEach(function (g) {
        // 每个护士一组：组内 姓名↔床位 间距小，组与组之间间距大
        const group = document.createElement('span');
        group.className = 'nurse-group';
        const name = document.createElement('span');
        name.className = 'nurse-name';
        name.textContent = g.nurse || '未分配';
        const beds = document.createElement('span');
        beds.className = 'beds';
        beds.textContent = (g.beds && g.beds.length) ? bedsText(g.beds) : '-';
        group.appendChild(name);
        group.appendChild(beds);
        box.appendChild(group);
    });
}

function renderTubes(tubes) {
    const box = $('tubes');
    box.innerHTML = '';
    if (!tubes || tubes.length === 0) {
        box.innerHTML = '<span class="empty">-</span>';
        return;
    }
    tubes.forEach(function (group) {
        const bedBox = document.createElement('div');
        bedBox.className = 'tube-bed';
        const bedName = document.createElement('div');
        bedName.className = 'tube-bed-name';
        const bedLabel = String(group.bed);
        bedName.textContent = bedLabel.indexOf('床') >= 0 ? bedLabel : bedLabel + '床';
        bedBox.appendChild(bedName);
        (group.items || []).forEach(function (t) {
            const line = document.createElement('div');
            line.className = 'tube-line'
                + (t.noExpiry ? ' no-expiry' : '')
                + (t.expiringToday && !t.noExpiry && !t.markedNone ? ' today' : '');
            const type = document.createElement('span');
            type.className = 't-type';
            type.textContent = t.type;
            const expiry = document.createElement('span');
            expiry.className = 't-expiry';
            if (t.noExpiry) {
                expiry.textContent = '有效期 未填';          // 空值 → 红色
            } else if (t.markedNone) {
                expiry.textContent = '有效期 无';            // 填“无” → 不红
            } else {
                expiry.textContent = '有效期 ' + t.expiry;
            }
            line.appendChild(type);
            line.appendChild(expiry);
            bedBox.appendChild(line);
        });
        box.appendChild(bedBox);
    });
    autoFitTubes();
}

/**
 * 管道内容超出可视高度时自动缩小字号（--tube-scale），保证全部数据展示出来。
 * 下限 0.5，超过下限则接受截断（极端数据量）。
 */
function autoFitTubes() {
    const box = $('tubes');
    if (!box || !box.querySelector('.tube-bed')) {
        return;
    }
    // Grid 布局下 scrollHeight 可靠：内容超出可视高度即需要缩字
    const overflows = function () {
        if (box.scrollHeight > box.clientHeight + 1) {
            return true;
        }
        const boxRect = box.getBoundingClientRect();
        const beds = box.querySelectorAll('.tube-bed');
        for (let i = 0; i < beds.length; i++) {
            if (beds[i].getBoundingClientRect().bottom > boxRect.bottom + 1) {
                return true;
            }
        }
        return false;
    };
    let scale = 1;
    box.style.setProperty('--tube-scale', 1);
    let guard = 0;
    while (overflows() && scale > 0.5 && guard < 20) {
        scale = Math.round((scale - 0.06) * 100) / 100;
        box.style.setProperty('--tube-scale', scale);
        guard++;
    }
}

function renderBloodSugar(sugar) {
    const tbody = $('bloodSugar');
    tbody.innerHTML = '';
    if (!sugar) {
        return;
    }
    // 一行展示三个频次数据（频次|床号 × 3），减少纵向占用
    const entries = Object.keys(sugar).map(function (freq) {
        return {freq: freq, beds: sugar[freq]};
    });
    const perRow = 3;
    for (let i = 0; i < entries.length; i += perRow) {
        const tr = document.createElement('tr');
        for (let j = 0; j < perRow; j++) {
            const entry = entries[i + j];
            tr.appendChild(makeSugarCell(entry, true));
            tr.appendChild(makeSugarCell(entry, false));
        }
        tbody.appendChild(tr);
    }
}

function makeSugarCell(entry, isFreq) {
    const td = document.createElement('td');
    if (!entry) {
        return td;
    }
    if (isFreq) {
        td.className = 'freq';
        td.textContent = entry.freq;
    } else {
        td.textContent = bedsText(entry.beds);
    }
    return td;
}

/* ---------------- 数据加载 ---------------- */

function nowTimeStr() {
    const d = new Date();
    return pad(d.getHours()) + ':' + pad(d.getMinutes()) + ':' + pad(d.getSeconds());
}

function pad(n) {
    return n < 10 ? '0' + n : '' + n;
}

function showError(msg) {
    const bar = $('errorBar');
    bar.hidden = false;
    bar.textContent = '数据加载失败：' + msg;
}

function hideError() {
    $('errorBar').hidden = true;
}

async function loadBoard() {
    try {
        const resp = await fetch('/api/board', {cache: 'no-store'});
        if (!resp.ok) {
            throw new Error('HTTP ' + resp.status);
        }
        const data = await resp.json();
        hideError();
        render(data);
    } catch (e) {
        showError(e.message || e);
    }
}

/* ---------------- 自动刷新：每 3 分钟对齐时钟刷新（:00 :03 :06 …） ---------------- */

const REFRESH_INTERVAL_MIN = 3;

function msUntilNextRefresh() {
    const now = new Date();
    const next = new Date(now.getTime());
    const remain = REFRESH_INTERVAL_MIN - (now.getMinutes() % REFRESH_INTERVAL_MIN);
    next.setMinutes(now.getMinutes() + remain, 0, 0);
    if (next.getTime() <= now.getTime()) {
        next.setMinutes(next.getMinutes() + REFRESH_INTERVAL_MIN);
    }
    return next.getTime() - now.getTime();
}

function scheduleRefresh() {
    let delay;
    if (nextRefreshAtMs) {
        // 服务器下发的刷新点（服务器 epoch）→ 用校正后的服务器现在时间算剩余毫秒
        delay = Math.max(1000, nextRefreshAtMs - serverNowMs());
    } else {
        // 首屏前兜底：按本机时钟对齐 3 分钟
        delay = Math.max(1000, msUntilNextRefresh());
        const next = new Date(Date.now() + delay);
        $('nextRefresh').textContent = pad(next.getHours()) + ':' + pad(next.getMinutes()) + ':00';
    }
    setTimeout(async function () {
        applyMode();   // 每次刷新时按服务器时间重新判定（无手动覆盖时到点自动切换）
        await loadBoard();
        scheduleRefresh();
    }, delay);
}

/* ---------------- 设置面板 ---------------- */

let currentManual = {};

function openEdit() {
    currentManual = window.__manual || {};
    $('fSurgery').value = currentManual.surgery != null ? currentManual.surgery : 0;
    $('fDutyDoctor').value = currentManual.dutyDoctor || '';
    $('fInpatientPhone').value = currentManual.inpatientDutyPhone || '';
    $('fNursingPhone').value = currentManual.nursingDutyPhone || '';
    $('fSecurityPhone').value = currentManual.securityPhone || '';
    $('fRemark').value = currentManual.remark || '';
    $('fSpecial').value = currentManual.specialTreatment || '';
    $('fFocus').value = currentManual.focus || '';
    $('editMask').hidden = false;
}

function closeEdit() {
    $('editMask').hidden = true;
}

async function saveEdit() {
    const payload = {
        surgery: parseInt($('fSurgery').value, 10) || 0,
        dutyDoctor: $('fDutyDoctor').value,
        inpatientDutyPhone: $('fInpatientPhone').value,
        nursingDutyPhone: $('fNursingPhone').value,
        securityPhone: $('fSecurityPhone').value,
        remark: $('fRemark').value,
        specialTreatment: $('fSpecial').value,
        focus: $('fFocus').value
    };
    try {
        const resp = await fetch('/api/board/manual', {
            method: 'POST',
            headers: {'Content-Type': 'application/json'},
            body: JSON.stringify(payload)
        });
        if (!resp.ok) {
            throw new Error('HTTP ' + resp.status);
        }
        closeEdit();
        await loadBoard();
    } catch (e) {
        alert('保存失败：' + (e.message || e));
    }
}

/* ---------------- 事件绑定 / 启动 ---------------- */

document.addEventListener('DOMContentLoaded', function () {
    $('refreshBtn').addEventListener('click', loadBoard);
    $('editBtn').addEventListener('click', openEdit);
    $('cancelBtn').addEventListener('click', closeEdit);
    $('saveBtn').addEventListener('click', saveEdit);
    $('modeBtn').addEventListener('click', toggleMode);
    $('fsBtn').addEventListener('click', toggleFullscreen);
    applyMode();

    // 空闲 10 秒自动全屏；有操作（鼠标/触摸/按键）则重新计时
    ['mousemove', 'mousedown', 'touchstart', 'touchend', 'keydown', 'wheel', 'pointermove']
        .forEach(function (ev) {
            window.addEventListener(ev, scheduleIdleFullscreen, {passive: true});
        });
    document.addEventListener('fullscreenchange', scheduleIdleFullscreen);
    document.addEventListener('webkitfullscreenchange', scheduleIdleFullscreen);
    scheduleIdleFullscreen();

    // 窗口尺寸变化时重新计算管道字号
    window.addEventListener('resize', function () {
        autoFitTubes();
    });

    loadBoard().then(scheduleRefresh);
});
