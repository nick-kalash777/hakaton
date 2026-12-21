# Bridge360 — сервис сопровождения найма

Бэкенд-сервис для кейса Bridge360: ведение вакансий, подбор кандидатов, согласование и подтверждение офера, чек-лист релокации, выход на работу, закрытие вакансии и аналитика.

Стек: Java 17, встроенный `HttpServer`, Jackson, SQLite (`sqlite-jdbc`), JUnit.

## Документация

- [docs/architecture.md](docs/architecture.md) — архитектура, структура пакетов, схема БД и транзакции
- [docs/api.md](docs/api.md) — маршруты, роли, форматы запросов/ответов и ошибки
- [docs/examples.md](docs/examples.md) — пошаговые примеры запросов и ответов
- [docs/report.md](docs/report.md) — отчёт по реализации, тестам и ограничениям

## Требования

- **JDK 17** или выше.

Отдельно ставить Maven или СУБД не нужно: в проекте есть Maven Wrapper (`mvnw`), база работает на встроенном SQLite.

## Сборка и запуск

Windows (PowerShell):

```powershell
.\mvnw.cmd clean package
java -jar target/hiring-service.jar
```

Linux / macOS:

```bash
./mvnw clean package
java -jar target/hiring-service.jar
```

Сервис запускается на `http://localhost:8080`. Также можно открыть проект в IntelliJ IDEA и запустить `ru.hackathon.hiring.Main`.

## База данных и конфигурация

При первом запуске создаётся `data/hiring.db`, применяются [schema.sql](src/main/resources/schema.sql) и стартовые данные из [seed.sql](src/main/resources/seed.sql). При перезапусках данные сохраняются. Для нового прогона остановите сервис и укажите в `DB_PATH` новое имя файла.

| Переменная | По умолчанию | Описание |
|---|---|---|
| `PORT` | `8080` | Порт HTTP-сервера |
| `DB_PATH` | `data/hiring.db` | Путь к файлу SQLite |

## Стартовые данные

- **Компании:** `C1` (Альфа), `C2` (Бета)
- **Вакансии:**
  - `V1` — `C1`, Java-разработчик (`Java`, опыт от 3 лет, бюджет `200000`, `open`)
  - `V2` — `C2`, QA-инженер (`QA`, опыт от 2 лет, бюджет `150000`, `open`)
- **Кандидаты:**
  - `K1` — Иван (`Java`, 4 года, `180000`)
  - `K2` — Анна (`Java`, 1 год, `190000`)
  - `K3` — Олег (`QA`, 1 год, `230000`)

Новые записи получают следующие ID: `V3`, `K4`, `A1`.

## Быстрая проверка

Быстрая проверка закрывает V1. Для неё и для [подробных сценариев](docs/examples.md) нужны **разные чистые БД**. Остановите предыдущий процесс (`Ctrl+C`) и запустите собранный JAR из корня проекта с новым файлом:

```powershell
# Windows PowerShell
$env:DB_PATH = "data/quick-$([guid]::NewGuid()).db"
java -jar target/hiring-service.jar
```

```bash
# macOS / Linux
DB_PATH="$(mktemp -d)/quick.db" java -jar target/hiring-service.jar
```

В другом терминале из корня проекта выполните запросы ниже. На macOS/Linux замените `curl.exe` на `curl`. Роль передаётся в заголовках `X-Role` (`recruiter` или `company`) и `X-Company-Id` (для `company`). Примеры JSON лежат в папке [examples](examples).

На чистой базе предложение вернёт `201` и `application_id` со значением `A1`. На существующей базе используйте фактический `application_id` из ответа вместо `A1`. При `409` начните с новой базы, чтобы не изменить другую кандидатуру.

```powershell
curl.exe -sS -H "X-Role: recruiter" http://localhost:8080/vacancies/V1/matches
curl.exe -sS -X POST -H "X-Role: recruiter" -H "Content-Type: application/json" -d "@examples/proposal-v1-k1.json" http://localhost:8080/applications
curl.exe -sS -X POST -H "X-Role: company" -H "X-Company-Id: C1" http://localhost:8080/applications/A1/accept
curl.exe -sS -X POST -H "X-Role: company" -H "X-Company-Id: C1" http://localhost:8080/applications/A1/confirm-offer
curl.exe -sS -H "X-Role: recruiter" http://localhost:8080/applications/A1/checklist
curl.exe -sS -X POST -H "X-Role: recruiter" http://localhost:8080/applications/A1/start
curl.exe -sS -X POST -H "X-Role: recruiter" http://localhost:8080/vacancies/V1/close
```

Полный набор сценариев (отказы, ошибки доступа, аналитика, CSV) — в [docs/examples.md](docs/examples.md) (рассчитан на чистую БД).

## Тесты

```powershell
.\mvnw.cmd test
```

```bash
./mvnw test
```

В проекте 157 тестов. Интеграционные тесты запускают сервер на случайном порту с временной БД и не затрагивают `data/hiring.db`.
