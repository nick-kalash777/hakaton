package ru.hackathon.hiring;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AdditionalTasksTest extends ApiTestBase {

    @BeforeEach
    void proposeCandidates() {
        post(RECRUITER, "/candidates", """
                {"name":"Анна \\"Ann\\", QA","specialization":"QA","experience_years":3,"salary_expectation":100000}""");
        post(RECRUITER, "/applications", "{\"vacancy_id\":\"V1\",\"candidate_id\":\"K1\"}");
        post(RECRUITER, "/applications", "{\"vacancy_id\":\"V1\",\"candidate_id\":\"K4\"}");
        post(C1, "/applications/A1/accept");
    }

    @Test
    void exportsApplicationsToCsv() {
        ApiResponse csv = get(RECRUITER, "/vacancies/V1/applications/csv");

        assertEquals(200, csv.status());
        assertEquals("text/csv; charset=utf-8", csv.header("Content-Type"));
        assertEquals("attachment; filename=\"applications-V1.csv\"", csv.header("Content-Disposition"));
        assertEquals("""
                "application_id","candidate_id","candidate_name","status"\r
                "A1","K1","Иван","accepted"\r
                "A2","K4","Анна ""Ann"", QA","proposed"\r
                """, csv.body());
        assertEquals(200, get(C1, "/vacancies/V1/applications/csv").status());
        assertRejectedWithoutChanges(403, C2, "GET", "/vacancies/V1/applications/csv", "");
    }

    @Test
    void countsApplicationsByVacancy() {
        assertEquals(parseJson("""
                [
                  {"vacancy_id":"V1","title":"Java-разработчик","applications_count":2},
                  {"vacancy_id":"V2","title":"QA-инженер","applications_count":0}
                ]"""), get(RECRUITER, "/analytics/vacancies").json());

        assertEquals(parseJson("""
                [
                  {"vacancy_id":"V2","title":"QA-инженер","applications_count":0}
                ]"""), get(C2, "/analytics/vacancies").json());
    }
}
