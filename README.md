# MachineMonitor — ЛР-5 (Java)

Java 21, Spring Boot 3.5, Maven. Запуск из корня проекта: `mvn spring-boot:run`.
Откройте http://localhost:8080/ (не index.html через Finder).
В IntelliJ IDEA откройте pom.xml, выберите JDK 21 и запустите MachineMonitorApplication.
Рабочая директория — корень проекта. Если порт занят: `mvn spring-boot:run -Dspring-boot.run.arguments=--server.port=8081`.

## API
- GET /api/status — чтение data/state.json.
- POST /api/mode — {"mode":"MANUAL"} (AUTO, MANUAL, DEMO).
- POST /api/machine — {"running":false} — имитатор сигнала датчика.
- POST /api/alarm — {"enabled":true} — только MANUAL.
- POST /api/reset — сброс тестовых данных.

POST с телом требует Content-Type: application/json. Неверный mode — 400; ручное управление не в MANUAL — 409.
Все успешные ответы содержат полный STATE. Сервер обновляет имитатор каждые 250 мс, записывает изменённые снимки в файл и отдаёт их браузеру. Файл не редактировать вручную во время работы. Состояние и целые секунды восстанавливаются при перезапуске; время выключенного сервера не учитывается.
Wokwi и физическая ESP32 пока не подключены. Сервер слушает только localhost, авторизация не предусмотрена. MySQL/PostgreSQL — следующий этап.

## Проверка
`mvn test` — тесты логики и HTTP API. В Postman отправьте GET /api/status, затем POST /api/mode с JSON и повторите GET. В браузере проверьте остановку на 10+ секунд, возобновление, MANUAL, DEMO, обновление страницы и файл data/state.json.
