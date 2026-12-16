# Отчёт о реализации и тестировании

## Что реализовано

Выполнены все 13 обязательных операций и оба дополнительных задания:

- **Вакансии:** создание (`POST /vacancies`), список и карточка с учётом доступа компании (`GET /vacancies`, `GET /vacancies/{id}`), предложения по вакансии (`GET /vacancies/{id}/applications`), закрытие после выхода кандидата (`POST /vacancies/{id}/close`).
- **Кандидаты:** создание (`POST /candidates`), карточка с проверкой доступа для компаний (`GET /candidates/{id}`).
- **Подбор:** оценка по специализации, опыту и зарплате с объяснением по каждому критерию и сортировкой по убыванию балла и возрастанию `candidate_id` (`GET /vacancies/{id}/matches`).
- **Согласование и офер:** предложение (`POST /applications`), принятие (`POST /applications/{id}/accept`), отказ с причиной (`POST /applications/{id}/reject`), подтверждение офера с созданием чек-листа в одной транзакции (`POST /applications/{id}/confirm-offer`), выход на работу (`POST /applications/{id}/start`), история переходов (`GET /applications/{id}/history`).
- **Чек-лист релокации:** просмотр (`GET /applications/{id}/checklist`) и отметка пунктов (`PATCH /applications/{id}/checklist/{item_code}`), включая работу после выхода на работу и закрытия вакансии.
- **Аналитика:** сводка по текущим статусам с учётом роли (`GET /analytics/summary`).
- **Дополнительные задания:** экспорт кандидатур по вакансии в CSV (`GET /vacancies/{id}/applications/csv`) и количество предложений по вакансиям (`GET /analytics/vacancies`).

## Результаты тестов

Запуск: `.\mvnw.cmd clean package`

```text
[INFO] Tests run: 32, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 3.336 s -- in ru.hackathon.hiring.AccessTest
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.196 s -- in ru.hackathon.hiring.AdditionalTasksTest
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.608 s -- in ru.hackathon.hiring.AnalyticsAndRestartTest
[INFO] Tests run: 38, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 1.648 s -- in ru.hackathon.hiring.CreationTest
[INFO] Tests run: 12, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.056 s -- in ru.hackathon.hiring.domain.CandidateMatcherTest
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.008 s -- in ru.hackathon.hiring.domain.JobApplicationTest
[INFO] Tests run: 24, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 2.011 s -- in ru.hackathon.hiring.HiringProcessTest
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.244 s -- in ru.hackathon.hiring.MatchingTest
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.090 s -- in ru.hackathon.hiring.persistence.DatabaseTest
[INFO] Tests run: 125, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

Что проверяется:
- `CreationTest` — создание вакансий и кандидатов, валидация полей, нормализация сумм и пробелов.
- `MatchingTest`, `CandidateMatcherTest` — расчёт баллов по `V1`/`V2`, объяснения критериев и сортировка при равных оценках.
- `HiringProcessTest`, `JobApplicationTest` — цепочка статусов, отказ с причиной, запрет пропусков этапов, откат офера при сбое создания чек-листа, повторные отметки чек-листа и запрет переходов после закрытия вакансии.
- `AccessTest` — права ролей, изоляция компаний, невалидные URL и `405 Method Not Allowed`.
- `AnalyticsAndRestartTest` — сводная аналитика, сохранение данных после перезапуска и параллельные запросы.
- `DatabaseTest` — откат транзакций, внешние ключи и однократная загрузка `seed.sql`.
- `AdditionalTasksTest` — выгрузка CSV и подсчёт предложений по вакансиям.

В негативных тестах проверяется, что при ошибке состояние БД не меняется.

## Ограничения

- Авторизация упрощена до заголовков `X-Role` и `X-Company-Id`.
- Список компаний предзаполнен в `seed.sql`, API для создания компаний нет.
- Редактирование и удаление вакансий и кандидатов не реализованы.
- Суммы зарплат и бюджетов ограничены `10^12` и точностью до 6 знаков после запятой.
- Используется файловый SQLite в режиме WAL — для локального запуска достаточно, для многосерверного продакшена нужна внешняя СУБД (например, PostgreSQL).
