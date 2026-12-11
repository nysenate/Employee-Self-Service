package gov.nysenate.ess.core.controller.api.pec;

import gov.nysenate.ess.core.client.response.base.ListViewResponse;
import gov.nysenate.ess.core.client.response.base.SimpleResponse;
import gov.nysenate.ess.core.client.response.error.ErrorCode;
import gov.nysenate.ess.core.client.response.error.ViewObjectErrorResponse;
import gov.nysenate.ess.core.client.view.pec.PersonnelTaskAssignmentIdView;
import gov.nysenate.ess.core.controller.api.BaseRestApiCtrl;
import gov.nysenate.ess.core.dao.pec.assignment.PersonnelTaskAssignmentNotFoundEx;
import gov.nysenate.ess.core.model.auth.EssRole;
import gov.nysenate.ess.core.service.pec.assignment.CsvTaskAssigner;
import gov.nysenate.ess.core.service.pec.assignment.PersonnelTaskAssigner;
import gov.nysenate.ess.core.service.pec.external.PECVideoCSVService;
import gov.nysenate.ess.core.service.pec.notification.PECNotificationService;
import gov.nysenate.ess.core.service.pec.view.EmployeeEmailView;
import org.apache.shiro.authz.AuthorizationException;
import org.apache.shiro.subject.Subject;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.stream.Collectors;

import static gov.nysenate.ess.core.model.auth.SimpleEssPermission.*;
import static org.springframework.web.bind.annotation.RequestMethod.GET;
import static org.springframework.web.bind.annotation.RequestMethod.POST;

@RestController
@RequestMapping(BaseRestApiCtrl.ADMIN_REST_PATH + "/personnel/task")
public class PersonnelTaskAdminApiCtrl extends BaseRestApiCtrl {

    private final PersonnelTaskAssigner taskAssigner;
    private final PECVideoCSVService pecVideoCSVService;
    private final CsvTaskAssigner csvTaskAssigner;

    private final PECNotificationService pecNotificationService;

    @Autowired
    public PersonnelTaskAdminApiCtrl(PersonnelTaskAssigner taskAssigner, PECVideoCSVService pecVideoCSVService,
                                     CsvTaskAssigner csvTaskAssigner, PECNotificationService pecNotificationService) {
        this.taskAssigner = taskAssigner;
        this.pecVideoCSVService = pecVideoCSVService;
        this.csvTaskAssigner = csvTaskAssigner;
        this.pecNotificationService = pecNotificationService;
    }

    /**
     * PEC Reminder Notification API
     * --------------------------
     * Determine personnel tasks for all employees and send emails to remind employees to complete them
     * Usage:
     * (POST)   /api/v1/admin/personnel/task/notify
     * @return {@link SimpleResponse}
     */
    @RequestMapping(value = "/notify", method = POST)
    public SimpleResponse sendNotifications() {
        checkPermission(ADMIN.getPermission());
        pecNotificationService.sendReminderEmails();
        return new SimpleResponse(true,
                "pec notifications complete",
                "pec-notifications-complete");
    }

    /**
     * PEC Assignment & Due Dates For Moodle & Ethics Live
     * ---------------------------------------------------
     *
     * This Api call will generate the assignment date and due dates for moodle and ethics live course for employees
     *
     * Usage:
     * (POST)   /api/v1/admin/personnel/task/generate/taskdates/{overrideExistingDueDates}
     *
     * @return {@link SimpleResponse}
     */
    @RequestMapping(value = "/generate/taskdates/{overrideExistingDueDates}", method = POST)
    public SimpleResponse generateTaskDates(@PathVariable boolean overrideExistingDueDates) {
        checkPermission(ADMIN.getPermission());
        taskAssigner.generateDueDatesForExistingTaskAssignments(overrideExistingDueDates);
        return new SimpleResponse(true,
                "pec task date generation complete",
                "pec-task-date-generation-complete");
    }

    /**
     * Assign Personnel Tasks API
     * --------------------------
     *
     * Determine personnel tasks for all employees and assign those that are missing.
     *
     * Usage:
     * (POST)   /api/v1/admin/personnel/task/assign
     *
     * @return {@link SimpleResponse}
     */
    @RequestMapping(value = "/assign", method = POST)
    public SimpleResponse assignTasks() {
        checkPermission(RUN_PERSONNEL_TASK_ASSIGNER.getPermission());
        pecNotificationService.sendInviteEmails(taskAssigner.assignTasks(true));
        return new SimpleResponse(true,
                "task assignment complete",
                "task-assignment-complete");
    }

