# MachineMonitor — ЛР-6 (Java + MySQL + AJAX)

Продолжение ЛР-5. Java 21, Spring Boot 3.5, Maven, JdbcTemplate, MySQL 8.4, JavaScript Fetch API.
ESP32 пока не подключена: источником данных остаётся серверный DeviceSimulator.

## Запуск

1. Запустите Docker Desktop. В корне проекта: `cp .env.example .env`. Замените значения в `.env` на собственные локальные пароли (для простоты используйте буквы и цифры). Не публикуйте `.env`.
2. `docker compose up -d --wait` и `docker compose ps`. БД `iot_system` и пользователь `machine_monitor` создаются при первом запуске с пустым томом. Порт 3306 должен быть свободен.
3. В IntelliJ IDEA откройте Run → Edit Configurations для MachineMonitorApplication, укажите JDK 21 и Environment variables: `DB_PASSWORD=ваш_пароль_из_.env`. При необходимости задайте DB_URL, DB_USERNAME. IDEA не обязана автоматически читать `.env`.
4. Запустите MachineMonitorApplication, откройте http://localhost:8080/. Для запуска из терминала вместо IDEA: `set -a; source ./.env; set +a; mvn spring-boot:run` (zsh/bash).
5. Spring Boot создаёт таблицы из `schema.sql`. При первом запуске автоматически добавляются CNC-01 и начальный STATE. Старый `data/state.json` оставлен как пример из ЛР-5, не используется и не импортируется автоматически.

## Хранение

- `devices` — идентификатор и название устройства; `states` — снимки STATE и время записи; `commands` — успешно выполненные команды, значения, время.
- GET /api/status читает последнюю запись по id. При изменении снимка добавляется новая строка; одинаковые снимки не дублируются фоновым таймером. Команды всегда фиксируются со снимком в одной транзакции. Частые изменения счётчиков и мигание создают частые записи: это учебная реализация без очистки истории.
- Сброс статистики не удаляет историю; он записывает команду RESET и новый снимок. При рестарте сервера целые секунды восстанавливаются из БД; время выключения не учитывается.
- История сохраняется в Docker-томе. `docker compose stop` останавливает БД, `docker compose up -d --wait` запускает вновь. `docker compose down -v` удалит данные — не используйте для обычной остановки.

## API

| Метод | URL | Тело / назначение |
| --- | --- | --- |
| GET | /api/status | Последний STATE из MySQL |
| POST | /api/mode | {"mode":"MANUAL"} (AUTO, MANUAL, DEMO) |
| POST | /api/machine | {"running":false} — имитация датчика |
| POST | /api/alarm | {"enabled":true} — только MANUAL |
| POST | /api/reset | Сброс счётчиков (без удаления истории) |
| POST | /api/state | Полный STATE (все 12 полей); тестовый импорт снимка для CNC-01, симулятор продолжает работу от этого состояния |
| GET | /api/history?limit=30 | Массив записей с id, recorded_at, state |
| GET | /api/commands?limit=20 | Массив записей с id, recorded_at, device_id, command, value |

POST с телом требует Content-Type: application/json. Неверный режим/limit/STATE — 400; ручное управление не в MANUAL — 409. Лимит 1–200. История упорядочена от новых записей к старым; время в интерфейсе отображается в локальной зоне браузера. Состояние опрашивается каждые 250 мс, история каждые 2 с. Сервер слушает localhost, авторизации нет: только учебное использование.

## Проверка

`mvn test` — тесты симулятора и REST API, тестовая H2 в режиме MySQL (без Docker). Совместимость с настоящей MySQL проверяется отдельно запуском приложения.

В Postman: GET /api/status, POST /api/mode (MANUAL), GET /api/history, GET /api/commands. Проверьте неверный режим TEST. В браузере: AUTO, остановка на 10+ секунд, запуск, MANUAL + сигнализация, DEMO, обновление страницы. После перезапуска Spring Boot история и накопленные данные должны сохраниться.

SQL-консоль: `docker compose exec mysql mysql -u machine_monitor -p iot_system` (введите DB_PASSWORD).

```sql
SHOW TABLES;
SELECT * FROM devices;
SELECT id, mode, machine_status, work_time_seconds, idle_time_seconds, alarm_on, recorded_at FROM states ORDER BY id DESC LIMIT 10;
SELECT * FROM commands ORDER BY id DESC LIMIT 10;
```
