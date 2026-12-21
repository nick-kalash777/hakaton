# Примеры запросов и ответов

Последовательный прогон сценариев на чистой базе. Тела запросов лежат в папке [examples](../examples).

## 1. Создание вакансии и кандидата

**Компания C1 создаёт вакансию**

```powershell
curl.exe -sS -X POST -H "X-Role: company" -H "X-Company-Id: C1" -H "Content-Type: application/json" -d "@examples/vacancy.json" http://localhost:8080/vacancies
```

Ответ `201`:

```json
{
  "vacancy_id": "V3",
  "company_id": "C1",
  "title": "Go-разработчик",
  "specialization": "Go",
  "min_experience_years": 2,
  "salary_budget_max": 180000.5,
  "status": "open"
}
```

**Рекрутер создаёт кандидата**

```powershell
curl.exe -sS -X POST -H "X-Role: recruiter" -H "Content-Type: application/json" -d "@examples/candidate.json" http://localhost:8080/candidates
```

Ответ `201`:

```json
{
  "candidate_id": "K4",
  "name": "Мария",
  "specialization": "go",
  "experience_years": 3,
  "salary_expectation": 170000
}
```

**Пустое название отклоняется**

```powershell
curl.exe -sS -X POST -H "X-Role: company" -H "X-Company-Id: C1" -H "Content-Type: application/json" -d "@examples/vacancy-invalid.json" http://localhost:8080/vacancies
```

Ответ `400`:

```json
{
  "error": {
    "code": "validation_error",
    "message": "Поле title обязательно и не может быть пустым"
  }
}
```

**Дробный опыт отклоняется**

```powershell
curl.exe -sS -X POST -H "X-Role: recruiter" -H "Content-Type: application/json" -d "@examples/candidate-invalid.json" http://localhost:8080/candidates
```

Ответ `400`:

```json
{
  "error": {
    "code": "validation_error",
    "message": "Поле experience_years имеет некорректный тип или значение"
  }
}
```

**Просмотр карточек вакансии и кандидата**

```powershell
curl.exe -sS -H "X-Role: company" -H "X-Company-Id: C1" http://localhost:8080/vacancies/V3
curl.exe -sS -H "X-Role: recruiter" http://localhost:8080/candidates/K4
```

Ответы `200` совпадают с телами, возвращёнными при создании.

**Список доступных вакансий (компания C1 видит только свои)**

```powershell
curl.exe -sS -H "X-Role: company" -H "X-Company-Id: C1" http://localhost:8080/vacancies
```

Ответ `200`:

```json
[
  {"vacancy_id": "V1", "company_id": "C1", "title": "Java-разработчик", "specialization": "Java", "min_experience_years": 3, "salary_budget_max": 200000, "status": "open"},
  {"vacancy_id": "V3", "company_id": "C1", "title": "Go-разработчик", "specialization": "Go", "min_experience_years": 2, "salary_budget_max": 180000.5, "status": "open"}
]
```

## 2. Подбор кандидатов

**Вакансия V1: K1 — 3 балла, K2 и K4 — по 2, K3 — 0**

```powershell
curl.exe -sS -H "X-Role: recruiter" http://localhost:8080/vacancies/V1/matches
```

Ответ `200`:

```json
[
  {"candidate": {"candidate_id": "K1", "name": "Иван", "specialization": "Java", "experience_years": 4, "salary_expectation": 180000}, "score": 3, "criteria": [{"criterion": "specialization", "score": 1, "explanation": "Специализация совпадает: Java"}, {"criterion": "experience", "score": 1, "explanation": "Опыта достаточно: минимум 3, у кандидата 4"}, {"criterion": "salary", "score": 1, "explanation": "Ожидания в пределах бюджета: бюджет 200000, ожидания 180000"}]},
  {"candidate": {"candidate_id": "K2", "name": "Анна", "specialization": "Java", "experience_years": 1, "salary_expectation": 190000}, "score": 2, "criteria": [{"criterion": "specialization", "score": 1, "explanation": "Специализация совпадает: Java"}, {"criterion": "experience", "score": 0, "explanation": "Опыта недостаточно: минимум 3, у кандидата 1"}, {"criterion": "salary", "score": 1, "explanation": "Ожидания в пределах бюджета: бюджет 200000, ожидания 190000"}]},
  {"candidate": {"candidate_id": "K4", "name": "Мария", "specialization": "go", "experience_years": 3, "salary_expectation": 170000}, "score": 2, "criteria": [{"criterion": "specialization", "score": 0, "explanation": "Специализации различаются: требуется Java, у кандидата go"}, {"criterion": "experience", "score": 1, "explanation": "Опыта достаточно: минимум 3, у кандидата 3"}, {"criterion": "salary", "score": 1, "explanation": "Ожидания в пределах бюджета: бюджет 200000, ожидания 170000"}]},
  {"candidate": {"candidate_id": "K3", "name": "Олег", "specialization": "QA", "experience_years": 1, "salary_expectation": 230000}, "score": 0, "criteria": [{"criterion": "specialization", "score": 0, "explanation": "Специализации различаются: требуется Java, у кандидата QA"}, {"criterion": "experience", "score": 0, "explanation": "Опыта недостаточно: минимум 3, у кандидата 1"}, {"criterion": "salary", "score": 0, "explanation": "Ожидания превышают бюджет: бюджет 200000, ожидания 230000"}]}
]
```

