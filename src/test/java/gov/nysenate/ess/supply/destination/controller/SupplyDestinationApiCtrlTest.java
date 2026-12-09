package gov.nysenate.ess.supply.destination.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.google.common.collect.ImmutableSet;
import gov.nysenate.ess.core.annotation.UnitTest;
import gov.nysenate.ess.core.controller.api.ExceptionApiCtrl;
import gov.nysenate.ess.core.model.auth.EssRole;
import gov.nysenate.ess.core.model.auth.SenatePerson;
import gov.nysenate.ess.core.model.personnel.Employee;
import gov.nysenate.ess.core.model.personnel.ResponsibilityHead;
import gov.nysenate.ess.core.model.unit.Address;
import gov.nysenate.ess.core.model.unit.Location;
import gov.nysenate.ess.core.model.unit.LocationId;
import gov.nysenate.ess.core.service.personnel.EmployeeInfoService;
import gov.nysenate.ess.core.service.security.authorization.permission.EmployeePermissionFactory;
import gov.nysenate.ess.core.util.OutputUtils;
import gov.nysenate.ess.supply.authorization.SupplyPermissionFactory;
import gov.nysenate.ess.supply.destination.DestinationService;
import org.apache.shiro.authz.Permission;
import org.apache.shiro.authz.UnauthorizedException;
import org.apache.shiro.subject.SimplePrincipalCollection;
import org.apache.shiro.subject.Subject;
import org.apache.shiro.util.ThreadContext;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.experimental.categories.Category;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

@Category(UnitTest.class)
public class SupplyDestinationApiCtrlTest {

    private static final int EMPLOYEE_ID = 1001;
    private static final int OTHER_EMPLOYEE_ID = 2002;

    private final Subject subject = mock(Subject.class);
    private final EmployeeInfoService employeeService = mock(EmployeeInfoService.class);
    private final DestinationService destinationService = mock(DestinationService.class);

    @Before
    public void setUp() {
        when(employeeService.getEmployee(anyInt())).thenAnswer(inv -> employee(inv.getArgument(0)));
        when(destinationService.employeeDestinations(any())).thenAnswer(inv ->
                Set.of(destinationOf(inv.<Employee>getArgument(0).getEmployeeId())));
        ThreadContext.bind(subject);
    }

    @After
    public void tearDown() {
        ThreadContext.unbindSubject();
    }

    @Test
    public void employeeGetsTheirOwnDestinations() throws Exception {
        callAs(EMPLOYEE_ID);

        Response response = getDestinations(EMPLOYEE_ID);

        assertEquals(200, response.status());
        assertEquals(List.of(codeOf(EMPLOYEE_ID)), response.destinationCodes());
    }

    @Test
    public void employeeCannotGetAnotherEmployeesDestinations() throws Exception {
        callAs(EMPLOYEE_ID);

        Response response = getDestinations(OTHER_EMPLOYEE_ID);

        assertEquals(401, response.status());
        assertEquals("UNAUTHORIZED", response.body().at("/status/code").asText());
    }

    @Test
    public void supplyEmployeeGetsAnotherEmployeesDestinations() throws Exception {
        callAs(EMPLOYEE_ID, EssRole.SUPPLY_EMPLOYEE);

        Response response = getDestinations(OTHER_EMPLOYEE_ID);

        assertEquals(200, response.status());
        assertEquals(List.of(codeOf(OTHER_EMPLOYEE_ID)), response.destinationCodes());
    }

    /* --- helpers --- */

    private record Response(int status, JsonNode body) {
        List<String> destinationCodes() {
            return StreamSupport.stream(body.get("result").spliterator(), false)
                    .map(location -> location.get("code").asText())
                    .toList();
        }
    }

    private Response getDestinations(int empId) throws Exception {
        SupplyDestinationApiCtrl controller = new SupplyDestinationApiCtrl();
        ReflectionTestUtils.setField(controller, "employeeService", employeeService);
        ReflectionTestUtils.setField(controller, "destinationService", destinationService);
        MockMvc mvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new ExceptionApiCtrl())
                .setMessageConverters(new MappingJackson2HttpMessageConverter(OutputUtils.jsonMapper))
                .build();
        MockHttpServletResponse response = mvc.perform(get("/api/v1/supply/destinations/" + empId))
                .andReturn().getResponse();
        return new Response(response.getStatus(), OutputUtils.jsonMapper.readTree(response.getContentAsString()));
    }

    private void callAs(int empId, EssRole... extraRoles) {
        ImmutableSet<Enum<?>> roles = ImmutableSet.<Enum<?>>builder()
                .add(EssRole.SENATE_EMPLOYEE).add(extraRoles).build();
        Employee employee = employee(empId);
        List<Permission> granted = Stream.of(new EmployeePermissionFactory(), new SupplyPermissionFactory())
                .flatMap(factory -> factory.getPermissions(employee, roles).stream())
                .toList();
        SenatePerson person = mock(SenatePerson.class);
        when(person.getEmployeeId()).thenReturn(empId);
        when(subject.getPrincipal()).thenReturn(person);
        when(subject.getPrincipals()).thenReturn(new SimplePrincipalCollection(person, "EssLdapDbAuthzRealm"));
        when(subject.isPermitted(any(Permission.class))).thenAnswer(inv ->
                granted.stream().anyMatch(p -> p.implies(inv.getArgument(0))));
        doAnswer(inv -> {
            if (!subject.isPermitted(inv.<Permission>getArgument(0))) {
                throw new UnauthorizedException("Subject does not have permission " + inv.getArgument(0));
            }
            return null;
        }).when(subject).checkPermission(any(Permission.class));
    }

    private static Employee employee(int empId) {
        Employee employee = new Employee();
        employee.setEmployeeId(empId);
        employee.setWorkLocation(destinationOf(empId));
        return employee;
    }

    private static Location destinationOf(int empId) {
        return new Location(LocationId.ofString(codeOf(empId) + "-W"), new Address(), new ResponsibilityHead(), "", true);
    }

    private static String codeOf(int empId) {
        return "L" + empId;
    }
}
