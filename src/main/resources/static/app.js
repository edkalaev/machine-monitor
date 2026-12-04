// ЛР-5: сервер — единственный источник состояния.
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
    byId("start-machine").disabled = running;
    byId("stop-machine").disabled = !running;
    byId("alarm-on").disabled = s.mode !== "MANUAL" || s.manual_alarm_on;
    byId("alarm-off").disabled = s.mode !== "MANUAL" || !s.manual_alarm_on;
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
        buttons.forEach(button => button.disabled = false);
        render();
        text("connection-status", "Сервер доступен · состояние получено через REST API");
        byId("connection-status").className = "muted";
    } catch (error) {
        text("connection-status", `Ошибка запроса: ${error.message}. Данные могут быть устаревшими.`);
        byId("connection-status").className = "error";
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
setInterval(() => sync(), 250);
