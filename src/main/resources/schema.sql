-- trim(X) removes only ASCII spaces. The explicit set matches TextNormalizer.
CREATE TABLE IF NOT EXISTS companies (
    company_id TEXT PRIMARY KEY NOT NULL,
    name TEXT NOT NULL CHECK (typeof(name) = 'text' AND instr(name, char(0)) = 0 AND
        trim(name, char(9,10,11,12,13,28,29,30,31,32,133,160,5760,8192,8193,8194,8195,8196,8197,8198,8199,8200,8201,8202,8232,8233,8239,8287,12288)) <> '')
);

CREATE TABLE IF NOT EXISTS vacancies (
    vacancy_id TEXT PRIMARY KEY NOT NULL,
    company_id TEXT NOT NULL REFERENCES companies (company_id),
    title TEXT NOT NULL CHECK (typeof(title) = 'text' AND instr(title, char(0)) = 0 AND
        trim(title, char(9,10,11,12,13,28,29,30,31,32,133,160,5760,8192,8193,8194,8195,8196,8197,8198,8199,8200,8201,8202,8232,8233,8239,8287,12288)) <> ''),
    specialization TEXT NOT NULL CHECK (typeof(specialization) = 'text' AND instr(specialization, char(0)) = 0 AND
        trim(specialization, char(9,10,11,12,13,28,29,30,31,32,133,160,5760,8192,8193,8194,8195,8196,8197,8198,8199,8200,8201,8202,8232,8233,8239,8287,12288)) <> ''),
    min_experience_years INTEGER NOT NULL CHECK (
        typeof(min_experience_years) = 'integer' AND min_experience_years BETWEEN 0 AND 2147483647
    ),
    salary_budget_max TEXT NOT NULL CHECK (
        typeof(salary_budget_max) = 'text' AND json_valid(salary_budget_max)
        AND salary_budget_max NOT GLOB '*[^0-9eE+.-]*' AND ltrim(salary_budget_max, '0.') GLOB '[1-9]*'
    ),
    status TEXT NOT NULL CHECK (status IN ('open', 'closed'))
);

CREATE TABLE IF NOT EXISTS candidates (
    candidate_id TEXT PRIMARY KEY NOT NULL,
    name TEXT NOT NULL CHECK (typeof(name) = 'text' AND instr(name, char(0)) = 0 AND
        trim(name, char(9,10,11,12,13,28,29,30,31,32,133,160,5760,8192,8193,8194,8195,8196,8197,8198,8199,8200,8201,8202,8232,8233,8239,8287,12288)) <> ''),
    specialization TEXT NOT NULL CHECK (typeof(specialization) = 'text' AND instr(specialization, char(0)) = 0 AND
        trim(specialization, char(9,10,11,12,13,28,29,30,31,32,133,160,5760,8192,8193,8194,8195,8196,8197,8198,8199,8200,8201,8202,8232,8233,8239,8287,12288)) <> ''),
    experience_years INTEGER NOT NULL CHECK (
        typeof(experience_years) = 'integer' AND experience_years BETWEEN 0 AND 2147483647
    ),
    salary_expectation TEXT NOT NULL CHECK (
        typeof(salary_expectation) = 'text' AND json_valid(salary_expectation)
        AND salary_expectation NOT GLOB '*[^0-9eE+.-]*' AND ltrim(salary_expectation, '0.') GLOB '[1-9]*'
    )
);

CREATE TABLE IF NOT EXISTS applications (
    application_id TEXT PRIMARY KEY NOT NULL,
    vacancy_id TEXT NOT NULL REFERENCES vacancies (vacancy_id),
    candidate_id TEXT NOT NULL REFERENCES candidates (candidate_id),
    status TEXT NOT NULL CHECK (status IN ('proposed', 'accepted', 'rejected', 'offer_confirmed', 'started')),
    UNIQUE (vacancy_id, candidate_id)
);

CREATE TABLE IF NOT EXISTS application_history (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    application_id TEXT NOT NULL REFERENCES applications (application_id),
    from_status TEXT CHECK (
        from_status IS NULL OR from_status IN ('proposed', 'accepted', 'rejected', 'offer_confirmed', 'started')
    ),
    to_status TEXT NOT NULL CHECK (
        to_status IN ('proposed', 'accepted', 'rejected', 'offer_confirmed', 'started')
    ),
    actor_role TEXT NOT NULL CHECK (actor_role IN ('recruiter', 'company')),
    reason TEXT CHECK (to_status <> 'rejected' OR (
        typeof(reason) = 'text' AND instr(reason, char(0)) = 0 AND
        trim(reason, char(9,10,11,12,13,28,29,30,31,32,133,160,5760,8192,8193,8194,8195,8196,8197,8198,8199,8200,8201,8202,8232,8233,8239,8287,12288)) <> ''
    )),
    changed_at TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS relocation_items (
    application_id TEXT NOT NULL REFERENCES applications (application_id),
    item_code TEXT NOT NULL CHECK (item_code IN ('work_permit', 'visa', 'housing', 'settlement')),
    item_name TEXT NOT NULL CHECK (typeof(item_name) = 'text' AND instr(item_name, char(0)) = 0 AND
        trim(item_name, char(9,10,11,12,13,28,29,30,31,32,133,160,5760,8192,8193,8194,8195,8196,8197,8198,8199,8200,8201,8202,8232,8233,8239,8287,12288)) <> ''),
    completed INTEGER NOT NULL CHECK (completed IN (0, 1)),
    sort_order INTEGER NOT NULL CHECK (sort_order >= 0),
    PRIMARY KEY (application_id, item_code)
);

CREATE INDEX IF NOT EXISTS idx_vacancies_company ON vacancies (company_id);
CREATE INDEX IF NOT EXISTS idx_applications_vacancy ON applications (vacancy_id);
CREATE INDEX IF NOT EXISTS idx_applications_candidate ON applications (candidate_id);
CREATE INDEX IF NOT EXISTS idx_history_application ON application_history (application_id);