**Вакансия V2: при равном балле порядок по `candidate_id`**

```powershell
curl.exe -sS -H "X-Role: recruiter" http://localhost:8080/vacancies/V2/matches
```

Ответ `200`: порядок `K1` (1), `K3` (1), `K4` (1), `K2` (0).

## 3. Предложение кандидатуры и защита от дубликата

```powershell
curl.exe -sS -X POST -H "X-Role: recruiter" -H "Content-Type: application/json" -d "@examples/proposal-v1-k1.json" http://localhost:8080/applications
```

Ответ `201`:

```json
{
  "application_id": "A1",
  "vacancy_id": "V1",
  "candidate_id": "K1",
  "status": "proposed"
}
```

**Компания C1 просматривает предложения по V1**

```powershell
curl.exe -sS -H "X-Role: company" -H "X-Company-Id: C1" http://localhost:8080/vacancies/V1/applications
```

Ответ `200`:

```json
[
  {"application_id": "A1", "status": "proposed", "candidate": {"candidate_id": "K1", "name": "Иван", "specialization": "Java", "experience_years": 4, "salary_expectation": 180000}}
]
```

**Повторное предложение K1 на V1**

```powershell
curl.exe -sS -X POST -H "X-Role: recruiter" -H "Content-Type: application/json" -d "@examples/proposal-v1-k1.json" http://localhost:8080/applications
```

Ответ `409`:

```json
{
  "error": {
    "code": "conflict",
    "message": "Кандидат K1 уже предложен на вакансию V1"
  }
}
```

## 4. Отклонение предложения

```powershell
curl.exe -sS -X POST -H "X-Role: recruiter" -H "Content-Type: application/json" -d "@examples/proposal-v1-k2.json" http://localhost:8080/applications
```

Ответ `201`: создана кандидатура `A2` в статусе `proposed`.

**Отказ без причины (`400`)**

```powershell
curl.exe -sS -X POST -H "X-Role: company" -H "X-Company-Id: C1" -H "Content-Type: application/json" -d "@examples/rejection-empty.json" http://localhost:8080/applications/A2/reject
```

```json
{
  "error": {
    "code": "validation_error",
    "message": "Поле reason обязательно и не может быть пустым"
  }
}
```

**Отказ с причиной (`200`) и проверка истории**

```powershell
curl.exe -sS -X POST -H "X-Role: company" -H "X-Company-Id: C1" -H "Content-Type: application/json" -d "@examples/rejection.json" http://localhost:8080/applications/A2/reject
curl.exe -sS -H "X-Role: company" -H "X-Company-Id: C1" http://localhost:8080/applications/A2/history
```

Ответ `reject` (`200`):

```json
{"application_id": "A2", "vacancy_id": "V1", "candidate_id": "K2", "status": "rejected"}
```

Ответ истории (`200`):

```json
[
  {"from_status": null, "to_status": "proposed", "actor_role": "recruiter", "reason": null, "changed_at": "2026-12-14T12:10:05.112Z"},
  {"from_status": "proposed", "to_status": "rejected", "actor_role": "company", "reason": "Недостаточно опыта", "changed_at": "2026-12-14T12:10:21.480Z"}
]
```

## 5. Недопустимый переход (`proposed` → `offer_confirmed`)

```powershell
curl.exe -sS -X POST -H "X-Role: company" -H "X-Company-Id: C1" http://localhost:8080/applications/A1/confirm-offer
```

Ответ `409`:

