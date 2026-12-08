package gov.nysenate.ess.core.service.pec.external.knowbe4;

import gov.nysenate.ess.core.dao.pec.assignment.PersonnelTaskAssignmentDao;
import gov.nysenate.ess.core.dao.pec.assignment.PersonnelTaskAssignmentNotFoundEx;
import gov.nysenate.ess.core.dao.pec.task.PersonnelTaskDao;
import gov.nysenate.ess.core.dao.personnel.EmployeeDao;
import gov.nysenate.ess.core.model.pec.PersonnelTaskAssignment;
import gov.nysenate.ess.core.model.pec.knowbe4.KnowBe4AssignmentID;
import gov.nysenate.ess.core.service.pec.external.knowbe4.assignment.KnowBe4AssignmentAndProgress;
import gov.nysenate.ess.core.service.pec.external.knowbe4.assignment.KnowBe4AssignmentAndProgressResponse;
import gov.nysenate.ess.core.service.pec.external.knowbe4.assignment.KnowBe4AssignmentUser;
import gov.nysenate.ess.core.service.pec.external.knowbe4.assignment.KnowBe4GetAllTrainingEnrollmentsRequest;
import gov.nysenate.ess.core.service.pec.task.PersonnelTaskService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class KnowBe4RecordService {

    private KnowBe4ApiClient apiClient;
    private EmployeeDao employeeDao;
    private PersonnelTaskAssignmentDao personnelTaskAssignmentDao;
    private PersonnelTaskService personnelTaskService;
    private PersonnelTaskDao personnelTaskDao;

    private List<KnowBe4AssignmentID> knowBe4AssignmentIDList;

    private static final Logger logger = LoggerFactory.getLogger(KnowBe4RecordService.class);

    @Value("${scheduler.knowbe4.sync.enabled:false}")
    private boolean knowBe4SyncEnabled;

    @Autowired
    public KnowBe4RecordService(KnowBe4ApiClient apiClient, EmployeeDao employeeDao,
                                PersonnelTaskAssignmentDao personnelTaskAssignmentDao,
                                PersonnelTaskService personnelTaskService,
                                PersonnelTaskDao personnelTaskDao) {
        this.apiClient = apiClient;
        this.employeeDao = employeeDao;
        this.personnelTaskAssignmentDao = personnelTaskAssignmentDao;
        this.personnelTaskService = personnelTaskService;
        this.personnelTaskDao = personnelTaskDao;
        refreshCaches();
    }

    public void refreshCaches() {
        this.knowBe4AssignmentIDList = personnelTaskDao.getKnowBe4AssignmentIDs();
    }

    @Scheduled(cron = "${scheduler.knowbe4.task.sync.cron}") //At the top of every hour every day
    public void getUpdatesFromKnowBe4() throws IOException {
        if (knowBe4SyncEnabled) {
            refreshCaches();
            contactKnowBe4ForRecords();
        }
    }

    /**
     * Imports the enrollment records of every known KnowBe4 campaign.
     * A campaign that can't be imported does not prevent the others from being imported.
     *
     * @throws IOException after all campaigns were attempted, if any of them failed.
     */
    public void contactKnowBe4ForRecords() throws IOException {
        logger.info("Contacting KnowBe4 for assignment records");

        List<Integer> failedCampaignIds = new ArrayList<>();
        for (KnowBe4AssignmentID knowBe4AssignmentID : this.knowBe4AssignmentIDList) {
            try {
                importCampaign(knowBe4AssignmentID);
            } catch (Exception ex) {
                logger.error("Failed to import KnowBe4 campaign {} for task {}",
                        knowBe4AssignmentID.getID(), knowBe4AssignmentID.getTaskID(), ex);
                failedCampaignIds.add(knowBe4AssignmentID.getID());
            }
        }

        if (!failedCampaignIds.isEmpty()) {
            throw new IOException("Failed to import KnowBe4 campaigns: " + failedCampaignIds);
        }
        logger.info("Finished Processing KnowBe4 assignment records");
    }

    private void importCampaign(KnowBe4AssignmentID knowBe4AssignmentID) throws IOException {
        KnowBe4GetAllTrainingEnrollmentsRequest request =
                new KnowBe4GetAllTrainingEnrollmentsRequest(knowBe4AssignmentID.getID(), apiClient, "true");

        while (request != null) {
            logger.info("Currently Processing KB4 Task {}-{} response Page: {}",
                    knowBe4AssignmentID.getTaskID(), knowBe4AssignmentID.getID(), request.getCursorValue());

            KnowBe4AssignmentAndProgressResponse response = request.fetch();
            if (response == null || response.getAssignmentsAndProgress().isEmpty()) {
                logger.warn("Received an empty page of KnowBe4 records for campaign {}, page {}",
                        knowBe4AssignmentID.getID(), request.getCursorValue());
                return;
            }

            processRecords(response.getAssignmentsAndProgress());
            request = response.getNextCursor() == null ? null : request.next(response);
        }
    }

    /** Processes each record individually, so that a bad record does not prevent the import of the others. */
    private void processRecords(List<KnowBe4AssignmentAndProgress> assignmentAndProgressList) {
        for (KnowBe4AssignmentAndProgress assignmentAndProgress : assignmentAndProgressList) {
            try {
                processRecord(assignmentAndProgress);
            } catch (Exception ex) {
                logger.error("Failed to import KnowBe4 enrollment {} of campaign {}",
                        assignmentAndProgress == null ? null : assignmentAndProgress.getEnrollment_id(),
                        assignmentAndProgress == null ? null : assignmentAndProgress.getCampaign_id(), ex);
            }
        }
    }

    private void processRecord(KnowBe4AssignmentAndProgress assignmentAndProgress) {
        int knowBe4UserEmpId = resolveEmployee(assignmentAndProgress.getUser());
        if (knowBe4UserEmpId == -1) {
            logger.warn("Error importing KB4 Records! Could not find employee with email: " + assignmentAndProgress.getUser().getEmail());
            return;
        }

        Integer knowBe4TaskID = getKnowbe4TaskID(assignmentAndProgress.getCampaign_id());
        // A missing status is treated as incomplete, so the employee is still assigned the training.
        boolean completed = "passed".equalsIgnoreCase(assignmentAndProgress.getStatus());
        LocalDateTime completedAt = assignmentAndProgress.getCompletionDate();

        try {
            PersonnelTaskAssignment currentTaskAssignment =
                    personnelTaskAssignmentDao.getTaskForEmp(knowBe4UserEmpId, knowBe4TaskID);

            if (currentTaskAssignment.isCompleted() || currentTaskAssignment.wasManuallyOverridden()) {
                return;
            }
            else if (currentTaskAssignment.getUpdateEmpId() != null &&
                    currentTaskAssignment.getEmpId() != currentTaskAssignment.getUpdateEmpId()) {
                return;
            }
        }
        catch (PersonnelTaskAssignmentNotFoundEx ex) {
            // The employee does not have this assignment yet, it will be inserted below.
        }

        PersonnelTaskAssignment taskToInsert = new PersonnelTaskAssignment(
                knowBe4TaskID,
                knowBe4UserEmpId,
                knowBe4UserEmpId,
                completedAt,
                completed,
                true,
                LocalDateTime.now(),
                null
        );
        personnelTaskAssignmentDao.updateAssignment(taskToInsert);
    }

    private Integer getKnowbe4TaskID(Integer assignmentID) {

        for (KnowBe4AssignmentID assignment : this.knowBe4AssignmentIDList) {
            if (assignment.getID() == assignmentID) {
                return assignment.getTaskID();
            }
        }
        return null;

    }

    private int resolveEmployee(KnowBe4AssignmentUser assignmentUser) {
        int empid = -1;

        try {
            empid = employeeDao.getEmployeeById(Integer.parseInt(assignmentUser.getEmployee_number())).getEmployeeId();
            return empid;
        } catch (Exception e) {
            logger.debug("Problem with KnowBe4 empid : " + e.getMessage());
        }

        try {
            empid = employeeDao.getEmployeeByEmail(assignmentUser.getEmail()).getEmployeeId();
        } catch (Exception e) {
            logger.debug("Problem with KnowBe4 email : " + e.getMessage());
        }
        return empid;
    }

}
