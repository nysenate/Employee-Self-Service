package gov.nysenate.ess.supply.synchronization.controller;

import com.google.common.collect.ImmutableSet;
import gov.nysenate.ess.core.annotation.UnitTest;
import gov.nysenate.ess.core.model.auth.EssRole;
import gov.nysenate.ess.core.model.personnel.Employee;
import gov.nysenate.ess.core.model.unit.Location;
import gov.nysenate.ess.core.model.unit.LocationId;
import gov.nysenate.ess.supply.authorization.SupplyPermissionFactory;
import gov.nysenate.ess.supply.fixtures.RequisitionFixture;
import gov.nysenate.ess.supply.requisition.model.Requisition;
import gov.nysenate.ess.supply.requisition.service.RequisitionService;
import gov.nysenate.ess.supply.synchronization.model.RequisitionSyncAttempt;
import gov.nysenate.ess.supply.synchronization.service.RequisitionSyncAttemptService;
import org.apache.shiro.authz.AuthorizationException;
import org.apache.shiro.authz.Permission;
import org.apache.shiro.authz.UnauthorizedException;
import org.apache.shiro.subject.Subject;
import org.junit.Before;
import org.junit.Test;
import org.junit.experimental.categories.Category;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@Category(UnitTest.class)
public class RequisitionSyncAttemptCtrlTest {
    private static final int UNKNOWN_REQ_ID = 999;
    private static final Location ELSEWHERE = new Location(new LocationId("B11", 'W'));

    private final Requisition requisition = RequisitionFixture.baseRequisition();
    private final int reqId = requisition.getRequisitionId();
    private final List<RequisitionSyncAttempt> attempts =
            List.of(new RequisitionSyncAttempt(reqId, 1, 1, LocalDateTime.of(2016, 1, 1, 1, 1)));

    private final RequisitionService requisitionService = mock(RequisitionService.class);
    private final RequisitionSyncAttemptService syncAttemptService = mock(RequisitionSyncAttemptService.class);
    private final Subject subject = mock(Subject.class);
    private List<Permission> granted = List.of();
    private final RequisitionSyncAttemptCtrl controller = new RequisitionSyncAttemptCtrl(syncAttemptService, requisitionService) {
        @Override protected Subject getSubject() { return subject; }
    };

    @Before
    public void setUp() {
        when(requisitionService.getRequisitionById(reqId)).thenReturn(Optional.of(requisition));
        when(requisitionService.getRequisitionById(UNKNOWN_REQ_ID)).thenReturn(Optional.empty());
        when(syncAttemptService.getSyncAttemptsByReqId(reqId)).thenReturn(attempts);
        when(subject.isPermitted(any(Permission.class)))
                .thenAnswer(invocation -> isGranted(invocation.getArgument(0)));
        doAnswer(invocation -> {
            if (!isGranted(invocation.getArgument(0))) {
                throw new UnauthorizedException();
            }
            return null;
        }).when(subject).checkPermission(any(Permission.class));
    }

    @Test
    public void employeeWhoIsNeitherCustomerNorAtDestinationIsRefused() {
        callAs(employee(50, ELSEWHERE), EssRole.SENATE_EMPLOYEE);

        assertThrows(AuthorizationException.class, () -> controller.getSyncAttemptById(reqId));
    }

    @Test
    public void unknownRequisitionIsRefused() {
        callAs(employee(50, ELSEWHERE), EssRole.SENATE_EMPLOYEE, EssRole.SUPPLY_EMPLOYEE);

        assertThrows(AuthorizationException.class, () -> controller.getSyncAttemptById(UNKNOWN_REQ_ID));
    }

    @Test
    public void anonymousCallerIsRefused() {
        granted = List.of();

        assertThrows(AuthorizationException.class, () -> controller.getSyncAttemptById(reqId));
    }

    @Test
    public void customerGetsTheAttempts() {
        callAs(employee(requisition.getCustomer().getEmployeeId(), ELSEWHERE), EssRole.SENATE_EMPLOYEE);

        assertServesAttempts(controller.getSyncAttemptById(reqId));
    }

    @Test
    public void employeeAtTheDestinationGetsTheAttempts() {
        callAs(employee(50, requisition.getDestination()), EssRole.SENATE_EMPLOYEE);

        assertServesAttempts(controller.getSyncAttemptById(reqId));
    }

    @Test
    public void supplyEmployeeGetsAnyRequisitionsAttempts() {
        callAs(employee(50, ELSEWHERE), EssRole.SENATE_EMPLOYEE, EssRole.SUPPLY_EMPLOYEE);

        assertServesAttempts(controller.getSyncAttemptById(reqId));
    }

    private void assertServesAttempts(ResponseEntity<List<RequisitionSyncAttempt>> response) {
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(attempts, response.getBody());
    }

    private void callAs(Employee employee, EssRole... roles) {
        granted = new SupplyPermissionFactory()
                .getPermissions(employee, ImmutableSet.copyOf(Arrays.<Enum<?>>asList(roles)));
    }

    private boolean isGranted(Permission requested) {
        return granted.stream().anyMatch(permission -> permission.implies(requested));
    }

    private static Employee employee(int employeeId, Location workLocation) {
        Employee employee = new Employee();
        employee.setEmployeeId(employeeId);
        employee.setWorkLocation(workLocation);
        return employee;
    }
}
