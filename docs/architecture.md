# Архитектура проекта

## Структура пакетов

Код в `ru.hackathon.hiring` разбит на четыре слоя:

```mermaid
flowchart TD
    client["HTTP-клиент (curl / Postman)"] --> http
    subgraph app["ru.hackathon.hiring"]
        http["http: маршруты, заголовки ролей, JSON/CSV, ошибки"] --> service
        service["service: бизнес-логика, валидация, права, транзакции"] --> domain
        service --> persistence
        persistence["persistence: Database (SQLite) и JDBC-репозитории"] --> domain
    end
    persistence --> db[("SQLite (файл на диске)")]
```

- **`ru.hackathon.hiring`** — точка входа `Main` и сборка зависимостей в `HiringApplication`.
- **`domain`** — модели (`Vacancy`, `Candidate`, `JobApplication`, `ChecklistItem`, `HistoryEntry`, `Actor`), переходы статусов (`ApplicationTransition`), подбор кандидатов (`CandidateMatcher`) и исключения (`ValidationException`, `ForbiddenException`, `NotFoundException`, `ConflictException`).
- **`service`** — сценарии, валидация (`Validation`), проверка доступа компаний и границы транзакций: `VacancyService`, `CandidateService`, `ApplicationService`, `AnalyticsService`, `CompanyService`.
- **`persistence`** — `Database` (подключения, транзакции, инициализация БД) и репозитории: `CompanyRepository`, `VacancyRepository`, `CandidateRepository`, `ApplicationRepository`, `AnalyticsRepository`.
- **`http`** — `ApiServer` на встроенном `HttpServer`, `Route`, `ActorResolver`, `JsonCodec`, `CsvCodec`, `ErrorMapper` и маршруты (`VacancyRoutes`, `CandidateRoutes`, `ApplicationRoutes`, `AnalyticsRoutes`).

## Обработка HTTP-запроса

1. `ApiServer` читает тело запроса (лимит 1 МБ) и ищет маршрут по пути и методу (`404` / `405`).
2. `ActorResolver` проверяет `X-Role` и `X-Company-Id` (`400`) и существование компании в БД (`403`).
3. Проверяется роль для выбранного маршрута (`403`).
4. Разбирается JSON-тело (`400` при ошибке).
5. Сервис открывает транзакцию, проверяет наличие сущностей (`404`), права компании (`403`), поля (`400`) и допустимость перехода (`409`), после чего сохраняет изменения.

## Статусы кандидатуры

```mermaid
stateDiagram-v2
    [*] --> proposed: recruiter предлагает
    proposed --> accepted: company принимает
    proposed --> rejected: company отклоняет с причиной
    accepted --> offer_confirmed: company подтверждает офер + чек-лист
    offer_confirmed --> started: recruiter фиксирует выход
    rejected --> [*]
    started --> [*]
```

Допустимые переходы описаны в `ApplicationTransition` и проверяются в `JobApplication.apply(...)`. После закрытия вакансии новые предложения и смена статусов её кандидатур запрещены (`409`), но с уже созданным чек-листом рекрутер может продолжать работу.

## Модель данных

```mermaid
erDiagram
    companies ||--o{ vacancies : "владеет"
    vacancies ||--o{ applications : "получает"
    candidates ||--o{ applications : "предложен"
    applications ||--|{ application_history : "история"
    applications ||--o{ relocation_items : "чек-лист"
    companies {
        text company_id PK
        text name
    }
    vacancies {
        text vacancy_id PK
        text company_id FK
        text title
        text specialization
        integer min_experience_years
        text salary_budget_max
        text status
    }
    candidates {
        text candidate_id PK
        text name
        text specialization
        integer experience_years
        text salary_expectation
    }
    applications {
        text application_id PK
        text vacancy_id FK
        text candidate_id FK
        text status
    }
    application_history {
        integer id PK
        text application_id FK
        text from_status
        text to_status
        text actor_role
        text reason
        text changed_at
    }
    relocation_items {
        text application_id PK
        text item_code PK
        text item_name
        integer completed
        integer sort_order
    }
```

Ограничения продублированы в [schema.sql](../src/main/resources/schema.sql): внешние ключи, `UNIQUE (vacancy_id, candidate_id)`, составной PK `(application_id, item_code)` для чек-листа, `CHECK` на статусы, роли и коды пунктов, а также индексы по внешним ключам.

## База данных и транзакции

- SQLite работает в режиме `WAL` с `foreign_keys=ON` и `busy_timeout=5000`.
- Чтение идёт в `DEFERRED`-транзакциях, запись — в `BEGIN IMMEDIATE` (чтобы параллельные записи не ловили deadlock).
- При подтверждении офера смена статуса на `offer_confirmed`, запись в `application_history` и создание 4 пунктов `relocation_items` выполняются в одной транзакции.
- Суммы хранятся в `TEXT` через `BigDecimal.toString()` и сравниваются через `compareTo`. SQLite проверяет формат числа и наличие ненулевой цифры в положительной мантиссе без преобразования в `REAL`.
- Ограничения `CHECK` проверяют целочисленный тип и диапазон опыта Java `int`, непустые текстовые поля и обязательную причину для `rejected`. Набор пробельных символов соответствует `TextNormalizer`. Карточки и решения следует создавать через API: оно дополнительно проверяет доступ, переходы и совместимость чисел с `BigDecimal`.
- При первом открытии прежней базы (`PRAGMA user_version = 0`) сервис переносит компании, вакансии, кандидатов, историю и пункты в таблицы с новыми ограничениями. Идентификаторы и связи сохраняются. Перенос и установка версии `1` происходят в одной транзакции с проверкой внешних ключей при фиксации. Если старые данные нарушают ограничения, запуск прерывается с откатом миграции.
- Новые ID (`V*`, `K*`, `A*`) выдаются внутри write-транзакции как максимальный номер + 1.
