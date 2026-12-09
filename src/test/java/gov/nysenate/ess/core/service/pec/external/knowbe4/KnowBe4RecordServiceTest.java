package gov.nysenate.ess.core.service.pec.external.knowbe4;

import gov.nysenate.ess.core.annotation.UnitTest;
import gov.nysenate.ess.core.dao.pec.assignment.PersonnelTaskAssignmentDao;
import gov.nysenate.ess.core.dao.pec.assignment.PersonnelTaskAssignmentNotFoundEx;
import gov.nysenate.ess.core.dao.pec.task.PersonnelTaskDao;
import gov.nysenate.ess.core.dao.personnel.EmployeeDao;
import gov.nysenate.ess.core.model.pec.PersonnelTaskAssignment;
import gov.nysenate.ess.core.model.pec.knowbe4.KnowBe4AssignmentID;
import gov.nysenate.ess.core.model.personnel.Employee;
import org.junit.Before;
import org.junit.Test;
import org.junit.experimental.categories.Category;
import org.mockito.ArgumentCaptor;

import java.io.IOException;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@Category(UnitTest.class)
public class KnowBe4RecordServiceTest {
    private static final int FIRST = 100;
    private static final int SECOND = 200;

    private final KnowBe4ApiClient client = mock(KnowBe4ApiClient.class);
    private final PersonnelTaskAssignmentDao assignmentDao = mock(PersonnelTaskAssignmentDao.class);
    private KnowBe4RecordService service;

    @Before
    public void setUp() {
        PersonnelTaskDao taskDao = mock(PersonnelTaskDao.class);
        when(taskDao.getKnowBe4AssignmentIDs())
                .thenReturn(List.of(new KnowBe4AssignmentID(1, FIRST), new KnowBe4AssignmentID(2, SECOND)));
        EmployeeDao employeeDao = mock(EmployeeDao.class);
        when(employeeDao.getEmployeeById(anyInt())).thenAnswer(inv -> {
            Employee emp = new Employee();
            emp.setEmployeeId(inv.getArgument(0));
            return emp;
        });
        when(assignmentDao.getTaskForEmp(anyInt(), anyInt()))
                .thenThrow(new PersonnelTaskAssignmentNotFoundEx(0, 0));
        service = new KnowBe4RecordService(client, employeeDao, assignmentDao, null, taskDao);
    }

    @Test
    public void failedCampaignDoesNotStopOthers() throws IOException {
        respond(FIRST, "true", null);
        respond(SECOND, "true", page(null, record(SECOND, 11, "Passed")));

        IOException ex = assertThrows(IOException.class, service::contactKnowBe4ForRecords);

        assertTrue(ex.getMessage().contains("[" + FIRST + "]"));
        PersonnelTaskAssignment saved = saved(1).get(0);
        assertEquals(11, saved.getEmpId());
        assertTrue(saved.isCompleted());
    }

    @Test(timeout = 10_000)
    public void emptyCampaignDoesNotLoopOrStopOthers() throws IOException {
        respond(FIRST, "true", page(null));
        respond(SECOND, "true", page(null, record(SECOND, 11, "Not Started")));

        service.contactKnowBe4ForRecords();

        assertEquals(2, saved(1).get(0).getTaskId());
    }

    @Test
    public void followsCursorAndReportsFailedLaterPage() throws IOException {
        respond(FIRST, "true", page("abc", record(FIRST, 11, "Passed")));
        respond(FIRST, "abc", page("def", record(FIRST, 12, "Passed")));
        respond(FIRST, "def", null);
        respond(SECOND, "true", page(null, record(SECOND, 13, "Passed")));

        assertThrows(IOException.class, service::contactKnowBe4ForRecords);

        assertEquals(List.of(11, 12, 13), saved(3).stream().map(PersonnelTaskAssignment::getEmpId).toList());
    }

    @Test
    public void badRecordsDoNotStopOthers() throws IOException {
        doThrow(new IllegalStateException("db error"))
                .when(assignmentDao).updateAssignment(argThat(a -> a != null && a.getEmpId() == 11));
        respond(FIRST, "true", page(null, "null", "{\"campaign_id\":100}", record(null, 10, "Passed"),
                record(FIRST, 11, "Passed"), record(FIRST, 12, null)));
        respond(SECOND, "true", page(null, record(SECOND, 13, "Passed")));

        service.contactKnowBe4ForRecords();

        List<PersonnelTaskAssignment> saved = saved(3);
        assertEquals(List.of(11, 12, 13), saved.stream().map(PersonnelTaskAssignment::getEmpId).toList());
        // A missing status still results in an incomplete assignment.
        assertFalse(saved.get(1).isCompleted());
    }

    private List<PersonnelTaskAssignment> saved(int count) {
        ArgumentCaptor<PersonnelTaskAssignment> captor = ArgumentCaptor.forClass(PersonnelTaskAssignment.class);
        verify(assignmentDao, times(count)).updateAssignment(captor.capture());
        return captor.getAllValues();
    }

    private void respond(int campaignId, String cursor, String body) throws IOException {
        when(client.get(argThat(url -> url != null && url.contains("campaign_id=" + campaignId + "&")
                && url.endsWith("&cursor=" + cursor)))).thenReturn(body);
    }

    private static String page(String nextCursor, String... records) {
        return "{\"data\":[%s],\"pagination\":{\"perPage\":500,\"nextCursor\":%s}}"
                .formatted(String.join(",", records), quote(nextCursor));
    }

    private static String record(Integer campaignId, int empId, String status) {
        return "{\"campaign_id\":%s,\"status\":%s,\"user\":{\"employee_number\":\"%d\"}}"
                .formatted(campaignId, quote(status), empId);
    }

    private static String quote(String value) {
        return value == null ? "null" : '"' + value + '"';
    }
}