```json
{
  "error": {
    "code": "conflict",
    "message": "Кандидатура A1 в статусе proposed, для операции нужен статус accepted"
  }
}
```

## 6. Принятие предложения, подтверждение офера и чек-лист

```powershell
curl.exe -sS -X POST -H "X-Role: company" -H "X-Company-Id: C1" http://localhost:8080/applications/A1/accept
curl.exe -sS -X POST -H "X-Role: company" -H "X-Company-Id: C1" http://localhost:8080/applications/A1/confirm-offer
curl.exe -sS -H "X-Role: recruiter" http://localhost:8080/applications/A1/checklist
```

Ответ `accept` (`200`):

```json
{"application_id": "A1", "vacancy_id": "V1", "candidate_id": "K1", "status": "accepted"}
```

Ответ `confirm-offer` (`200`):

```json
{"application_id": "A1", "vacancy_id": "V1", "candidate_id": "K1", "status": "offer_confirmed"}
```

Ответ чек-листа (`200`):

```json
[
  {"item_code": "work_permit", "item_name": "разрешение на работу", "completed": false},
  {"item_code": "visa", "item_name": "виза", "completed": false},
  {"item_code": "housing", "item_name": "жильё", "completed": false},
  {"item_code": "settlement", "item_name": "первичное обустройство", "completed": false}
]
```

Повторный `POST /applications/A1/confirm-offer` вернёт `409` без изменения истории и чек-листа.

## 7. Раннее закрытие вакансии (`409`)

```powershell
curl.exe -sS -X POST -H "X-Role: recruiter" http://localhost:8080/vacancies/V1/close
```

Ответ `409`:

```json
{
  "error": {
    "code": "conflict",
    "message": "Вакансию можно закрыть только после выхода кандидата на работу"
  }
}
```

## 8. Выход на работу, закрытие вакансии и заморозка статусов

```powershell
curl.exe -sS -X POST -H "X-Role: recruiter" http://localhost:8080/applications/A1/start
curl.exe -sS -X POST -H "X-Role: recruiter" http://localhost:8080/vacancies/V1/close
```

Ответ `start` (`200`):

```json
{"application_id": "A1", "vacancy_id": "V1", "candidate_id": "K1", "status": "started"}
```

Ответ `close` (`200`):

```json
{"vacancy_id": "V1", "company_id": "C1", "title": "Java-разработчик", "specialization": "Java", "min_experience_years": 3, "salary_budget_max": 200000, "status": "closed"}
```

Попытка предложить кандидата на закрытую `V1` вернёт `409`:

```powershell
curl.exe -sS -X POST -H "X-Role: recruiter" -H "Content-Type: application/json" -d "@examples/proposal-v1-k3.json" http://localhost:8080/applications
```

```json
{
  "error": {
    "code": "conflict",
    "message": "Вакансия V1 закрыта"
  }
}
```

## 9. Отметка чек-листа после закрытия вакансии

```powershell
curl.exe -sS -X PATCH -H "X-Role: recruiter" -H "Content-Type: application/json" -d "@examples/completed.json" http://localhost:8080/applications/A1/checklist/visa
```

Ответ `200`:

```json
{
  "item_code": "visa",
  "item_name": "виза",
  "completed": true
}
```

Повторный `PATCH` также вернёт `200`, дубликаты в чек-листе не появляются.

## 10. Проверка прав доступа (`403`)

```powershell
curl.exe -sS -H "X-Role: company" -H "X-Company-Id: C2" http://localhost:8080/vacancies/V1
curl.exe -sS -H "X-Role: company" -H "X-Company-Id: C1" http://localhost:8080/candidates/K3
curl.exe -sS -X POST -H "X-Role: recruiter" http://localhost:8080/applications/A1/accept
curl.exe -sS -H "X-Role: company" -H "X-Company-Id: C2" http://localhost:8080/vacancies/V2/matches
```

Все четыре запроса отклоняются с кодом `403` (`"code": "forbidden"`).

## 11. Сводная аналитика

**Рекрутер (все данные):**

```powershell
curl.exe -sS -H "X-Role: recruiter" http://localhost:8080/analytics/summary
```

```json
{
  "vacancies": {"open": 2, "closed": 1},
  "applications": {"proposed": 0, "accepted": 0, "rejected": 1, "offer_confirmed": 0, "started": 1}
}
```

**Компания C2 (только свои вакансии и кандидатуры):**

```powershell
curl.exe -sS -H "X-Role: company" -H "X-Company-Id: C2" http://localhost:8080/analytics/summary
```

