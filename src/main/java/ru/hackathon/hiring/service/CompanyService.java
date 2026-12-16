package ru.hackathon.hiring.service;

import ru.hackathon.hiring.persistence.CompanyRepository;
import ru.hackathon.hiring.persistence.Database;

public final class CompanyService {

    private final Database db;
    private final CompanyRepository companies;

    public CompanyService(Database db, CompanyRepository companies) {
        this.db = db;
        this.companies = companies;
    }

    public boolean exists(String companyId) {
        return db.inReadTransaction(() -> companies.exists(companyId));
    }
}
