# MachineMonitor — ЛР-7 (ESP32 ↔ Java + MySQL)

Java 21, Spring Boot, JdbcTemplate, MySQL 8.4, JavaScript Fetch API, ESP32/MicroPython.
Продолжение ЛР-6. Серверная имитация отключена; только ESP32 публикует фактическое состояние. Старые записи MySQL остаются, новые счётчики начинаются с момента запуска прошивки.

## Запуск

1. Docker Desktop, затем `docker compose up -d --wait` в корне существующего репозитория. Сохраните свой `.env` из ЛР-6. Не публикуйте пароли.
2. Запустите MachineMonitorApplication в IntelliJ IDEA с JDK 21 и DB_PASSWORD из ЛР-6. Откройте http://localhost:8080/. Сервер слушает только 127.0.0.1.
3. В проекте Wokwi сохраните `diagram.json` без изменений, замените `main.py` содержимым `firmware/main.py`. GPIO 18 — DO, 25 — зелёный LED, 26 — красный LED. Сеть Wokwi-GUEST, пароль пустой.
4. Выберите один из двух способов сетевого доступа ниже. Затем запустите симуляцию.

### Private Gateway (платный Wokwi)

https://docs.wokwi.com/guides/esp32-wifi#the-private-gateway

Запустите официальный wokwigw на Mac, F1 в редакторе Wokwi → Enable Private Wokwi IoT Gateway. В main.py оставьте BASE_URL = "http://host.wokwi.internal:8080", TOKEN пустой. Туннель и Python-мост не нужны.

### Бесплатный Wokwi: временный туннель (учебные данные)

На Mac нужны Python 3 и cloudflared (например, `brew install cloudflared`). В первом терминале, из корня проекта:

```sh
export DEVICE_TOKEN="$(python3 -c 'import secrets; print(secrets.token_hex(24))')"
printf '%s\n' "$DEVICE_TOKEN"
python3 tools/device_bridge.py
```

Во втором терминале: `cloudflared tunnel --url http://127.0.0.1:8081`.
Копируйте выданный временный HTTPS URL (без завершающего /) в BASE_URL в Wokwi. Не меняйте TOKEN в коде: введите одноразовый токен из первого терминала в Serial Monitor при запуске (Enter). При необходимости `serialMonitor.display` = `terminal` в diagram.json. Не включайте токен в скриншоты. Не публикуйте его и не используйте производственные данные: публичный шлюз Wokwi мониторится, MicroPython requests может не проверять сертификат сервера. Это временный демонстрационный доступ, не промышленная защита. Не открывайте туннель напрямую на 8080 или MySQL. Мост слушает localhost:8081 и пропускает только GET /api/device/control и POST /api/state с X-Device-Token. После демонстрации Ctrl+C в обоих терминалах; при следующем запуске новый токен и новый URL. Публичный URL не коммитьте, в firmware/main.py оставьте исходный адрес.

## API и поведение

- GET /api/status — последний фактический STATE из MySQL (может быть старым).
- POST /api/mode {"mode":"MANUAL"} — записать REQUEST_MODE, сбросить запрошенную ручную тревогу; ответ содержит последний фактический STATE.
- POST /api/alarm {"enabled":true} — REQUEST_ALARM, только когда запрошен MANUAL.
- GET /api/device/control — запрошенные mode, manual_alarm_on, online. Настройки восстанавливаются из новых записей REQUEST_MODE/REQUEST_ALARM; старые команды ЛР-6 не воспроизводятся.
- POST /api/state — полный STATE, все 12 полей. Принимает снимок ESP32, записывает в states, обновляет признак связи. Устройство считается онлайн 20 секунд после последнего успешно сохранённого снимка.
- GET /api/history?limit=30 и GET /api/commands?limit=20 — журналы.
- POST /api/machine и POST /api/reset отключены (409): вход меняется в Wokwi; перезапуск ESP32 обнуляет её счётчики, но не историю БД.

ESP32 запрашивает настройки примерно каждые 2 с, публикует состояние каждые 5 с и при существенных изменениях (не чаще 1 с). Светодиоды управляются локально. Сеть синхронная, поэтому при задержках HTTP возможны паузы в опросе датчика и мигании; это учебный прототип. Веб-интерфейс показывает снимки выходов, не гарантирует отображение каждой фазы мигания. Если связь пропадает, последнее состояние остаётся в БД и помечается как устаревшее. Запросы режима сохраняются отдельно от телеметрии; совпадение запрошенного и фактического состояния не является уникальным ACK конкретной команды. При отключении сервера ESP32 сохраняет последнюю применённую настройку до восстановления связи или перезапуска. Сброс счётчиков при перезапуске ESP32 ожидаем.

## Проверка

- Wokwi: Wi-Fi connected, IP; POST state: 200 OK; изменение освещённости 1 / 1000 лк; IDLE/RUNNING на веб-панели; 10 секунд простоя в AUTO.
- Web: MANUAL, ручная тревога, DEMO, AUTO. В Wokwi должно появиться Command received; фактический STATE обновится после POST.
- Postman: GET /api/status, GET /api/device/control, GET /api/history?limit=10, GET /api/commands?limit=10.
- Остановите симуляцию: через 20 секунд UI покажет отсутствие связи; счётчики не растут на сервере.
- `mvn test` — тесты H2 и оставшиеся модульные тесты DeviceSimulator из ЛР-6. Реальный запуск MySQL/Wokwi проверяется отдельно.
