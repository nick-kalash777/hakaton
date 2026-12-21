CREATE TABLE IF NOT EXISTS companies (
    company_id TEXT PRIMARY KEY NOT NULL,
    name TEXT NOT NULL CHECK (length(trim(name)) > 0)
);

CREATE TABLE IF NOT EXISTS vacancies (
    vacancy_id TEXT PRIMARY KEY NOT NULL,
    company_id TEXT NOT NULL REFERENCES companies (company_id),
    title TEXT NOT NULL CHECK (length(trim(title)) > 0),
    specialization TEXT NOT NULL CHECK (length(trim(specialization)) > 0),
    min_experience_years INTEGER NOT NULL CHECK (min_experience_years >= 0),
    salary_budget_max TEXT NOT NULL CHECK (
        json_valid(salary_budget_max) AND ltrim(salary_budget_max, '0.') GLOB '[1-9]*'
    ),
    status TEXT NOT NULL CHECK (status IN ('open', 'closed'))
);

CREATE TABLE IF NOT EXISTS candidates (
    candidate_id TEXT PRIMARY KEY NOT NULL,
    name TEXT NOT NULL CHECK (length(trim(name)) > 0),
    specialization TEXT NOT NULL CHECK (length(trim(specialization)) > 0),
    experience_years INTEGER NOT NULL CHECK (experience_years >= 0),
    salary_expectation TEXT NOT NULL CHECK (
        json_valid(salary_expectation) AND ltrim(salary_expectation, '0.') GLOB '[1-9]*'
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
    reason TEXT,
    changed_at TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS relocation_items (
    application_id TEXT NOT NULL REFERENCES applications (application_id),
    item_code TEXT NOT NULL CHECK (item_code IN ('work_permit', 'visa', 'housing', 'settlement')),
    item_name TEXT NOT NULL CHECK (length(trim(item_name)) > 0),
    completed INTEGER NOT NULL CHECK (completed IN (0, 1)),
    sort_order INTEGER NOT NULL CHECK (sort_order >= 0),
    PRIMARY KEY (application_id, item_code)
);

CREATE INDEX IF NOT EXISTS idx_vacancies_company ON vacancies (company_id);
CREATE INDEX IF NOT EXISTS idx_applications_vacancy ON applications (vacancy_id);
CREATE INDEX IF NOT EXISTS idx_applications_candidate ON applications (candidate_id);
CREATE INDEX IF NOT EXISTS idx_history_application ON application_history (application_id);
