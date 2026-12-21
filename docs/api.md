# Описание API

Базовый URL: `http://localhost:8080`.
Формат запросов и ответов — JSON в UTF-8 (`snake_case`), кроме выгрузки CSV. Примеры запросов и ответов — в [examples.md](examples.md).

В пути допускается процентное кодирование букв ASCII, цифр и `-._~`: `/vacancies/%561` эквивалентен `/vacancies/V1`. Закодированный `/` (`%2F`) не разделяет сегменты пути.

## Роли и заголовки

| Заголовок | Значение |
|---|---|
| `X-Role` | `recruiter` или `company` (обязателен) |
| `X-Company-Id` | ID компании, например `C1` (обязателен при `X-Role: company`) |

Каждый из этих заголовков допускается только один раз. Повтор заголовка или список значений через запятую возвращает `400`, даже если значения совпадают.

## Эндпоинты

«Владелец» — компания, которой принадлежит вакансия.

| Метод и путь | Операция | Доступ | Успех | Ошибки |
|---|---|---|---|---|
| `POST /vacancies` | Создать вакансию | `company` | `201` | `400`, `403` |
| `GET /vacancies` | Список доступных вакансий | `recruiter` (все), `company` (свои) | `200` | `400`, `403` |
| `GET /vacancies/{id}` | Карточка вакансии | `recruiter`, владелец | `200` | `400`, `403`, `404` |
| `GET /vacancies/{id}/matches` | Подбор кандидатов по открытой вакансии | `recruiter` | `200` | `400`, `403`, `404`, `409` |
| `GET /vacancies/{id}/applications` | Предложенные кандидатуры по вакансии | `recruiter`, владелец | `200` | `400`, `403`, `404` |
| `GET /vacancies/{id}/applications/csv` | Выгрузка кандидатур в CSV (доп.) | `recruiter`, владелец | `200` | `400`, `403`, `404` |
| `POST /vacancies/{id}/close` | Закрыть вакансию | `recruiter` | `200` | `400`, `403`, `404`, `409` |
| `POST /candidates` | Создать кандидата | `recruiter` | `201` | `400`, `403` |
| `GET /candidates/{id}` | Карточка кандидата | `recruiter`; `company` — только предложенного ей | `200` | `400`, `403`, `404` |
| `POST /applications` | Предложить кандидата на вакансию | `recruiter` | `201` | `400`, `403`, `404`, `409` |
| `POST /applications/{id}/accept` | Принять предложение | владелец | `200` | `400`, `403`, `404`, `409` |
| `POST /applications/{id}/reject` | Отклонить предложение | владелец | `200` | `400`, `403`, `404`, `409` |
| `POST /applications/{id}/confirm-offer` | Подтвердить офер и создать чек-лист | владелец | `200` | `400`, `403`, `404`, `409` |
| `POST /applications/{id}/start` | Зафиксировать выход на работу | `recruiter` | `200` | `400`, `403`, `404`, `409` |
| `GET /applications/{id}/history` | История решений и переходов | `recruiter`, владелец | `200` | `400`, `403`, `404` |
| `GET /applications/{id}/checklist` | Чек-лист релокации (до офера пустой массив) | `recruiter` | `200` | `400`, `403`, `404` |
| `PATCH /applications/{id}/checklist/{item_code}` | Отметить пункт чек-листа | `recruiter` | `200` | `400`, `403`, `404`, `409` |
| `GET /analytics/summary` | Сводка по текущим статусам | `recruiter` (все), `company` (свои) | `200` | `400`, `403` |
| `GET /analytics/vacancies` | Число предложений по вакансиям (доп.) | `recruiter` (все), `company` (свои) | `200` | `400`, `403` |

## Поля запросов

