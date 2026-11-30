package school_management_system.com.school_management_system.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Upgrades a database that is at V46 and already holds rows breaking the new
 * rules. The upgrade must succeed, keep every row, flag the bad ones and
 * enforce the rules from then on.
 */
class MigrationUpgradeTest {

    private static Connection connection;
    private static long student;
    private static long overpaid;
    private static long firstGenerated;
    private static long secondGenerated;
    private static long olderGrade;
    private static long newerGrade;
    private static long enrollment;
    private static long paymentsBefore;
    private static long invoicesBefore;

    @BeforeAll
    static void upgradeFromV46WithBadData() throws SQLException {
        TestDatabase database = TestDatabase.createNew();
        flyway(database, "46").migrate();
        connection = DriverManager.getConnection(database.url(), database.username(), database.password());

        long teacher = insert("insert into teachers (first_name, last_name, email) "
                + "values ('Upgrade', 'Teacher', 'upgrade.teacher@test.invalid')");
        long subject = insert("insert into subjects (name, code) values ('Upgrade Subject', 'UPG-1')");
        long classRoom = insert("insert into class_rooms (name, grade_level, capacity, teacher_id) "
                + "values ('Upgrade Room', 5, 30, " + teacher + ")");
        student = insert("insert into students (first_name, last_name, email, class_room_id) "
                + "values ('Upgrade', 'Student', 'upgrade.student@test.invalid', " + classRoom + ")");
        long term = insert("insert into terms (name, start_date, end_date, is_current) "
                + "values ('Older current', '2020-01-01', '2020-06-30', true)");
        insert("insert into terms (name, start_date, end_date, is_current) "
                + "values ('Newer current', '2099-01-01', '2099-06-30', true)");
        enrollment = insert("insert into enrollments (student_id, subject_id, enrolled_date, status, term_id) "
                + "values (" + student + ", " + subject + ", '2020-01-02', 'ACTIVE', " + term + ")");
        insert("insert into attendances (enrollment_id, attendance_date, status) "
                + "values (" + enrollment + ", '2020-01-03', 'PRESENT')");

        overpaid = invoice("null", "100.00");
        payment(overpaid, "80.00");
        payment(overpaid, "80.00");

        long fee = insert("insert into fee_structures (grade_level, term_id, description, amount) "
                + "values (5, " + term + ", 'Upgrade fee', 50.00)");
        firstGenerated = invoice(Long.toString(fee), "50.00");
        secondGenerated = invoice(Long.toString(fee), "50.00");

        olderGrade = grade(70);
        newerGrade = grade(80);

        for (int i = 0; i < 2; i++) {
            insert("insert into check_ins (requester_role, student_id, check_in_time, check_in_ip_address) "
                    + "values ('STUDENT', " + student + ", now(), '127.0.0.1')");
            insert("insert into timetables (title, day_of_week, start_time, end_time, room, class_room_id, "
                    + "subject_id, teacher_id) values ('Slot', 'SUNDAY', '03:00', '04:00', 'Upgrade Lab', "
                    + classRoom + ", " + subject + ", " + teacher + ")");
        }
        paymentsBefore = count("select count(*) from payments");
        invoicesBefore = count("select count(*) from invoices");

        flyway(database, "latest").migrate();
    }

    @AfterAll
    static void close() throws SQLException {
        connection.close();
    }

    @Test
    void keepsEveryFinancialRow() throws SQLException {
        assertThat(count("select count(*) from payments")).isEqualTo(paymentsBefore);
        assertThat(count("select count(*) from invoices")).isEqualTo(invoicesBefore);
    }

    @Test
    void backfillsPaidAmountsAndFlagsOverpayment() throws SQLException {
        assertThat(count("select count(*) from invoices where id = " + overpaid
                + " and paid_amount = 160.00 and legacy_overpaid")).isOne();
        assertThat(notes("invoices", overpaid)).isOne();
    }

    @Test
    void keepsTheEarliestGeneratedInvoiceAndFlagsTheDuplicate() throws SQLException {
        assertThat(count("select count(*) from invoices where id = " + firstGenerated + " and not legacy_duplicate"))
                .isOne();
        assertThat(count("select count(*) from invoices where id = " + secondGenerated + " and legacy_duplicate"))
                .isOne();
    }

    @Test
    void keepsTheNewestGradeAndFlagsTheOlderOne() throws SQLException {
        assertThat(count("select count(*) from grades where id = " + olderGrade + " and legacy_duplicate")).isOne();
        assertThat(count("select count(*) from grades where id = " + newerGrade + " and not legacy_duplicate"))
                .isOne();
        assertThatThrownBy(() -> grade(90)).hasMessageContaining("grades_enrollment_exam_uq");
    }

