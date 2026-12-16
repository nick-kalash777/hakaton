package ru.hackathon.hiring.persistence;

public final class CompanyRepository {

    private final Database db;

    public CompanyRepository(Database db) {
        this.db = db;
    }

    public boolean exists(String companyId) {
        return db.exists("SELECT 1 FROM companies WHERE company_id = ?", companyId);
    }
}
