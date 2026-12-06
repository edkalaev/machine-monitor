from machine import Pin
from time import sleep_ms, ticks_ms, ticks_diff
import network
try:
    import requests
except ImportError:
    import urequests as requests
try:
    import ujson as json
except ImportError:
    import json

# Private Gateway: URL ниже, TOKEN пустой.
# Публичный учебный туннель: временный HTTPS URL; TOKEN вводится в консоли.
# Не сохраняйте реальный токен в GitHub или общедоступном проекте Wokwi.
# Настройки по умолчанию для Wokwi
BASE_URL = "http://host.wokwi.internal:8080"
TOKEN = ""
SSID = "Wokwi-GUEST"
PASSWORD = ""

SENSOR_PIN = 18
GREEN_PIN = 25
RED_PIN = 26

# Настройки физического устройства
try:
    import config

    BASE_URL = config.BASE_URL
    TOKEN = config.TOKEN
    SSID = config.SSID
    PASSWORD = config.PASSWORD

    SENSOR_PIN = config.SENSOR_PIN
    GREEN_PIN = config.GREEN_PIN
    RED_PIN = config.RED_PIN

except ImportError:
    pass

if BASE_URL.startswith("https://") and not TOKEN:
    TOKEN = input("Temporary device token: ").strip()

POLL_MS = 2000
PUBLISH_MS = 5000
RETRY_MS = 5000

sensor = Pin(SENSOR_PIN, Pin.IN, Pin.PULL_UP)
green = Pin(GREEN_PIN, Pin.OUT)
red = Pin(RED_PIN, Pin.OUT)
state = {"device_id": "CNC-01", "mode": "AUTO", "input_signal": 1,
         "machine_status": "IDLE", "green_led": False, "red_led": False,
         "idle_threshold_seconds": 10, "work_time_seconds": 0,
         "idle_time_seconds": 0, "current_idle_seconds": 0,
         "alarm_on": False, "manual_alarm_on": False}
work_ms = idle_ms = current_ms = phase = 0
previous_signal = None
last_tick = ticks_ms()
last_poll = last_publish = last_wifi = None
last_signature = None
wifi = network.WLAN(network.STA_IF)
wifi.active(True)
connected = False


def due(now, last, interval):
    return last is None or ticks_diff(now, last) >= interval


def update_local():
    global work_ms, idle_ms, current_ms, phase, last_tick, previous_signal
    now = ticks_ms()
    elapsed = ticks_diff(now, last_tick)
    last_tick = now
    phase = (phase + elapsed) % 2000
    if previous_signal == 0:
        work_ms += elapsed
    elif previous_signal == 1:
        idle_ms += elapsed
        current_ms += elapsed
    signal = sensor.value()
    previous_signal = signal
    running = signal == 0
    if running:
        current_ms = 0
    state["input_signal"] = signal
    state["machine_status"] = "RUNNING" if running else "IDLE"
    state["work_time_seconds"] = work_ms // 1000
    state["idle_time_seconds"] = idle_ms // 1000
    state["current_idle_seconds"] = current_ms // 1000
    mode = state["mode"]
    if mode not in ("AUTO", "MANUAL", "DEMO"):
        mode = state["mode"] = "AUTO"
    if mode == "MANUAL":
        alarm = state["manual_alarm_on"]
        g, r = running, alarm
    elif mode == "DEMO":
        alarm = False
        g, r = phase < 1000, phase >= 1000
    else:
        alarm = not running and current_ms >= state["idle_threshold_seconds"] * 1000
        g, r = running, not running and (not alarm or phase % 1000 < 500)
    state["alarm_on"] = alarm
    state["green_led"], state["red_led"] = g, r
    green.value(int(g))
    red.value(int(r))


def http(method, path, body=None):
    headers = {"Content-Type": "application/json"}
    if TOKEN:
        headers["X-Device-Token"] = TOKEN
    response = None
    try:
        if method == "GET":
            response = requests.get(BASE_URL + path, headers=headers, timeout=3)
        else:
            response = requests.post(BASE_URL + path, headers=headers, data=json.dumps(body), timeout=3)
        if response.status_code != 200:
            raise OSError("HTTP {}".format(response.status_code))
        return response.json()
    finally:
        if response is not None:
            response.close()


def signature():
    # Изменение фазы мигания не создаёт отдельный сетевой запрос.
    return (state["mode"], state["input_signal"], state["alarm_on"], state["manual_alarm_on"])


print("MachineMonitor LR8 booted")
while True:
    update_local()
    now = ticks_ms()
    if not wifi.isconnected():
        if connected:
            print("Wi-Fi lost")
        connected = False
        if due(now, last_wifi, RETRY_MS):
            last_wifi = now
            try:
                wifi.connect(SSID, PASSWORD)
                print("Connecting to Wi-Fi")
            except OSError as e:
                print("Wi-Fi error:", e)
        sleep_ms(100)
        continue
    if not connected:
        connected = True
        print("Wi-Fi connected, IP:", wifi.ifconfig()[0])
        last_poll = last_publish = None
    if due(now, last_poll, POLL_MS):
        try:
            control = http("GET", "/api/device/control")
            mode = control["mode"]
            if mode not in ("AUTO", "MANUAL", "DEMO"):
                mode = "AUTO"
            manual = mode == "MANUAL" and bool(control["manual_alarm_on"])
            if mode != state["mode"] or manual != state["manual_alarm_on"]:
                print("Command received:", mode, "manual alarm:", manual)
                state["mode"] = mode
                state["manual_alarm_on"] = manual
            update_local()
        except Exception as e:
            print("GET control error:", e)
        last_poll = ticks_ms()
    sig = signature()
    now = ticks_ms()
    if due(now, last_publish, PUBLISH_MS) or (sig != last_signature and due(now, last_publish, 1000)):
        try:
            http("POST", "/api/state", state)
            last_signature = sig
            print("POST state: 200 OK", json.dumps(state))
        except Exception as e:
            print("POST state error:", e)
        last_publish = ticks_ms()
    sleep_ms(100)
