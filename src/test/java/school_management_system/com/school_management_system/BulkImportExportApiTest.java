package school_management_system.com.school_management_system;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import school_management_system.com.school_management_system.support.ApiClient;
import school_management_system.com.school_management_system.support.ApiTestBase;
import tools.jackson.databind.JsonNode;

class BulkImportExportApiTest extends ApiTestBase {

    private static final String HEADER = "firstName,lastName,email,dateOfBirth,phoneNumber,classRoomId,admissionDate\r\n";

    @Test
    void checkingAFileCreatesNothingAndImportingCreatesEveryRow() {
        long classRoom = newClassRoom(7, 10, null);
        String first = email();
        String second = email();
        String file = HEADER
                + "Dara,Sok," + first + ",2012-03-04,+855 12 000 000," + classRoom + ",\r\n"
                + "\"Chan, Jr\",Kim," + second + ",,,,\r\n"
                + ",,,,,,\r\n";

        ApiClient.Response checked = upload("students", file, true).expect(200);

        assertThat(checked.body().get("totalRows").asInt()).isEqualTo(2);
        assertThat(checked.body().get("importedRows").asInt()).isZero();
        assertThat(checked.body().get("errors")).isEmpty();
        assertThat(studentsWithEmail(first, second)).isZero();

        ApiClient.Response imported = upload("students", file, false).expect(200);

        assertThat(imported.body().get("importedRows").asInt()).isEqualTo(2);
        assertThat(studentsWithEmail(first, second)).isEqualTo(2);
        String export = admin.get("/api/exports/students?classRoomId=" + classRoom).expect(200).text();
        assertThat(export).contains("Dara", first, "'+855 12 000 000", "2012-03-04").doesNotContain(second);
    }

    @Test
    void oneBadRowStopsTheWholeFileAndEveryProblemIsReported() {
        long classRoom = newClassRoom(7, 10, null);
        String good = email();
        String repeated = email();
        String existing = newStudent(null).email();
        String file = HEADER
                + "Good,Row," + good + ",,,,\r\n"
                + ",NoFirstName,not-an-email,,,,\r\n"
                + "Bad,Dates," + email() + ",04/03/2012,,abc,2999-01-01\r\n"
                + "First,Use," + repeated + ",,,,\r\n"
                + "Second,Use," + repeated.toUpperCase() + ",,,,\r\n"
                + "Already,There," + existing.toUpperCase() + ",,,,\r\n"
                + "No,Room," + email() + ",,,999999999,\r\n"
                + "Long,Phone," + email() + ",," + "1".repeat(51) + "," + classRoom + ",\r\n"
                + "Too,Few\r\n";

        JsonNode result = upload("students", file, false).expect(422).body();

        assertThat(result.get("importedRows").asInt()).isZero();
        assertThat(problems(result)).contains(
                "3:firstName", "3:email", "4:dateOfBirth", "4:classRoomId", "4:admissionDate",
                "6:email", "7:email", "8:classRoomId", "9:phoneNumber", "10:null");
        assertThat(problems(result)).noneMatch(p -> p.startsWith("2:") || p.startsWith("5:"));
        assertThat(studentsWithEmail(good, repeated)).isZero();
    }

    @Test
    void rowsBeyondTheFreeSeatsAreNamed() {
        long classRoom = newClassRoom(7, 2, null);
        newStudent(classRoom);
        String file = HEADER
                + "One,Fits," + email() + ",,," + classRoom + ",\r\n"
                + "Two,DoesNot," + email() + ",,," + classRoom + ",\r\n";

        JsonNode result = upload("students", file, false).expect(422).body();

        assertThat(problems(result)).containsExactly("3:classRoomId");
    }

    @Test
    void twoImportsCannotShareTheLastSeat() {
        long classRoom = newClassRoom(7, 1, null);
        List<String> files = List.of(
                HEADER + "Racer,A," + email() + ",,," + classRoom + ",\r\n",
                HEADER + "Racer,B," + email() + ",,," + classRoom + ",\r\n");

        List<ApiClient.Response> responses = inParallel(2, i -> upload("students", files.get(i), false));

        assertThat(count(responses, 200)).isEqualTo(1);
        assertThat(count(responses, 422)).isEqualTo(1);
    }

    @Test
    void wrongFilesAreRejectedWithAReason() {
        assertThat(upload("students", "", false).expect(400).text()).contains("empty");
        assertThat(upload("students", HEADER, false).expect(400).text()).contains("no data rows");
        assertThat(upload("students", "firstName,email\r\na,b\r\n", false).expect(400).text())
                .contains("lastName");
        assertThat(upload("students", "firstName,lastName,email,role\r\na,b,c,ADMIN\r\n", false).expect(400).text())
                .contains("Unknown column 'role'");
        StringBuilder tooMany = new StringBuilder("firstName,lastName,email\r\n");
        for (int i = 0; i <= 500; i++) {
            tooMany.append("A,B,c").append(i).append("@test.invalid\r\n");
        }
        assertThat(upload("students", tooMany.toString(), false).expect(400).text()).contains("at most 500");
        upload("students", "x".repeat(1024 * 1024 + 1), false).expect(413);
    }

    @Test
    void teachersAreImportedAndExportedSafely() {
        String email = email();
        String file = "firstName,lastName,email\r\n\"=HYPERLINK(\"\"x\"\")\",Teacher," + email + "\r\n";

        upload("teachers", file, false).expect(200);

        assertThat(admin.get("/api/exports/teachers").expect(200).text()).contains("\"'=HYPERLINK(", email);
        assertThat(problems(upload("teachers", file, false).expect(422).body())).containsExactly("2:email");
    }

    @Test
    void templatesCanBeDownloadedAndAreAccepted() {
        ApiClient.Response template = admin.get("/api/imports/students/template").expect(200);

        assertThat(template.header("Content-Type")).startsWith("text/csv");
        assertThat(template.header("Content-Disposition")).contains("students-template.csv");
        assertThat(template.text()).contains("firstName,lastName,email");
        upload("students", template.text() + "A,B," + email() + ",,,,\r\n", true).expect(200);
        admin.get("/api/imports/teachers/template").expect(200);
    }

    @Test
    void onlyAdministratorsMayImportOrExport() {
        Person teacher = newTeacher();

        for (ApiClient client : List.of(teacher.api(), newStudent(null).api())) {
            client.get("/api/exports/students").expect(403);
            client.get("/api/exports/teachers").expect(403);
            client.get("/api/imports/students/template").expect(403);
            client.upload("/api/imports/teachers", "t.csv",
                    ("firstName,lastName,email\r\nA,B," + email() + "\r\n").getBytes(StandardCharsets.UTF_8))
                    .expect(403);
        }
        anonymous.get("/api/exports/students").expect(401);
    }

    private ApiClient.Response upload(String kind, String content, boolean dryRun) {
        return admin.upload("/api/imports/" + kind + "?dryRun=" + dryRun, kind + ".csv",
                content.getBytes(StandardCharsets.UTF_8));
    }

    private static String email() {
        return unique("import") + "@test.invalid";
    }

    private long studentsWithEmail(String... emails) {
        String export = admin.get("/api/exports/students").expect(200).text();
        return java.util.Arrays.stream(emails).filter(export::contains).count();
    }

    private static List<String> problems(JsonNode result) {
        List<String> problems = new ArrayList<>();
        for (JsonNode error : result.get("errors")) {
            JsonNode column = error.get("column");
            problems.add(error.get("row").asInt() + ":" + (column.isNull() ? "null" : column.asString()));
        }
        return problems;
    }
}