    /**
     * Get Invite Emails API
     * --------------------------
     * Determine personnel tasks for all employees and assign those that are missing.
     * Usage:
     * (GET)   /api/v1/admin/personnel/task/scheduledInviteEmails
     * @return {@link ListViewResponse<EmployeeEmailView>}
     */
    @RequestMapping(value = "/scheduledInviteEmails", method = GET)
    public ListViewResponse<EmployeeEmailView> getScheduledInviteEmails() {
        checkHasPermission(COMPLIANCE_REPORT_GENERATION.getPermission(), ADMIN.getPermission());
        var assignableTasks = taskAssigner.assignTasks(false);
        return ListViewResponse.of(pecNotificationService.getInviteEmails(assignableTasks).stream()
                .map(EmployeeEmailView::new).collect(Collectors.toList()));
    }

    /**
     * Get ReminderEmails API
     * --------------------------
     * Determine personnel tasks for all employees and assign those that are missing.
     * Usage:
     * (GET)   /api/v1/admin/personnel/task/scheduledReminderEmails
     * (GET)   /api/v1/admin/personnel/task/scheduledReminderEmails?allNotifs=true
     * @return {@link ListViewResponse<EmployeeEmailView>}
     */
    @RequestMapping(value = "/scheduledReminderEmails", method = GET)
    public ListViewResponse<EmployeeEmailView> getScheduledReminderEmails(
            @RequestParam(name="allNotifs", required = false, defaultValue = "false") boolean allNotifs) {
        checkHasPermission(COMPLIANCE_REPORT_GENERATION.getPermission(), ADMIN.getPermission());
        return ListViewResponse.of(pecNotificationService.getReminderEmails(false, allNotifs)
                .stream().map(EmployeeEmailView::new).collect(Collectors.toList()));
    }

    /**
     * Assign Personnel Tasks for Emp API
     * ----------------------------------
     *
     * Determine personnel tasks for a single employee and assign those that are missing.
     *
     * Usage:
     * (POST)   /api/v1/admin/personnel/task/assign/{empId}
     *
     * Path params:
     * @param empId int - employee id (must be active)
     *
     * @return {@link SimpleResponse}
     */
    @RequestMapping(value = "/assign/{empId:\\d+}", method = POST)
    public SimpleResponse assignTasksForEmp(@PathVariable int empId) {
        checkPermission(RUN_PERSONNEL_TASK_ASSIGNER.getPermission());
        ensureEmpIdActive(empId, "empId");
        pecNotificationService.sendInviteEmails(taskAssigner.assignTasks(empId, true));
        return new SimpleResponse(true,
                "task assignment complete for emp#" + empId,
                "task-assignment-complete");
    }

    /**
     * Parse Out Personnel Tasks for PEC Videos
     * ----------------------------------
     *
     * Process personnel task records from csv files
     *
     * Usage:
     * (POST)   /api/v1/admin/personnel/task/csv
     *
     * Path params:
     *
     * @return {@link SimpleResponse}
     */
    @RequestMapping(value = "/csv", method = POST)
    public SimpleResponse getTasksFromCSV() throws IOException {
        checkPermission(ADMIN.getPermission());
        pecVideoCSVService.processCSVReports();
        return new SimpleResponse(true,
                "Records have been parsed from the CSV files",
                "task-assignment-complete");
    }

    /**
     * Personnel Task Assignment Completion Override API
     * -------------------------------------------------
     *
     * Manually sets the completion status of a task assigned to an employee.
     * The change is recorded as made by the authenticated user.
     *
     * Usage:
     * (POST)   /api/v1/admin/personnel/task/override/completion/{empId}/{taskId}/{completed}
     *
     * @return {@link SimpleResponse}
     */
    @RequestMapping(value = "/override/completion/{empId:\\d+}/{taskId:\\d+}/{completed}", method = POST)
    public SimpleResponse overrideTaskCompletion(@PathVariable int empId,
                                                 @PathVariable int taskId,
                                                 @PathVariable boolean completed) {
        checkCanOverrideAssignments();
        int updateEmpId = getSubjectEmployeeId();
        taskAssigner.updateAssignedTaskCompletion(empId, updateEmpId, completed, taskId);
        return new SimpleResponse(true,
                "Task assignment " + taskId + " was updated for Employee " + empId +
                        " by employee " + updateEmpId + ". Its completion status is " + completed,
                "employee-task-override");
    }

