package gov.nysenate.ess.travel.unit.admin;

import com.fasterxml.jackson.databind.JsonNode;
import gov.nysenate.ess.core.annotation.UnitTest;
import gov.nysenate.ess.core.controller.api.ExceptionApiCtrl;
import gov.nysenate.ess.core.model.auth.SimpleEssPermission;
import gov.nysenate.ess.core.service.notification.slack.service.SlackChatService;
import gov.nysenate.ess.core.util.DateUtils;
import gov.nysenate.ess.core.util.OutputUtils;
import gov.nysenate.ess.travel.admin.MileageRateCtrl;
import gov.nysenate.ess.travel.provider.miles.IrsMileageRateCheckService;
import gov.nysenate.ess.travel.provider.miles.IrsMileageRateReader;
import gov.nysenate.ess.travel.provider.miles.MileageRate;
import org.apache.shiro.authz.Permission;
import org.apache.shiro.authz.UnauthorizedException;
import org.apache.shiro.subject.SimplePrincipalCollection;
import org.apache.shiro.subject.Subject;
import org.apache.shiro.util.ThreadContext;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.experimental.categories.Category;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.io.IOException;
import java.time.LocalDate;
import java.util.Optional;

import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

@Category(UnitTest.class)
public class MileageRateCtrlTest {

    private static final String ENDPOINT = "/api/v1/admin/travel/miles/";

    private final Subject subject = mock(Subject.class);
    private final IrsMileageRateReader rateReader = mock(IrsMileageRateReader.class);
    private final SlackChatService slack = mock(SlackChatService.class);
    private String irsPage = page(row("2027", "78"), row("2026 (July 1 – Dec. 31)", "76"));
    private IOException fetchError;

    @Before
    public void setUp() {
        when(subject.getPrincipal()).thenReturn("jdoe");
        when(subject.getPrincipals()).thenReturn(new SimplePrincipalCollection("jdoe", "EssLdapDbAuthzRealm"));
        ThreadContext.bind(subject);
    }

    @After
    public void tearDown() {
        ThreadContext.unbindSubject();
    }

    @Test
    public void adminGetsEveryFindingAndSlackGetsTheSameAlert() throws Exception {
        storeNewest("2026-01-01", "0.725");

        Response response = callEndpoint();

        assertEquals(200, response.status());
        assertTrue(response.body().get("success").asBoolean());
        JsonNode result = response.body().get("result");
        assertFalse(result.get("upToDate").asBoolean());
        assertEquals("2026-01-01", result.at("/newestStoredRate/startDate").asText());
        assertEquals("0.725", result.at("/newestStoredRate/rate").asText());
        assertEquals(2, result.get("newRates").size());
        assertEquals("2026-07-01", result.at("/newRates/0/startDate").asText());
        assertEquals("0.76", result.at("/newRates/0/rate").asText());
        assertEquals("2027-01-01", result.at("/newRates/1/startDate").asText());
        assertEquals("0.78", result.at("/newRates/1/rate").asText());
        assertTrue(result.get("noMatch").asBoolean());
        assertTrue(result.get("conflict").isNull());
        assertEquals(IrsMileageRateCheckService.IRS_RATES_URL, result.get("irsPageUrl").asText());
        verify(slack).sendMessage(contains("0.78 from 2027-01-01"));
    }

    @Test
    public void adminSeesAConflict() throws Exception {
        storeNewest("2026-07-01", "0.75");

        Response response = callEndpoint();

        assertEquals(200, response.status());
        JsonNode result = response.body().get("result");
        assertFalse(result.get("upToDate").asBoolean());
        assertEquals("2026-07-01", result.at("/conflict/startDate").asText());
        assertEquals("0.75", result.at("/conflict/storedRate").asText());
        assertEquals("0.76", result.at("/conflict/irsRate").asText());
        assertFalse(result.get("noMatch").asBoolean());
        verify(slack).sendMessage(contains("onflict"));
    }

    @Test
    public void adminSeesUpToDateAndNothingIsSent() throws Exception {
        irsPage = page(row("2026 (July 1 – Dec. 31)", "76"));
        storeNewest("2026-07-01", "0.76");

        Response response = callEndpoint();

        assertEquals(200, response.status());
        JsonNode result = response.body().get("result");
        assertTrue(result.get("upToDate").asBoolean());
        assertEquals(0, result.get("newRates").size());
        assertFalse(result.get("noMatch").asBoolean());
        assertTrue(result.get("conflict").isNull());
        verifyNoInteractions(slack);
    }

