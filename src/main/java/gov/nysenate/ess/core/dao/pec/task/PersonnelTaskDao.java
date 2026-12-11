package gov.nysenate.ess.core.dao.pec.task;

import gov.nysenate.ess.core.dao.base.BaseDao;
import gov.nysenate.ess.core.model.pec.PersonnelTask;
import gov.nysenate.ess.core.model.pec.ethics.DateRangedEthicsCode;
import gov.nysenate.ess.core.model.pec.knowbe4.KnowBe4AssignmentID;

import java.util.HashMap;
import java.util.List;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * DAO for retrieving {@link PersonnelTask}s
 */
public interface PersonnelTaskDao extends BaseDao {

    /**
     * Get all {@link PersonnelTask}s
     * @return {@link List<PersonnelTask>}
     */
    List<PersonnelTask> getAllTasks();

    /**
     * Get a task by its id.
     * @param taskId int
     * @return {@link PersonnelTask}
     */
    PersonnelTask getPersonnelTask(int taskId);

    /**
     * Update a personnel assigned task completion status
     * @throws gov.nysenate.ess.core.dao.pec.assignment.PersonnelTaskAssignmentNotFoundEx if the assignment does not exist
     */
    void updatePersonnelAssignedTaskCompletion(int empID, int updateEmpID, boolean completed, int taskID);

    /**
     * Update a personnel assigned task active status
     * @throws gov.nysenate.ess.core.dao.pec.assignment.PersonnelTaskAssignmentNotFoundEx if the assignment does not exist
     */
    void updatePersonnelAssignedActiveStatus(int empID, int updateEmpID, boolean activeStatus, int taskID);

    /**
     * Get a hash map of everfi content ID's to personnel task ids
     */
    HashMap<Integer, String> getEverfiContentIDs();

    /**
     * Get a hash map of everfi Assignment ID's to personnel task ids
     */
    HashMap<Integer, Integer> getEverfiAssignmentIDs();

    /**
     * Get a hash map of Knowbe4s Assignment ID's to personnel task ids
     * @return
     */
    public List<KnowBe4AssignmentID> getKnowBe4AssignmentIDs();

    /**
     * Update the ethics live codes table in the database with new codes
     */
    void updateEthicsCode(String code, int taskId, int sequenceNo, String startDate, String endDate);

    void insertEthicsCode(int taskId, int sequenceNo, String Label, String code, LocalDateTime StartDate, LocalDateTime endDate);

    List<DateRangedEthicsCode> getEthicsCodes();

    void insertPersonnelAssignedTask(int empID, int updateEmpID, int taskID);
}