| Эндпоинт | Обязательные поля |
|---|---|
| `POST /vacancies` | `title`, `specialization` — непустые строки; `min_experience_years` — целое `>= 0`; `salary_budget_max` — число `> 0`. `company_id` берётся из `X-Company-Id`. |
| `POST /candidates` | `name`, `specialization` — непустые строки; `experience_years` — целое `>= 0`; `salary_expectation` — число `> 0`. |
| `POST /applications` | `vacancy_id`, `candidate_id` — ID существующих вакансии и кандидата. |
| `POST /applications/{id}/reject` | `reason` — непустая строка. |
| `PATCH /applications/{id}/checklist/{item_code}` | `completed` — `true` или `false`. |

Бюджет и ожидания передаются числами JSON, в том числе в экспоненциальной записи, и сравниваются без округления. Крайние пробельные символы в строках (включая `U+0085`) обрезаются, лишние поля в JSON игнорируются, неверные типы (например `"3"` или `2.5` для опыта) возвращают `400`. Ключи внутри каждого JSON-объекта должны быть уникальны, в том числе во вложенных объектах.

Для `POST` на `accept`, `confirm-offer`, `start` и `close` тело можно не передавать. Если оно передано, требуется один корректный JSON-объект (например, `{}`). Повторяющиеся ключи, повреждённый JSON, `null`, массив или несколько объектов подряд приводят к `400` без изменения данных.

## Форматы ответов

- **Вакансия:** `vacancy_id`, `company_id`, `title`, `specialization`, `min_experience_years`, `salary_budget_max`, `status` (`open` | `closed`).
- **Кандидат:** `candidate_id`, `name`, `specialization`, `experience_years`, `salary_expectation`.
- **Кандидатура:** `application_id`, `vacancy_id`, `candidate_id`, `status` (`proposed` | `accepted` | `rejected` | `offer_confirmed` | `started`).
- **Кандидатура в списке по вакансии:** `application_id`, `status`, `candidate`.
- **Элемент подбора:** `candidate`, `score` (`0..3`), `criteria` — массив из 3 объектов `{criterion, score, explanation}`.
- **Запись истории:** `from_status` (`null` при создании), `to_status`, `actor_role`, `reason`, `changed_at` (ISO-8601 UTC).
- **Пункт чек-листа:** `item_code`, `item_name`, `completed`. Коды: `work_permit` («разрешение на работу»), `visa` («виза»), `housing` («жильё»), `settlement` («первичное обустройство»).
- **Сводка:** количество вакансий и кандидатур по текущим статусам. Для каждого статуса возвращается целое число, включая ноль.
- **Аналитика по вакансиям:** массив `{vacancy_id, title, applications_count}`.
- **CSV-выгрузка:** `Content-Type: text/csv; charset=utf-8`, `Content-Disposition: attachment; filename="applications-{id}.csv"`, RFC 4180, колонки `application_id`, `candidate_id`, `candidate_name`, `status`.

Пример `GET /analytics/summary` для рекрутера на чистой базе (`200`):

```json
{
  "vacancies": {"open": 2, "closed": 0},
  "applications": {"proposed": 0, "accepted": 0, "rejected": 0, "offer_confirmed": 0, "started": 0}
}
```

## Ошибки

```json
{"error": {"code": "conflict", "message": "Вакансия V1 закрыта"}}
```

| HTTP | `code` | Причина |
|---|---|---|
| `400` | `validation_error` | Неверные заголовки, битый JSON, повтор ключа, неверный тип или значение поля |
| `403` | `forbidden` | Неизвестная компания, чужая вакансия, непредложенный кандидат или запрещённая роль |
| `404` | `not_found` | Несуществующий маршрут, объект или код пункта чек-листа |
| `405` | `method_not_allowed` | Неподдерживаемый HTTP-метод (в ответе есть заголовок `Allow`) |
| `409` | `conflict` | Недопустимый переход, дубликат предложения, закрытая вакансия, раннее закрытие, правка чек-листа до офера |
| `500` | `internal_error` | Внутренняя ошибка |

Ошибочные запросы не изменяют данные в БД.

## Повторные запросы

- Повторное предложение той же пары `(vacancy_id, candidate_id)` → `409`.
- Повторное подтверждение офера → `409` (история и чек-лист не меняются).
- Повторное закрытие вакансии → `409`.
- Повторная отметка пункта чек-листа → `200` (идемпотентно).