    /**
     * Personnel Task Manual Assignment API
     * ------------------------------------
     *
     * Assigns a task to an employee who does not have it.
     * The change is recorded as made by the authenticated user.
     *
     * Usage:
     * (POST)   /api/v1/admin/personnel/task/override/assign/{empId}/{taskId}
     *
     * @return {@link SimpleResponse}
     */
    @RequestMapping(value = "/override/assign/{empId:\\d+}/{taskId:\\d+}", method = POST)
    public SimpleResponse assignTask(@PathVariable int empId, @PathVariable int taskId) {
        checkCanOverrideAssignments();
        int updateEmpId = getSubjectEmployeeId();
        taskAssigner.insertAssignedTask(empId, updateEmpId, taskId);
        return new SimpleResponse(true,
                "Task assignment " + taskId + " was assigned for Employee " + empId +
                        " by employee " + updateEmpId,
                "employee-task-assign");
    }

    /**
     * Personnel Task Assignment Activation Override API
     * -------------------------------------------------
     *
     * Manually sets the active status of a task assigned to an employee.
     * The change is recorded as made by the authenticated user.
     *
     * Usage:
     * (POST)   /api/v1/admin/personnel/task/override/activation/{empId}/{taskId}/{active}
     *
     * @return {@link SimpleResponse}
     */
    @RequestMapping(value = "/override/activation/{empId:\\d+}/{taskId:\\d+}/{active}", method = POST)
    public SimpleResponse overrideTaskActivation(@PathVariable int empId,
                                                 @PathVariable int taskId,
                                                 @PathVariable boolean active) {
        checkCanOverrideAssignments();
        int updateEmpId = getSubjectEmployeeId();
        taskAssigner.updateAssignedTaskActiveStatus(empId, updateEmpId, active, taskId);
        return new SimpleResponse(true,
                "Task assignment " + taskId + " was updated for Employee " + empId +
                        " by employee " + updateEmpId + ". Its active status is " + active,
                "employee-task-override");
    }

    /**
     * Update Personnel Task Assignment API
     * ------------------------------------
     *
     * This api call updates assigned tasks for multiple employees based off of a csv file
     *
     * Usage:
     * (POST)   /api/v1/admin/personnel/task/override/csv/assign/{sts}
     *
     * @return {@link SimpleResponse}
     */
    @RequestMapping(value = "/override/csv/assign/{sts}", method = POST)
    public SimpleResponse overrideTaskAssignmentFromCSV(@PathVariable boolean sts) throws IOException {
        checkCanOverrideAssignments();
        if (sts) {
            csvTaskAssigner.processCSVForSTSManualAssignments();
        }
        else {
            csvTaskAssigner.processCSVForPersonnelManualAssignments();
        }
        return new SimpleResponse(true,
                "The batch assignment csv was processed successfully",
                "employee-task-override");
    }

    @ExceptionHandler(PersonnelTaskAssignmentNotFoundEx.class)
    @ResponseStatus(value = HttpStatus.NOT_FOUND)
    @ResponseBody
    protected ViewObjectErrorResponse handleAssignmentNotFoundEx(PersonnelTaskAssignmentNotFoundEx ex) {
        return new ViewObjectErrorResponse(
                ErrorCode.PERSONNEL_ASSIGNED_TASK_NOT_FOUND,
                new PersonnelTaskAssignmentIdView(ex.getEmpId(), ex.getTaskId())
        );
    }

    /**
     * Manual assignment overrides are limited to admins and personnel compliance managers.
     * Employees hold PERSONNEL_TASK:POST for themselves, so that permission must not be used here.
     *
     * @throws AuthorizationException if the subject holds neither role.
     */
    private void checkCanOverrideAssignments() {
        Subject subject = getSubject();
        if (!subject.hasRole(EssRole.ADMIN.name())
                && !subject.hasRole(EssRole.PERSONNEL_COMPLIANCE_MANAGER.name())) {
            throw new AuthorizationException("Only admins and personnel compliance managers can override task assignments.");
        }
    }
}