    @Test
    public void fetchFailureIsBadGatewayDataProviderError() throws Exception {
        storeNewest("2026-07-01", "0.76");
        fetchError = new IOException("Connection reset");

        Response response = callEndpoint();

        assertEquals(502, response.status());
        assertFalse(response.body().get("success").asBoolean());
        assertEquals("DATA_PROVIDER_ERROR", response.body().get("errorCode").asText());
        verify(slack).sendMessage(contains("Connection reset"));
    }

    @Test
    public void fetchFailureIsStillBadGatewayWhenSlackIsDown() throws Exception {
        storeNewest("2026-07-01", "0.76");
        fetchError = new IOException("Connection reset");
        doThrow(new IllegalStateException("Slack is down")).when(slack).sendMessage(anyString());

        Response response = callEndpoint();

        assertEquals(502, response.status());
        assertEquals("DATA_PROVIDER_ERROR", response.body().get("errorCode").asText());
    }

    @Test
    public void findingsAreStillReturnedWhenSlackIsDown() throws Exception {
        storeNewest("2026-07-01", "0.75");
        doThrow(new IllegalStateException("Slack is down")).when(slack).sendMessage(anyString());

        Response response = callEndpoint();

        assertEquals(200, response.status());
        assertEquals("0.76", response.body().at("/result/conflict/irsRate").asText());
    }

    @Test
    public void parseFailureIsBadGatewayDataProviderError() throws Exception {
        irsPage = "<html><body>Moved</body></html>";
        storeNewest("2026-07-01", "0.76");

        Response response = callEndpoint();

        assertEquals(502, response.status());
        assertEquals("DATA_PROVIDER_ERROR", response.body().get("errorCode").asText());
        verify(slack).sendMessage(anyString());
    }

    @Test
    public void databaseFailureIsApplicationError() throws Exception {
        when(rateReader.getNewestMileageRate()).thenThrow(new DataAccessResourceFailureException("Connection refused"));

        Response response = callEndpoint();

        assertEquals(500, response.status());
        assertEquals("APPLICATION_ERROR", response.body().get("errorCode").asText());
        verify(slack).sendMessage(contains("Connection refused"));
    }

    @Test
    public void emptyRateTableIsApplicationError() throws Exception {
        when(rateReader.getNewestMileageRate()).thenReturn(Optional.empty());

        Response response = callEndpoint();

        assertEquals(500, response.status());
        assertEquals("APPLICATION_ERROR", response.body().get("errorCode").asText());
        verify(slack).sendMessage(contains("irs_mileage_rate"));
    }

    /** The same 401 response the endpoint gave before the IRS check replaced the GSA scraper. */
    @Test
    public void nonAdminGetsTheUnauthorizedResponseAndNothingRuns() throws Exception {
        doThrow(new UnauthorizedException("Subject does not have permission [ess:admin]"))
                .when(subject).checkPermission(any(Permission.class));

        Response response = callEndpoint();

        assertEquals(401, response.status());
        assertEquals(OutputUtils.jsonMapper.readTree("{\"status\":{\"authorized\":false,\"code\":\"UNAUTHORIZED\","
                + "\"message\":\"Unauthorized access. The user does not have the necessary permissions.\"},"
                + "\"user\":\"jdoe\",\"url\":\"http://localhost/api/v1/admin/travel/miles/\"}"), response.body());
        verify(subject).checkPermission(SimpleEssPermission.ADMIN.getPermission());
        verifyNoInteractions(rateReader, slack);
    }

    /* --- helpers --- */

    private record Response(int status, JsonNode body) {}

    private Response callEndpoint() throws Exception {
        IrsMileageRateCheckService service = new IrsMileageRateCheckService(rateReader, slack, url -> {
            if (fetchError != null) {
                throw fetchError;
            }
            return irsPage;
        });
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new MileageRateCtrl(service))
                .setControllerAdvice(new ExceptionApiCtrl())
                .setMessageConverters(new MappingJackson2HttpMessageConverter(OutputUtils.jsonMapper))
                .build();
        MockHttpServletResponse response = mvc.perform(get(ENDPOINT)).andReturn().getResponse();
        return new Response(response.getStatus(), OutputUtils.jsonMapper.readTree(response.getContentAsString()));
    }

    private void storeNewest(String startDate, String rate) {
        when(rateReader.getNewestMileageRate()).thenReturn(Optional.of(
                new MileageRate(LocalDate.parse(startDate), DateUtils.THE_FUTURE, rate)));
    }

    private static String row(String period, String businessCents) {
        return "<tr><td>" + period + "</td><td>" + businessCents + "</td></tr>";
    }

    private static String page(String... rows) {
        return "<table><thead><tr><th>Period</th><th>Business use</th></tr></thead><tbody>"
                + String.join("", rows) + "</tbody></table>";
    }
}