```json
{
  "vacancies": {"open": 1, "closed": 0},
  "applications": {"proposed": 0, "accepted": 0, "rejected": 0, "offer_confirmed": 0, "started": 0}
}
```

## 12. Дополнительные задания

**Количество предложений по вакансиям:**

```powershell
curl.exe -sS -H "X-Role: recruiter" http://localhost:8080/analytics/vacancies
```

```json
[
  {"vacancy_id": "V1", "title": "Java-разработчик", "applications_count": 2},
  {"vacancy_id": "V2", "title": "QA-инженер", "applications_count": 0},
  {"vacancy_id": "V3", "title": "Go-разработчик", "applications_count": 0}
]
```

**Выгрузка кандидатур по V1 в CSV:**

```powershell
curl.exe -sS -H "X-Role: recruiter" http://localhost:8080/vacancies/V1/applications/csv
```

```csv
"application_id","candidate_id","candidate_name","status"
"A1","K1","Иван","started"
"A2","K2","Анна","rejected"
```

## 13. Сохранность после перезапуска

После перезапуска сервиса (`java -jar target/hiring-service.jar`) запросы `GET /vacancies`, `GET /applications/A1/history` и `GET /applications/A1/checklist` вернут те же данные.

## 14. Независимая проверка переходов после закрытия

Здесь A2 остаётся в `proposed`. Для этого сценария остановите предыдущий процесс и запустите сервис из корня проекта в отдельном окне PowerShell с новым файлом БД:

```powershell
$env:DB_PATH = "data/freeze-$([guid]::NewGuid()).db"
java -jar target/hiring-service.jar
```

В другом окне из корня проекта создайте две кандидатуры и подтвердите офер только для A1:

```powershell
curl.exe -sS -X POST -H "X-Role: recruiter" -H "Content-Type: application/json" -d "@examples/proposal-v1-k1.json" http://localhost:8080/applications
curl.exe -sS -X POST -H "X-Role: recruiter" -H "Content-Type: application/json" -d "@examples/proposal-v1-k2.json" http://localhost:8080/applications
curl.exe -sS -X POST -H "X-Role: company" -H "X-Company-Id: C1" http://localhost:8080/applications/A1/accept
curl.exe -sS -X POST -H "X-Role: company" -H "X-Company-Id: C1" http://localhost:8080/applications/A1/confirm-offer
curl.exe -sS -X PATCH -H "X-Role: recruiter" -H "Content-Type: application/json" -d "@examples/completed.json" http://localhost:8080/applications/A1/checklist/visa
curl.exe -sS -H "X-Role: company" -H "X-Company-Id: C1" http://localhost:8080/applications/A2/history
```

Ожидаются два `201`, затем четыре `200`. У A1 статус `offer_confirmed`, `visa.completed=true`. Сохраните ответ истории A2: одно событие `null → proposed` от `recruiter`.

```powershell
curl.exe -sS -X POST -H "X-Role: recruiter" http://localhost:8080/applications/A1/start
curl.exe -sS -X POST -H "X-Role: recruiter" http://localhost:8080/vacancies/V1/close
curl.exe -sS -i -X POST -H "X-Role: company" -H "X-Company-Id: C1" http://localhost:8080/applications/A2/accept
```

Выход и закрытие успешны (`200`). Принятие A2 было бы допустимо на открытой вакансии, но теперь возвращает `409`:

```json
{"error":{"code":"conflict","message":"Вакансия V1 закрыта"}}
```

Проверьте состояние после ошибки и повторите отметку визы:

```powershell
curl.exe -sS -H "X-Role: company" -H "X-Company-Id: C1" http://localhost:8080/vacancies/V1/applications
curl.exe -sS -H "X-Role: company" -H "X-Company-Id: C1" http://localhost:8080/applications/A2/history
curl.exe -sS -H "X-Role: recruiter" http://localhost:8080/applications/A1/checklist
curl.exe -sS -X PATCH -H "X-Role: recruiter" -H "Content-Type: application/json" -d "@examples/completed.json" http://localhost:8080/applications/A1/checklist/visa
curl.exe -sS -H "X-Role: recruiter" http://localhost:8080/applications/A1/checklist
```

Все ответы — `200`. В списке A1 — `started`, A2 — `proposed`. История A2 совпадает с исходной, включая `changed_at`. Оба ответа чек-листа одинаковы: четыре пункта, только `visa` отмечен.
