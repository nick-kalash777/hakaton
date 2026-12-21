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
        String role = singleValue(headers, "X-Role");
        String companyId = singleValue(headers, "X-Company-Id");
        if ("recruiter".equals(role)) {
            return Actor.recruiter();
        }
        if ("company".equals(role)) {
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

    private static String singleValue(Headers headers, String name) {
        var values = headers.get(name);
        if (values == null) {
            return null;
        }
        if (values.size() != 1 || values.get(0).contains(",")) {
            throw new ValidationException("Заголовок " + name + " должен содержать одно значение без повторов");
        }
        return values.get(0).strip();
    }
}
