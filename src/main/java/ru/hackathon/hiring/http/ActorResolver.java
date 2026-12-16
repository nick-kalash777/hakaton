package ru.hackathon.hiring.http;

import com.sun.net.httpserver.Headers;
import ru.hackathon.hiring.domain.Actor;
import ru.hackathon.hiring.domain.error.ForbiddenException;
import ru.hackathon.hiring.domain.error.ValidationException;
import ru.hackathon.hiring.service.CompanyService;

public final class ActorResolver {

    private final CompanyService companies;

    public ActorResolver(CompanyService companies) {
        this.companies = companies;
    }

    Actor resolve(Headers headers) {
        String rawRole = headers.getFirst("X-Role");
        String role = rawRole != null ? rawRole.strip() : null;
        if ("recruiter".equals(role)) {
            return Actor.recruiter();
        }
        if ("company".equals(role)) {
            String rawCompanyId = headers.getFirst("X-Company-Id");
            String companyId = rawCompanyId != null ? rawCompanyId.strip() : null;
            if (companyId == null || companyId.isEmpty()) {
                throw new ValidationException("Для роли company нужен заголовок X-Company-Id");
            }
            if (!companies.exists(companyId)) {
                throw new ForbiddenException("Компания " + companyId + " не зарегистрирована");
            }
            return Actor.company(companyId);
        }
        throw new ValidationException("Заголовок X-Role должен быть recruiter или company");
    }
}
