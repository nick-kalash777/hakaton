package ru.hackathon.hiring.service;

import ru.hackathon.hiring.domain.Actor;
import ru.hackathon.hiring.domain.ApplicationStatus;
import ru.hackathon.hiring.domain.ApplicationTransition;
import ru.hackathon.hiring.domain.ChecklistItem;
import ru.hackathon.hiring.domain.HistoryEntry;
import ru.hackathon.hiring.domain.JobApplication;
import ru.hackathon.hiring.domain.ProposedCandidate;
import ru.hackathon.hiring.domain.Vacancy;
import ru.hackathon.hiring.domain.error.ConflictException;
import ru.hackathon.hiring.domain.error.NotFoundException;
import ru.hackathon.hiring.domain.error.ValidationException;
import ru.hackathon.hiring.persistence.ApplicationRepository;
import ru.hackathon.hiring.persistence.CandidateRepository;
import ru.hackathon.hiring.persistence.Database;

import java.util.List;

public final class ApplicationService {

    private final Database db;
    private final ApplicationRepository applications;
    private final CandidateRepository candidates;
    private final VacancyService vacancyService;

    public ApplicationService(Database db, ApplicationRepository applications,
            CandidateRepository candidates, VacancyService vacancyService) {
        this.db = db;
        this.applications = applications;
        this.candidates = candidates;
        this.vacancyService = vacancyService;
    }

    public JobApplication propose(Actor actor, ProposeRequest request) {
        String vacancyId = Validation.requireText("vacancy_id", request.vacancyId());
        String candidateId = Validation.requireText("candidate_id", request.candidateId());
        return db.inWriteTransaction(() -> {
            Vacancy vacancy = vacancyService.requireVisible(actor, vacancyId);
            if (candidates.findById(candidateId).isEmpty()) {
                throw new NotFoundException("Кандидат " + candidateId + " не найден");
            }
            vacancy.requireOpen();
            if (applications.isProposed(vacancyId, candidateId)) {
                throw new ConflictException("Кандидат " + candidateId + " уже предложен на вакансию " + vacancyId);
            }
            JobApplication application = new JobApplication(
                    applications.nextId(), vacancyId, candidateId, ApplicationStatus.PROPOSED);
            applications.insert(application);
            applications.appendHistory(application.applicationId(),
                    HistoryEntry.now(null, ApplicationStatus.PROPOSED, actor.role(), null));
            return application;
        });
    }

    public List<ProposedCandidate> listByVacancy(Actor actor, String vacancyId) {
        return db.inReadTransaction(() -> {
            vacancyService.requireVisible(actor, vacancyId);
            return applications.findByVacancy(vacancyId);
        });
    }

    public JobApplication accept(Actor actor, String applicationId) {
        return db.inWriteTransaction(() ->
                transition(actor, loadVisible(actor, applicationId), ApplicationTransition.ACCEPT, null));
    }

    public JobApplication reject(Actor actor, String applicationId, RejectRequest request) {
        return db.inWriteTransaction(() -> {
            VisibleApplication visible = loadVisible(actor, applicationId);
            String reason = Validation.requireText("reason", request.reason());
            return transition(actor, visible, ApplicationTransition.REJECT, reason);
        });
    }

    public JobApplication confirmOffer(Actor actor, String applicationId) {
        return db.inWriteTransaction(() -> {
            JobApplication confirmed = transition(
                    actor, loadVisible(actor, applicationId), ApplicationTransition.CONFIRM_OFFER, null);
            applications.createChecklist(applicationId, ChecklistItem.INITIAL_ITEMS);
            return confirmed;
        });
    }

    public JobApplication start(Actor actor, String applicationId) {
        return db.inWriteTransaction(() ->
                transition(actor, loadVisible(actor, applicationId), ApplicationTransition.START, null));
    }

    public List<HistoryEntry> history(Actor actor, String applicationId) {
        return db.inReadTransaction(() -> {
            loadVisible(actor, applicationId);
            return applications.findHistory(applicationId);
        });
    }

    public List<ChecklistItem> checklist(Actor actor, String applicationId) {
        return db.inReadTransaction(() -> {
            loadVisible(actor, applicationId);
            return applications.findChecklist(applicationId);
        });
    }

    public ChecklistItem updateChecklistItem(Actor actor, String applicationId, String itemCode,
            ChecklistUpdateRequest request) {
        return db.inWriteTransaction(() -> {
            loadVisible(actor, applicationId);
            if (request.completed() == null) {
                throw new ValidationException("Поле completed обязательно и должно быть true или false");
            }
            List<ChecklistItem> items = applications.findChecklist(applicationId);
            if (items.isEmpty()) {
                throw new ConflictException("Чек-лист релокации для кандидатуры " + applicationId + " ещё не создан");
            }
            ChecklistItem updated = items.stream()
                    .filter(item -> item.itemCode().equals(itemCode))
                    .findFirst()
                    .orElseThrow(() -> new NotFoundException("Пункт чек-листа " + itemCode + " не найден"))
                    .withCompleted(request.completed());
            applications.updateChecklistItem(applicationId, updated);
            return updated;
        });
    }

    private JobApplication transition(Actor actor, VisibleApplication visible,
            ApplicationTransition transition, String reason) {
        visible.vacancy().requireOpen();
        JobApplication updated = visible.application().apply(transition);
        applications.updateStatus(updated);
        applications.appendHistory(updated.applicationId(),
                HistoryEntry.now(transition.from(), transition.to(), actor.role(), reason));
        return updated;
    }

    private VisibleApplication loadVisible(Actor actor, String applicationId) {
        JobApplication application = applications.findById(applicationId)
                .orElseThrow(() -> new NotFoundException("Кандидатура " + applicationId + " не найдена"));
        Vacancy vacancy = vacancyService.requireVisible(actor, application.vacancyId());
        return new VisibleApplication(application, vacancy);
    }

    private record VisibleApplication(JobApplication application, Vacancy vacancy) {
    }

    public record ProposeRequest(String vacancyId, String candidateId) {
    }

    public record RejectRequest(String reason) {
    }

    public record ChecklistUpdateRequest(Boolean completed) {
    }
}
