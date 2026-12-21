# Bridge360 — сервис сопровождения международного найма

**Кейс № 3 · Команда № 25 «Команда-шаланда»**

- **Тимлид:** Лужин Сергей Денисович.
- **Состав команды:** Демьяненко Никита, Салтыков Виктор, Булатов Сергей, Лужин Сергей Денисович, Лямин-Бородин Даниил.

Bridge360 помогает рекрутеру и компании провести кандидата от подбора до выхода на работу. Компания создаёт вакансию и принимает решения по предложениям. Рекрутер подбирает специалистов, ведёт чек-лист релокации и закрывает вакансию после выхода сотрудника.

Это автономное Java-приложение с REST API и файловой базой SQLite. Все данные учебные. Реализованы **13 обязательных операций** из [задания](task.md) и оба дополнительных задания: экспорт CSV и подсчёт предложений по вакансиям.

**Для первого запуска** понадобятся JDK 17 или новее, `curl` и два терминала. Начните со [сборки и запуска](#сборка-и-запуск), затем выполните [проверку через HTTP](#проверка-через-http). Все шаги рассчитаны на один последовательный прогон.

## Оглавление

1. [Сборка и запуск](#сборка-и-запуск)
2. [Настройка базы и стартовые данные](#настройка-базы-и-стартовые-данные)
3. [Роли и доступ](#роли-и-доступ)
4. [Правила подбора и найма](#правила-подбора-и-найма)
5. [Проверка через HTTP](#проверка-через-http)
   - [Подбор по двум вакансиям](#шаг-1-подбор-по-двум-вакансиям)
   - [Создание и валидация карточек](#шаг-2-создание-и-валидация-карточек)
   - [Предложение и проверка доступа](#шаг-3-предложение-и-проверка-доступа)
   - [Отказ и история](#шаг-4-отказ-и-история)
   - [Офер и чек-лист](#шаг-5-офер-и-чек-лист)
   - [Выход и закрытие вакансии](#шаг-6-выход-и-закрытие-вакансии)
   - [Аналитика и CSV](#шаг-7-аналитика-и-csv)
   - [Сохранность после перезапуска](#шаг-8-сохранность-после-перезапуска)
6. [Справочник API и ошибки](#справочник-api-и-ошибки)
7. [Архитектура и модель данных](#архитектура-и-модель-данных)
8. [Автотесты и результаты](#автотесты-и-результаты)
9. [Устранение неполадок](#устранение-неполадок)
10. [Ограничения и материалы проекта](#ограничения-и-материалы-проекта)

## Сборка и запуск

### Получение проекта

Если проект уже скачан, откройте каталог с `pom.xml`. Иначе клонируйте репозиторий:

```bash
git clone https://github.com/nick-kalash777/hakaton.git
cd hakaton
```

Откройте **два терминала в корне проекта**. В первом будет работать сервер, во втором — клиент. Все пути ниже указаны относительно корня проекта.

### Терминал 1 — сборка и сервер

Проверьте, что установлена именно JDK: обе команды должны показать версию 17 или выше.

```text
java -version
javac -version
```

При первой сборке нужен интернет для загрузки Maven и зависимостей. Maven Wrapper входит в репозиторий. Отдельно устанавливать Maven, SQLite или Docker не требуется.

Выберите блок для своей ОС. Команда `clean package` компилирует код, запускает тесты и собирает `target/hiring-service.jar` со всеми зависимостями. После `BUILD SUCCESS` запустите JAR. Для демонстрации команды задают новый файл БД, чтобы не затронуть предыдущие данные.

**Windows — PowerShell**

```powershell
.\mvnw.cmd clean package
$env:DB_PATH = "data/demo-$([guid]::NewGuid()).db"
java -jar target/hiring-service.jar
```

**Linux / macOS — Bash или Zsh**

```bash
./mvnw clean package
export DB_PATH="$(mktemp -d)/demo.db"
java -jar target/hiring-service.jar
```

Дождитесь сообщения `Service started: http://localhost:8080, database: ...`. Запомните путь к файлу и оставьте терминал открытым. Остановка сервера — `Ctrl+C`.

### Терминал 2 — первый запрос

Выполните блок для своей ОС. Переменная `base` нужна во всех следующих шагах. В PowerShell используйте `curl.exe`, чтобы избежать конфликта с псевдонимом `Invoke-WebRequest`.

**Windows — PowerShell**

```powershell
$base = "http://localhost:8080"
curl.exe --version
curl.exe -sS -i -H "X-Role: recruiter" "$base/analytics/summary"
```

**Linux / macOS**

```bash
base="http://localhost:8080"
curl --version
curl -sS -i -H "X-Role: recruiter" "$base/analytics/summary"
```

Ожидается `HTTP/1.1 200 OK`. На новой базе открыты две вакансии, предложений ещё нет:

```json
{
  "vacancies": {"open": 2, "closed": 0},
  "applications": {"proposed": 0, "accepted": 0, "rejected": 0, "offer_confirmed": 0, "started": 0}
}
```

Если числа другие, проверьте `DB_PATH` до продолжения. Открытие `/` в браузере не проверяет работоспособность: у сервиса нет веб-страницы, а API требует заголовок роли.

## Настройка базы и стартовые данные

| Переменная окружения | По умолчанию | Назначение |
|---|---|---|
| `PORT` | `8080` | Порт локального HTTP-сервера |
| `DB_PATH` | `data/hiring.db` | Путь к файлу SQLite. Относительный путь отсчитывается от рабочего каталога сервера |

Для обычного запуска с настройками по умолчанию выполните `java -jar target/hiring-service.jar` в терминале без переопределённых переменных. Для запуска из IntelliJ IDEA откройте Maven-проект, выберите JDK 17+ и запустите `ru.hackathon.hiring.Main` с корнем проекта в качестве рабочего каталога.

Сервис создаёт каталог, применяет [схему](src/main/resources/schema.sql) и при отсутствии компаний загружает [стартовые записи](src/main/resources/seed.sql). Вручную выполнять SQL не нужно.

| Вакансия | Владелец | Название | Специализация | Опыт от | Бюджет до | Статус |
|---|---|---|---|---:|---:|---|
| `V1` | `C1` — Альфа | Java-разработчик | Java | 3 | 200000 | `open` |
| `V2` | `C2` — Бета | QA-инженер | QA | 2 | 150000 | `open` |

| Кандидат | Имя | Специализация | Опыт, лет | Ожидания |
|---|---|---|---:|---:|
| `K1` | Иван | Java | 4 | 180000 |
| `K2` | Анна | Java | 1 | 190000 |
| `K3` | Олег | QA | 1 | 230000 |

**Продолжить работу:** запустите JAR с тем же `DB_PATH`. **Начать заново:** остановите сервер, повторите строку назначения `DB_PATH` из раздела запуска и запустите JAR. Пересборка не очищает SQLite. Для самостоятельного прогона [docs/examples.md](docs/examples.md) используйте отдельную новую базу.

## Роли и доступ

Заголовок `X-Role` обязателен. Для `company` нужен ещё `X-Company-Id` существующей компании. Каждый заголовок передаётся один раз. В таблице приведены права для запроса с корректными заголовками.

| Действие | `recruiter` | `company` |
|---|---|---|
| Создать вакансию | Нет | Только для своей компании |
| Посмотреть вакансии, предложения и историю | Все | Только по своим вакансиям |
| Создать кандидата, получить подбор, предложить кандидата | Да | Нет |
| Открыть карточку кандидата | Любую | После предложения на одну из своих вакансий |
| Принять, отклонить, подтвердить офер | Нет | Только по своим вакансиям |
| Вести чек-лист, отметить выход, закрыть вакансию | Да | Нет |
| Получить аналитику и CSV | Все доступные данные | Только свои вакансии и предложения |

Заголовки имитируют роли учебного прототипа. Регистрация, пароли и токены не требуются.

## Правила подбора и найма

**Кандидат** (`K1`) — карточка человека. **Кандидатура** (`A1`) — предложение конкретного кандидата на конкретную вакансию. У каждой кандидатуры свои история, статус и чек-лист. Одного человека можно предложить на разные вакансии, но нельзя повторить ту же пару.

Для открытой вакансии каждый кандидат получает по одному баллу за:

1. Совпадение специализации без учёта регистра и крайних пробелов.
2. Опыт не ниже минимального.
3. Зарплатные ожидания не выше бюджета. Суммы задаются в одинаковых условных единицах за месяц.

Результат сортируется по убыванию суммы баллов, затем по возрастанию номера кандидата. Проходного балла нет. У каждого критерия есть пояснение, даже если получено 0 баллов.

```text
предложение → proposed ── принятие → accepted → offer_confirmed → started
                      └── отказ с причиной → rejected
```

`started` и `rejected` — конечные статусы. При подтверждении офера создаются четыре пункта релокации. Отметить выход можно и до их выполнения. Вакансия закрывается вручную, когда хотя бы одна кандидатура перешла в `started`. После закрытия новые предложения и переходы запрещены, а история и чек-листы остаются доступны.

## Проверка через HTTP

Выполняйте команды **по порядку во втором терминале** после первого запроса. Для Windows в следующих блоках замените `curl` на `curl.exe`. Параметр `-i` показывает код ответа и заголовки, `-d "@examples/..."` читает JSON из файла. В ответах ниже заголовки опущены.

Сценарий создаст `V3`, `K4` и три кандидатуры на `V1`: Иван выйдет на работу, Анна получит отказ, предложение Олега останется без решения. На непустой базе сверяйте ID с ответами `201` и подставляйте фактические значения.

### Шаг 1. Подбор по двум вакансиям

Сначала проверьте исходные данные, пока в базе только три кандидата:

```bash
curl -sS -i -H "X-Role: recruiter" "$base/vacancies"
curl -sS -i -H "X-Role: recruiter" "$base/vacancies/V1/matches"
curl -sS -i -H "X-Role: recruiter" "$base/vacancies/V2/matches"
```

Все ответы — `200`. Первый содержит V1 и V2. В подборе ожидается такой порядок:

| Вакансия | Первое место | Второе место | Третье место |
|---|---|---|---|
| `V1` | K1 — 3 | K2 — 2 | K3 — 0 |
| `V2` | K1 — 1 | K3 — 1 | K2 — 0 |

Например, у Анны для V1 совпадает специализация и хватает бюджета, но недостаточно опыта. Элемент массива:

```json
{
  "candidate": {"candidate_id":"K2","name":"Анна","specialization":"Java","experience_years":1,"salary_expectation":190000},
  "score": 2,
  "criteria": [
    {"criterion":"specialization","score":1,"explanation":"Специализация совпадает: Java"},
    {"criterion":"experience","score":0,"explanation":"Опыта недостаточно: минимум 3, у кандидата 1"},
    {"criterion":"salary","score":1,"explanation":"Ожидания в пределах бюджета: бюджет 200000, ожидания 190000"}
  ]
}
```

### Шаг 2. Создание и валидация карточек

Компания C1 создаёт вакансию, рекрутер — кандидата. Тела запросов: [vacancy.json](examples/vacancy.json) и [candidate.json](examples/candidate.json).

```bash
curl -sS -i -H "X-Role: company" -H "X-Company-Id: C1" -H "Content-Type: application/json" -d "@examples/vacancy.json" "$base/vacancies"
curl -sS -i -H "X-Role: recruiter" -H "Content-Type: application/json" -d "@examples/candidate.json" "$base/candidates"
```

Ожидаются два ответа `201 Created`. ID назначает сервер, владельца определяет заголовок. В специализации кандидата пробелы по краям удалены.

```json
{"vacancy_id":"V3","company_id":"C1","title":"Go-разработчик","specialization":"Go","min_experience_years":2,"salary_budget_max":180000.5,"status":"open"}
```

```json
{"candidate_id":"K4","name":"Мария","specialization":"go","experience_years":3,"salary_expectation":170000}
```

Прочитайте обе карточки, проверьте подбор по новой вакансии и отправьте два ошибочных запроса:

```bash
curl -sS -i -H "X-Role: company" -H "X-Company-Id: C1" "$base/vacancies/V3"
curl -sS -i -H "X-Role: recruiter" "$base/candidates/K4"
curl -sS -i -H "X-Role: recruiter" "$base/vacancies/V3/matches"
curl -sS -i -H "X-Role: company" -H "X-Company-Id: C1" -H "Content-Type: application/json" -d "@examples/vacancy-invalid.json" "$base/vacancies"
curl -sS -i -H "X-Role: recruiter" -H "Content-Type: application/json" -d "@examples/candidate-invalid.json" "$base/candidates"
```

Первые три запроса — `200`. Карточки совпадают с ответами создания, K4 получает 3 балла по V3. Последние два — `400`: пустое название вакансии и дробный опыт кандидата. Новые записи не появляются.

### Шаг 3. Предложение и проверка доступа

До предложения компания C1 не видит K1. Рекрутер отправляет [пару V1 и K1](examples/proposal-v1-k1.json), затем компания получает доступ:

```bash
curl -sS -i -H "X-Role: company" -H "X-Company-Id: C1" "$base/candidates/K1"
curl -sS -i -H "X-Role: recruiter" -H "Content-Type: application/json" -d "@examples/proposal-v1-k1.json" "$base/applications"
curl -sS -i -H "X-Role: company" -H "X-Company-Id: C1" "$base/candidates/K1"
curl -sS -i -H "X-Role: company" -H "X-Company-Id: C1" "$base/vacancies/V1/applications"
```

Ожидаются `403`, `201`, `200`, `200`. Ответ на создание:

```json
{"application_id":"A1","vacancy_id":"V1","candidate_id":"K1","status":"proposed"}
```

В списке C1 видит статус и данные кандидата:

```json
[{"application_id":"A1","status":"proposed","candidate":{"candidate_id":"K1","name":"Иван","specialization":"Java","experience_years":4,"salary_expectation":180000}}]
```

Проверьте дубликат, чужую вакансию, чужие предложения, неверную роль и попытку пропустить принятие:

```bash
curl -sS -i -H "X-Role: recruiter" -H "Content-Type: application/json" -d "@examples/proposal-v1-k1.json" "$base/applications"
curl -sS -i -H "X-Role: company" -H "X-Company-Id: C2" "$base/vacancies/V1"
curl -sS -i -H "X-Role: company" -H "X-Company-Id: C2" "$base/vacancies/V1/applications"
curl -sS -i -X POST -H "X-Role: recruiter" "$base/applications/A1/accept"
curl -sS -i -X POST -H "X-Role: company" -H "X-Company-Id: C1" "$base/applications/A1/confirm-offer"
curl -sS -i -H "X-Role: recruiter" "$base/applications/A1/history"
```

Коды: `409`, `403`, `403`, `403`, `409`, `200`. В истории только создание `proposed`. Предпоследний ответ:

```json
{"error":{"code":"conflict","message":"Кандидатура A1 в статусе proposed, для операции нужен статус accepted"}}
```

### Шаг 4. Отказ и история

Для отказа используйте отдельную кандидатуру A2. Сначала отправьте [пустую причину](examples/rejection-empty.json), затем [корректную](examples/rejection.json).

```bash
curl -sS -i -H "X-Role: recruiter" -H "Content-Type: application/json" -d "@examples/proposal-v1-k2.json" "$base/applications"
curl -sS -i -H "X-Role: company" -H "X-Company-Id: C1" -H "Content-Type: application/json" -d "@examples/rejection-empty.json" "$base/applications/A2/reject"
curl -sS -i -H "X-Role: company" -H "X-Company-Id: C1" -H "Content-Type: application/json" -d "@examples/rejection.json" "$base/applications/A2/reject"
curl -sS -i -H "X-Role: company" -H "X-Company-Id: C1" "$base/applications/A2/history"
```

Коды: `201`, `400`, `200`, `200`. В истории ровно две записи. Время вашего запуска будет другим:

```json
[
  {"from_status":null,"to_status":"proposed","actor_role":"recruiter","reason":null,"changed_at":"2026-12-14T12:10:05.112Z"},
  {"from_status":"proposed","to_status":"rejected","actor_role":"company","reason":"Недостаточно опыта","changed_at":"2026-12-14T12:10:21.480Z"}
]
```

### Шаг 5. Офер и чек-лист

Вернитесь к A1. Примите предложение, подтвердите офер и повторите подтверждение:

```bash
curl -sS -i -X POST -H "X-Role: company" -H "X-Company-Id: C1" "$base/applications/A1/accept"
curl -sS -i -X POST -H "X-Role: company" -H "X-Company-Id: C1" "$base/applications/A1/confirm-offer"
curl -sS -i -X POST -H "X-Role: company" -H "X-Company-Id: C1" "$base/applications/A1/confirm-offer"
curl -sS -i -H "X-Role: recruiter" "$base/applications/A1/history"
curl -sS -i -H "X-Role: recruiter" "$base/applications/A1/checklist"
```

Первые два ответа — `200` со статусами `accepted` и `offer_confirmed`. Повтор — `409`. Оба чтения — `200`: в истории три события, в чек-листе ровно четыре пункта.

```json
[
  {"item_code":"work_permit","item_name":"разрешение на работу","completed":false},
  {"item_code":"visa","item_name":"виза","completed":false},
  {"item_code":"housing","item_name":"жильё","completed":false},
  {"item_code":"settlement","item_name":"первичное обустройство","completed":false}
]
```

Отметьте визу через [completed.json](examples/completed.json) и попробуйте закрыть V1 до выхода сотрудника:

```bash
curl -sS -i -X PATCH -H "X-Role: recruiter" -H "Content-Type: application/json" -d "@examples/completed.json" "$base/applications/A1/checklist/visa"
curl -sS -i -X POST -H "X-Role: recruiter" "$base/vacancies/V1/close"
```

Отметка — `200`, ответ `{"item_code":"visa","item_name":"виза","completed":true}`. Закрытие — `409`: подтверждённого офера недостаточно.

### Шаг 6. Выход и закрытие вакансии

Предложите K3 на V1 и оставьте A3 без решения. Это позволит проверить, что закрытие блокирует переход, который допустим на открытой вакансии.

```bash
curl -sS -i -H "X-Role: recruiter" -H "Content-Type: application/json" -d "@examples/proposal-v1-k3.json" "$base/applications"
curl -sS -i -X POST -H "X-Role: recruiter" "$base/applications/A1/start"
curl -sS -i -X POST -H "X-Role: recruiter" "$base/vacancies/V1/close"
```

Ожидаются `201` (`A3`, `proposed`), `200` (`A1`, `started`) и `200` (`V1`, `closed`). Время перехода A1 в `started` считается временем выхода.

Теперь попробуйте принять A3 и предложить на V1 нового кандидата K4. Вторая команда передаёт JSON через стандартный ввод `curl`:

```bash
curl -sS -i -X POST -H "X-Role: company" -H "X-Company-Id: C1" "$base/applications/A3/accept"
echo '{"vacancy_id":"V1","candidate_id":"K4"}' | curl -sS -i -H "X-Role: recruiter" -H "Content-Type: application/json" -d "@-" "$base/applications"
curl -sS -i -H "X-Role: recruiter" "$base/vacancies/V1/applications"
curl -sS -i -H "X-Role: recruiter" "$base/applications/A3/history"
curl -sS -i -X PATCH -H "X-Role: recruiter" -H "Content-Type: application/json" -d "@examples/completed.json" "$base/applications/A1/checklist/visa"
curl -sS -i -H "X-Role: recruiter" "$base/applications/A1/checklist"
```

Первые два запроса возвращают `409` с сообщением «Вакансия V1 закрыта», остальные — `200`. В списке остались A1 `started`, A2 `rejected` и A3 `proposed`. История A3 содержит только создание. Повторная отметка визы не добавила пункт: из четырёх выполнен один.

### Шаг 7. Аналитика и CSV

```bash
curl -sS -i -H "X-Role: recruiter" "$base/analytics/summary"
curl -sS -i -H "X-Role: company" -H "X-Company-Id: C1" "$base/analytics/summary"
curl -sS -i -H "X-Role: company" -H "X-Company-Id: C2" "$base/analytics/summary"
curl -sS -i -H "X-Role: recruiter" "$base/analytics/vacancies"
curl -sS -H "X-Role: recruiter" -o applications-V1.csv "$base/vacancies/V1/applications/csv"
```

Ожидается `200` для каждого запроса. Сводка рекрутера учитывает только текущие статусы, поэтому A1 не входит одновременно в `accepted`, `offer_confirmed` и `started`:

```json
{
  "vacancies": {"open": 2, "closed": 1},
  "applications": {"proposed": 1, "accepted": 0, "rejected": 1, "offer_confirmed": 0, "started": 1}
}
```

У C1 одна открытая вакансия (V3), одна закрытая (V1) и все три кандидатуры. У C2 только открытая V2 и нули по всем статусам кандидатур. Дополнительная аналитика:

```json
[
  {"vacancy_id":"V1","title":"Java-разработчик","applications_count":3},
  {"vacancy_id":"V2","title":"QA-инженер","applications_count":0},
  {"vacancy_id":"V3","title":"Go-разработчик","applications_count":0}
]
```

Последняя команда сохраняет файл `applications-V1.csv` в текущий каталог. Откройте его как UTF-8:

```csv
"application_id","candidate_id","candidate_name","status"
"A1","K1","Иван","started"
"A2","K2","Анна","rejected"
"A3","K3","Олег","proposed"
```

### Шаг 8. Сохранность после перезапуска

1. В терминале 2 выполните блок ниже и сохраните ответы.
2. В терминале 1 остановите сервер через `Ctrl+C`. В этом же терминале запустите **только** `java -jar target/hiring-service.jar`. Не создавайте новый `DB_PATH`.
3. Сверьте путь к БД в журнале запуска. В терминале 2 повторите блок и сравните тела ответов. Заголовок HTTP `Date` изменится, сохранённые значения `changed_at` — нет.

```bash
curl -sS -H "X-Role: recruiter" "$base/vacancies/V3"
curl -sS -H "X-Role: recruiter" "$base/candidates/K4"
curl -sS -H "X-Role: recruiter" "$base/vacancies/V1"
curl -sS -H "X-Role: recruiter" "$base/applications/A1/history"
curl -sS -H "X-Role: recruiter" "$base/applications/A2/history"
curl -sS -H "X-Role: recruiter" "$base/applications/A1/checklist"
curl -sS -H "X-Role: recruiter" "$base/analytics/summary"
```

Ожидается совпадение всех семи ответов. В частности, V3 и K4 доступны, V1 закрыта, в истории A1 четыре события, в истории A2 сохранена причина отказа, у `visa` значение `true`.

## Справочник API и ошибки

Базовый адрес — `http://localhost:8080`. Тела запросов и ответов — JSON в UTF-8, имена полей — `snake_case`. Исключение — скачивание CSV. В таблице «владелец» означает компанию, которой принадлежит вакансия. `{id}` заменяйте на ID сущности из пути.

| Метод и путь | Назначение | Доступ |
|---|---|---|
| `POST /vacancies` | Создать вакансию со статусом `open` | Компания |
| `GET /vacancies` | Получить доступные вакансии | Обе роли |
| `GET /vacancies/{id}` | Открыть карточку вакансии | Рекрутер, владелец |
| `POST /candidates` | Создать кандидата | Рекрутер |
| `GET /candidates/{id}` | Открыть карточку кандидата | Рекрутер, компания после предложения |
| `GET /vacancies/{id}/matches` | Получить подбор по открытой вакансии | Рекрутер |
| `POST /applications` | Предложить кандидата | Рекрутер |
| `GET /vacancies/{id}/applications` | Получить кандидатуры со статусами и карточками | Рекрутер, владелец |
| `POST /applications/{id}/accept` | Принять предложение | Владелец |
| `POST /applications/{id}/reject` | Отклонить с причиной | Владелец |
| `POST /applications/{id}/confirm-offer` | Подтвердить офер | Владелец |
| `GET /applications/{id}/checklist` | Получить чек-лист, до офера — `[]` | Рекрутер |
| `PATCH /applications/{id}/checklist/{item_code}` | Изменить отметку пункта | Рекрутер |
| `POST /applications/{id}/start` | Зафиксировать выход | Рекрутер |
| `POST /vacancies/{id}/close` | Закрыть вакансию | Рекрутер |
| `GET /applications/{id}/history` | Получить историю переходов | Рекрутер, владелец |
| `GET /analytics/summary` | Получить сводку по статусам | Обе роли в пределах доступа |
| `GET /analytics/vacancies` | Подсчитать предложения по вакансиям | Обе роли в пределах доступа |
| `GET /vacancies/{id}/applications/csv` | Скачать кандидатуры и статусы | Рекрутер, владелец |

### Обязательные поля запросов

| Операция | Поля |
|---|---|
| Вакансия | `title`, `specialization` — непустые строки; `min_experience_years` — целое от 0; `salary_budget_max` — положительное число |
| Кандидат | `name`, `specialization` — непустые строки; `experience_years` — целое от 0; `salary_expectation` — положительное число |
| Предложение | `vacancy_id`, `candidate_id` — ID существующих записей |
| Отказ | `reason` — непустая строка |
| Пункт чек-листа | `completed` — логическое `true` или `false`. В пути: `work_permit`, `visa`, `housing` или `settlement` |

Числа и логические значения передавайте без кавычек. Крайние пробелы в строках удаляются. Ключи JSON не должны повторяться. Для `accept`, `confirm-offer`, `start` и `close` можно не передавать тело или передать `{}`.

### Коды ответа

| HTTP | Значение |
|---|---|
| `200` / `201` | Успешная операция / создана запись |
| `400 validation_error` | Некорректный JSON, поле или заголовок |
| `403 forbidden` | Другая роль, неизвестная компания или нет доступа к объекту |
| `404 not_found` | Объект, маршрут или код пункта не найден |
| `405 method_not_allowed` | Метод не поддерживается, допустимые методы перечислены в `Allow` |
| `409 conflict` | Дубликат пары, недопустимый переход или закрытая вакансия |
| `500 internal_error` | Внутренняя ошибка, подробности в журнале сервера |

Ошибки возвращаются в формате `{"error":{"code":"conflict","message":"Вакансия V1 закрыта"}}`. Отклонённый запрос не должен менять данные.

## Архитектура и модель данных

Приложение использует встроенный `HttpServer` JDK, Jackson, SQLite через JDBC и JUnit. Версии библиотек указаны в [pom.xml](pom.xml). Точка входа — [Main](src/main/java/ru/hackathon/hiring/Main.java), сборка зависимостей — [HiringApplication](src/main/java/ru/hackathon/hiring/HiringApplication.java).

| Компонент | Ответственность |
|---|---|
| [http](src/main/java/ru/hackathon/hiring/http/) | Маршруты, заголовки ролей, JSON, CSV и HTTP-ошибки |
| [service](src/main/java/ru/hackathon/hiring/service/) | Валидация, права на объекты, сценарии найма и границы транзакций |
| [domain](src/main/java/ru/hackathon/hiring/domain/) | Модели, расчёт соответствия и допустимые переходы статусов |
| [persistence](src/main/java/ru/hackathon/hiring/persistence/) | Инициализация SQLite, SQL-запросы и репозитории |

```mermaid
erDiagram
    companies ||--o{ vacancies : owns
    vacancies ||--o{ applications : receives
    candidates ||--o{ applications : proposed
    applications ||--|{ application_history : records
    applications ||--o{ relocation_items : tracks
```

Текущий статус хранится в `applications`, переходы с датой, ролью и причиной отказа — в `application_history`. Сводка считает текущие состояния. Уникальность пары `(vacancy_id, candidate_id)` исключает повторное предложение, а ключ `(application_id, item_code)` — дубликаты пунктов.

Подтверждение офера, запись истории и создание четырёх пунктов выполняются в одной транзакции. При сбое изменения откатываются. Денежные значения хранятся как точные десятичные строки и сравниваются через `BigDecimal`. Подробная модель и настройки транзакций — в [описании архитектуры](docs/architecture.md).

## Автотесты и результаты

Для запуска только тестов сервер отдельно запускать не нужно. Интеграционные тесты используют случайный порт и временную БД, не затрагивая данные демонстрации.

| Задача | Windows PowerShell | Linux / macOS |
|---|---|---|
| Все тесты | `.\mvnw.cmd test` | `./mvnw test` |
| Только процесс найма | `.\mvnw.cmd "-Dtest=HiringProcessTest" test` | `./mvnw -Dtest=HiringProcessTest test` |
| Полная пересборка и тесты | `.\mvnw.cmd clean package` | `./mvnw clean package` |

Результат контрольной сборки:

```text
Tests run: 157, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

Тесты проверяют валидацию и права, подбор и пояснения, переходы и повторы, откат при сбое создания чек-листа, параллельные запросы, аналитику, CSV, обновление схемы и перезапуск. В негативных сценариях сравниваются снимки шести таблиц до и после запроса. Отчёты Maven доступны в `target/surefire-reports/`, исходники — в [src/test](src/test/java/ru/hackathon/hiring/).

## Устранение неполадок

| Симптом | Что проверить |
|---|---|
| `java` или `javac` не найдены | Установите JDK 17+, проверьте `JAVA_HOME` и `PATH`, откройте новый терминал |
| `Permission denied: ./mvnw` после распаковки архива | Выполните `sh mvnw clean package` или восстановите право запуска `chmod +x mvnw` |
| Maven не может загрузить зависимости | Проверьте доступ к Maven Central и настройки прокси |
| `Unable to access jarfile` | Перейдите в корень проекта и убедитесь, что сборка завершилась `BUILD SUCCESS` |
| `Address already in use` | Остановите другой процесс сервиса или задайте `$env:PORT = "8081"` в PowerShell либо `export PORT=8081` в Bash. Измените также порт в `base` во втором терминале |
| `curl` не может прочитать файл | Выполняйте запросы из каталога, где находится папка `examples/` |
| Первый запрос возвращает `400` или `403` | Проверьте `X-Role`, для компании — `X-Company-Id`. При использовании Postman не дублируйте заголовки |
| ID отличаются, первый `POST /applications` возвращает `409` | Проверьте путь к базе в журнале. Для повторной демонстрации выберите новый файл |
| После перезапуска видны только стартовые записи | Сравните абсолютные пути в журнале двух запусков. Верните прежний `DB_PATH` |

## Ограничения и материалы проекта

Сервис рассчитан на локальную проверку с синтетическими данными. Компании предзаполнены. Редактирование и удаление карточек, полноценная аутентификация, пользовательский интерфейс, внешние интеграции, уведомления и сопровождение испытательного срока не предусмотрены. Чек-лист фиксирует выполнение задач, а не юридическую готовность к трудоустройству.

| Материал | Что в нём искать |
|---|---|
| [Задание](task.md) | Условия кейса и критерии проверки |
| [Архитектура](docs/architecture.md) | Диаграммы, поля таблиц, обработка запросов и транзакции |
| [Документация API](docs/api.md) | Форматы ответов, права и коды ошибок по каждому маршруту |
| [Примеры HTTP](docs/examples.md) | Отдельный пошаговый прогон с полными ответами |
| [JSON-файлы](examples/) | Готовые тела запросов для curl и Postman |
| [Отчёт](docs/report.md) | Реализованные функции, результаты тестов и ограничения |
