// ЛР-7: ESP32 — источник телеметрии, сервер хранит её.
let control = null;
let state = null;
let busy = false;
const descriptions = {
    AUTO: "Автоматическая индикация и предупреждение о длительном простое.",
    MANUAL: "Мониторинг продолжается, красным индикатором управляет пользователь.",
    DEMO: "Поочерёдное включение светодиодов для проверки индикации."
};
const byId = id => document.getElementById(id);
const text = (id, value) => { byId(id).textContent = value; };
const buttons = document.querySelectorAll("button");

function formatTime(seconds) {
    const h = Math.floor(seconds / 3600);
    const m = Math.floor(seconds / 60) % 60;
    const s = seconds % 60;
    return [h, m, s].map(n => String(n).padStart(2, "0")).join(":");
}

// Единая функция отображения: DOM получает данные только из ответа сервера.
function render() {
    const s = state;
    const running = s.machine_status === "RUNNING";
    text("device-id", s.device_id);
    text("machine-status", running ? "Работает" : "Простаивает");
    byId("machine-status").className = running ? "running" : "idle";
    text("status-code", s.machine_status);
    text("current-mode", s.mode);
    text("input-signal", s.input_signal);
    text("work-time", formatTime(s.work_time_seconds));
    text("idle-time", formatTime(s.idle_time_seconds));
    text("current-idle", formatTime(s.current_idle_seconds));
    text("threshold", `${s.idle_threshold_seconds} с`);
    const total = s.work_time_seconds + s.idle_time_seconds;
    const utilization = total ? s.work_time_seconds / total * 100 : 0;
    text("utilization", total ? `${utilization.toFixed(1)} %` : "—");
    byId("utilization-bar").style.width = `${utilization}%`;
    byId("green-led").classList.toggle("on", s.green_led);
    byId("red-led").classList.toggle("on", s.red_led);
    text("green-value", s.green_led ? "Включён" : "Выключен");
    text("red-value", s.red_led ? "Включён" : "Выключен");
    text("alarm-status", s.alarm_on ? "Активна" : "Неактивна");
    byId("alarm-status").className = `alarm-status ${s.alarm_on ? "idle" : "running"}`;
    text("mode-description", descriptions[s.mode]);
    document.querySelectorAll("[data-mode]").forEach(button => {
        const active = button.dataset.mode === s.mode;
        button.classList.toggle("active", active);
        button.setAttribute("aria-pressed", String(active));
    });
    byId("start-machine").disabled = true;
    byId("stop-machine").disabled = true;
    byId("reset").disabled = true;
    byId("alarm-on").disabled = !control || !control.online || s.mode !== "MANUAL" || control.mode !== "MANUAL" || control.manual_alarm_on;
    byId("alarm-off").disabled = !control || !control.online || s.mode !== "MANUAL" || control.mode !== "MANUAL" || !control.manual_alarm_on;
    text("json-state", JSON.stringify(s, null, 2));
}


// Запросы выполняются последовательно, чтобы старый ответ не перезаписал новый.
async function request(path, method = "GET", body) {
    const options = { method, cache: "no-store", signal: AbortSignal.timeout(5000) };
    if (body !== undefined) {
        options.headers = { "Content-Type": "application/json" };
        options.body = JSON.stringify(body);
    }
    const response = await fetch(`api/${path}`, options);
    if (!response.ok) throw new Error(`HTTP ${response.status}`);
    return response.json();
}

async function sync(path = "status", method = "GET", body) {
    if (busy) return;
    busy = true;
    buttons.forEach(button => button.disabled = true);
    try {
        state = await request(path, method, body);
        control = await request("device/control");
        buttons.forEach(button => button.disabled = false);
        render();
        text("connection-status", "Сервер доступен · последнее сохранённое состояние из MySQL");
        text("device-connection", control.online ? "ESP32 на связи (телеметрия за последние 20 с)" : "ESP32 не на связи · показано последнее сохранённое состояние");
        byId("device-connection").className = control.online ? "running" : "idle";
        const pending = state.mode !== control.mode || state.manual_alarm_on !== control.manual_alarm_on;
        text("desired-mode", `Запрошено: ${control.mode}, ручная тревога: ${control.manual_alarm_on ? "вкл" : "выкл"}${pending ? " · ожидается подтверждение ESP32" : " · совпадает с сохранённым STATE"}`);
        byId("connection-status").className = "muted";
    } catch (error) {
        text("connection-status", `Ошибка запроса: ${error.message}. Данные могут быть устаревшими.`);
        byId("connection-status").className = "error";
        text("device-connection", "Связь с ESP32 не подтверждена");
        byId("device-connection").className = "idle";
        buttons.forEach(button => button.disabled = true);
    } finally {
        busy = false;
    }
}

document.querySelectorAll("[data-mode]").forEach(button => {
    button.addEventListener("click", () => sync("mode", "POST", { mode: button.dataset.mode }));
});
byId("start-machine").addEventListener("click", () => sync("machine", "POST", { running: true }));
byId("stop-machine").addEventListener("click", () => sync("machine", "POST", { running: false }));
byId("alarm-on").addEventListener("click", () => sync("alarm", "POST", { enabled: true }));
byId("alarm-off").addEventListener("click", () => sync("alarm", "POST", { enabled: false }));
byId("reset").addEventListener("click", () => sync("reset", "POST"));

sync();
// Периодическое чтение серверного состояния; никаких локальных таймеров станка.
setInterval(() => sync(), 1000);


// Журнал загружается отдельно, чтобы не задерживать управление и индикацию.
let historyBusy = false;
function formatDate(value) {
    return new Date(value).toLocaleString("ru-RU", { hour12: false });
}
function renderRows(id, rows, columns, emptyMessage) {
    const body = byId(id);
    const fragment = document.createDocumentFragment();
    if (!rows.length) {
        const tr = document.createElement("tr");
        const td = document.createElement("td");
        td.colSpan = columns;
        td.textContent = emptyMessage;
        tr.append(td);
        fragment.append(tr);
    }
    for (const values of rows) {
        const tr = document.createElement("tr");
        for (const value of values) {
            const td = document.createElement("td");
            td.textContent = value;
            tr.append(td);
        }
        fragment.append(tr);
    }
    body.replaceChildren(fragment);
}
async function syncHistory() {
    if (historyBusy) return;
    historyBusy = true;
    try {
        const [history, commands] = await Promise.all([
            request("history?limit=30"), request("commands?limit=20")
        ]);
        renderRows("history-rows", history.map(row => {
            const s = row.state;
            return [formatDate(row.recorded_at), s.mode, s.machine_status,
                s.input_signal, s.green_led ? "Вкл" : "Выкл", s.red_led ? "Вкл" : "Выкл",
                formatTime(s.work_time_seconds), formatTime(s.idle_time_seconds), s.alarm_on ? "Да" : "Нет"];
        }), 9, "Пока нет состояний");
        renderRows("command-rows", commands.map(row => [formatDate(row.recorded_at), row.device_id,
            row.command, row.value]), 4, "Пока нет команд");
        text("history-status", "Обновлено: " + new Date().toLocaleTimeString("ru-RU"));
        byId("history-status").className = "muted";
    } catch (error) {
        text("history-status", `История недоступна: ${error.message}. Показаны последние полученные данные.`);
        byId("history-status").className = "idle";
    } finally {
        historyBusy = false;
    }
}
syncHistory();
setInterval(syncHistory, 2000);
