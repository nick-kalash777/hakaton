INSERT INTO companies (company_id, name) VALUES
    ('C1', 'Альфа'),
    ('C2', 'Бета');

INSERT INTO vacancies (vacancy_id, company_id, title, specialization, min_experience_years, salary_budget_max, status) VALUES
    ('V1', 'C1', 'Java-разработчик', 'Java', 3, '200000', 'open'),
    ('V2', 'C2', 'QA-инженер', 'QA', 2, '150000', 'open');

INSERT INTO candidates (candidate_id, name, specialization, experience_years, salary_expectation) VALUES
    ('K1', 'Иван', 'Java', 4, '180000'),
    ('K2', 'Анна', 'Java', 1, '190000'),
    ('K3', 'Олег', 'QA', 1, '230000');
