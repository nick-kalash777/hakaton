package ru.hackathon.hiring.domain;

public record Actor(Role role, String companyId) {

    public static Actor recruiter() {
        return new Actor(Role.RECRUITER, null);
    }

    public static Actor company(String companyId) {
        return new Actor(Role.COMPANY, companyId);
    }

    public boolean isCompany() {
        return role == Role.COMPANY;
    }

    public boolean canAccessCompany(String targetCompanyId) {
        return role == Role.RECRUITER || targetCompanyId.equals(companyId);
    }
}