    @Test
    void leavesOneCurrentTermAndOneUsableOpenCheckIn() throws SQLException {
        assertThat(count("select count(*) from terms where is_current")).isOne();
        assertThat(count("select count(*) from terms where is_current and name = 'Newer current'")).isOne();
        assertThat(count("select count(*) from check_ins where student_id = " + student
                + " and check_out_time is null and not legacy_duplicate")).isOne();
    }

    @Test
    void exemptsTheOldOverlapAndBlocksNewOnes() throws SQLException {
        assertThat(count("select count(*) from timetables where title = 'Slot' and conflict_exempt")).isOne();
        assertThatThrownBy(() -> insert("insert into timetables (title, day_of_week, start_time, end_time, room) "
                + "values ('Clash', 'SUNDAY', '03:30', '04:30', ' upgrade lab ')"))
                .hasMessageContaining("timetables_room_no_overlap");
    }

    @Test
    void backfillsTheClassroomSnapshot() throws SQLException {
        assertThat(count("select count(*) from attendances where enrollment_id = " + enrollment
                + " and class_room_id is not null")).isOne();
    }

    @Test
    void rejectsNewRowsThatBreakCheckConstraints() {
        assertThatThrownBy(() -> grade(101)).isInstanceOf(SQLException.class);
        assertThatThrownBy(() -> payment(overpaid, "-1.00")).hasMessageContaining("payments_sign_check");
    }

    @Test
    void numbersExistingStudentsAndStartsTheirHistory() throws SQLException {
        assertThat(count("select count(*) from students where id = " + student
                + " and student_number ~ '^STU-[0-9]{4}-[0-9]{5}$'")).isOne();
        assertThat(count("select count(*) from class_room_memberships where student_id = " + student
                + " and end_date is null and backfilled")).isOne();
        assertThat(count("select count(*) from homeroom_assignments where end_date is null and backfilled")).isOne();
        // Admission dates are unknown for old rows and are not invented.
        assertThat(count("select count(*) from students where admission_date is not null")).isZero();
    }

    @Test
    void publishesExistingGradesWithTheLetterTheyShowed() throws SQLException {
        assertThat(count("select count(*) from grades where id = " + newerGrade
                + " and status = 'PUBLISHED' and letter_grade = 'B' and grade_point = 3.00 and score = 80")).isOne();
        assertThat(count("select count(*) from grade_bands b join grading_scales s on s.id = b.grading_scale_id "
                + "where s.academic_year_id is null")).isEqualTo(5);
    }

    @Test
    void addsTheAttendanceRulesAndLeavesOldMoneyUntouched() throws SQLException {
        assertThat(count("select count(*) from attendance_policy where notify_on_absence "
                + "and absence_threshold = 5 and late_threshold = 5 and teacher_edit_window_days is null")).isOne();
        assertThat(count("select count(*) from invoices where id = " + overpaid
                + " and adjustment_amount = 0 and paid_amount = 160.00")).isOne();
        // Existing absences raise no alerts and no history is invented.
        assertThat(count("select (select count(*) from attendance_alerts) "
                + "+ (select count(*) from attendance_history)")).isZero();
    }

    @Test
    void copiesSubjectDetailsOntoOldEnrollmentsAndSaysTheyWereBackfilled() throws SQLException {
        assertThat(count("select count(*) from enrollments e join subjects s on s.id = e.subject_id "
                + "where e.id = " + enrollment + " and e.subject_name = s.name and e.subject_code = s.code "
                + "and e.credits = coalesce(s.credits, 1) and e.snapshot_backfilled")).isOne();
    }

    private static Flyway flyway(TestDatabase database, String target) {
        return Flyway.configure()
                .dataSource(database.url(), database.username(), database.password())
                .locations("classpath:db/migration")
                .target(target)
                .load();
    }

    private static long invoice(String feeStructureId, String amount) throws SQLException {
        return insert("insert into invoices (student_id, description, amount, due_date, status, fee_structure_id) "
                + "values (" + student + ", 'Upgrade invoice', " + amount + ", '2020-02-01', 'UNPAID', "
                + feeStructureId + ")");
    }

    private static long payment(long invoiceId, String amount) throws SQLException {
        return insert("insert into payments (invoice_id, amount, paid_date, method) values (" + invoiceId + ", "
                + amount + ", '2020-01-15', 'CASH')");
    }

    private static long grade(int score) throws SQLException {
        return insert("insert into grades (enrollment_id, exam_type, score, exam_date) values (" + enrollment
                + ", 'MIDTERM', " + score + ", '2020-03-01')");
    }

    private static long notes(String table, long rowId) throws SQLException {
        return count("select count(*) from data_migration_notes where table_name = '" + table + "' and row_id = "
                + rowId);
    }

    private static long insert(String sql) throws SQLException {
        return count(sql + " returning id");
    }

    private static long count(String sql) throws SQLException {
        try (Statement statement = connection.createStatement(); ResultSet result = statement.executeQuery(sql)) {
            result.next();
            return result.getLong(1);
        }
    }
}
