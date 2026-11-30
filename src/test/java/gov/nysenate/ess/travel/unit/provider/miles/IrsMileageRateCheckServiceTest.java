package gov.nysenate.ess.travel.unit.provider.miles;

import gov.nysenate.ess.core.annotation.UnitTest;
import gov.nysenate.ess.core.model.util.UnsuccessfulHttpReqException;
import gov.nysenate.ess.core.service.notification.slack.service.SlackChatService;
import gov.nysenate.ess.core.util.DateUtils;
import gov.nysenate.ess.travel.provider.ProviderException;
import gov.nysenate.ess.travel.provider.miles.*;
import org.apache.commons.io.IOUtils;
import org.junit.Before;
import org.junit.Test;
import org.junit.experimental.categories.Category;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataAccessResourceFailureException;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

@Category(UnitTest.class)
public class IrsMileageRateCheckServiceTest {

    private static final String IRS_URL = "https://www.irs.gov/tax-professionals/standard-mileage-rates";

    private final IrsMileageRateDao dao = mock(IrsMileageRateDao.class);
    private final SlackChatService slack = mock(SlackChatService.class);
    private String irsPage;
    private final IrsMileageRateCheckService service =
            new IrsMileageRateCheckService(dao, slack, this::fetch);

    private String fetchedUrl;

    private String fetch(String url) throws IOException {
        fetchedUrl = url;
        return irsPage;
    }

    @Before
    public void setUp() throws IOException {
        irsPage = savedIrsPage();
    }

    /* --- Up to date --- */

    @Test
    public void upToDateWhenTheIrsRateForTheStoredStartDateMatchesAndNothingIsNewer() {
        storeNewest("2026-07-01", "0.76");

        MileageRateCheck check = service.checkMileageRates();

        assertTrue(check.upToDate());
        assertEquals(IRS_URL, fetchedUrl);
        verifyNoInteractions(slack);
        assertOnlyReadNewestRate();
    }

    @Test
    public void ratesAreComparedByValueNotScale() {
        irsPage = page(row("2025", "70"), row("2024", "67"));
        storeNewest("2025-01-01", "0.7");

        assertTrue(service.checkMileageRates().upToDate());
        verifyNoInteractions(slack);
    }

    /* --- New rates --- */

    @Test
    public void newIrsRateIsSentToSlack() {
        irsPage = page(row("2027", "78"), row("2026 (July 1 – Dec. 31)", "76"), row("2026 (Jan. 1 – June 30)", "72.5"));
        storeNewest("2026-07-01", "0.76");

        MileageRateCheck check = service.checkMileageRates();

        assertFalse(check.upToDate());
        assertEquals(List.of(published("2027-01-01", "0.78")), check.newRates());
        assertFalse(check.noMatch());
        assertTrue(check.conflict().isEmpty());
        String message = onlySlackMessage();
        assertThat(message, containsString("0.78 from 2027-01-01"));
        assertThat(message, containsString(IRS_URL));
        assertOnlyReadNewestRate();
    }

    @Test
    public void everyNewRateIsListedOldestFirst() {
        storeNewest("2024-01-01", "0.67");

        MileageRateCheck check = service.checkMileageRates();

        assertEquals(List.of(published("2025-01-01", "0.70"), published("2026-01-01", "0.725"),
                published("2026-07-01", "0.76")), check.newRates());
        assertThat(onlySlackMessage(), stringContainsInOrder(List.of(
                "0.70 from 2025-01-01", "0.725 from 2026-01-01", "0.76 from 2026-07-01")));
    }

    /* --- Conflict --- */

    @Test
    public void differentIrsRateForTheStoredStartDateIsAConflict() {
        storeNewest("2026-07-01", "0.75");

        MileageRateCheck check = service.checkMileageRates();

        assertFalse(check.upToDate());
        assertEquals(Optional.of(published("2026-07-01", "0.76")), check.conflict());
        assertTrue(check.newRates().isEmpty());
        assertThat(onlySlackMessage(), allOf(containsString("2026-07-01"), containsString("0.75"),
                containsString("0.76"), containsString("onflict")));
        assertOnlyReadNewestRate();
    }

    /* --- No match --- */

    @Test
    public void storedStartDateMissingFromTheIrsPageIsNoMatch() {
        storeNewest("2026-08-01", "0.76");

        MileageRateCheck check = service.checkMileageRates();

        assertFalse(check.upToDate());
        assertTrue(check.noMatch());
        assertTrue(check.newRates().isEmpty());
        assertTrue(check.conflict().isEmpty());
        assertThat(onlySlackMessage(), allOf(containsString("0.76 from 2026-08-01 to 2999-12-31"),
                containsString("o match")));
        assertOnlyReadNewestRate();
    }

    /* --- Several findings --- */

    @Test
    public void noMatchAndNewRatesGoInOneSlackMessage() {
        storeNewest("2024-06-01", "0.67");

        MileageRateCheck check = service.checkMileageRates();

        assertTrue(check.noMatch());
        assertEquals(List.of(published("2025-01-01", "0.70"), published("2026-01-01", "0.725"),
                published("2026-07-01", "0.76")), check.newRates());
        String message = onlySlackMessage();
        assertThat(message, allOf(containsString("o match"), containsString("0.67 from 2024-06-01"),
                containsString("0.70 from 2025-01-01"), containsString("0.76 from 2026-07-01")));
        assertOnlyReadNewestRate();
    }

    @Test
    public void conflictAndNewRatesGoInOneSlackMessage() {
        storeNewest("2026-01-01", "0.72");

        MileageRateCheck check = service.checkMileageRates();

        assertEquals(Optional.of(published("2026-01-01", "0.725")), check.conflict());
        assertEquals(List.of(published("2026-07-01", "0.76")), check.newRates());
        assertThat(onlySlackMessage(), allOf(containsString("onflict"), containsString("0.72 "),
                containsString("0.725"), containsString("0.76 from 2026-07-01")));
        assertOnlyReadNewestRate();
    }

    @Test
    public void newRatesAreSentAgainOnEveryRun() {
        storeNewest("2024-01-01", "0.67");

        assertSameAlertOnEachRun(service);
    }

    @Test
    public void conflictIsSentAgainOnEveryRun() {
        storeNewest("2026-07-01", "0.75");

        assertSameAlertOnEachRun(service);
    }

    @Test
    public void noMatchIsSentAgainOnEveryRun() {
        storeNewest("2026-08-01", "0.76");

        assertSameAlertOnEachRun(service);
    }

    @Test
    public void failureIsSentAgainOnEveryRun() {
        storeNewest("2026-07-01", "0.76");
        irsPage = "<html><body>Moved</body></html>";

        assertSameAlertOnEachRun(service);
    }

    /* --- Failures --- */

    @Test
    public void fetchErrorIsAProviderExceptionAndSentToSlack() {
        storeNewest("2026-07-01", "0.76");
        IrsMileageRateCheckService failingFetch = new IrsMileageRateCheckService(dao, slack, url -> {
            throw new SocketTimeoutException("Read timed out");
        });

        ProviderException ex = assertThrows(ProviderException.class, failingFetch::checkMileageRates);

        assertThat(ex.getCause(), instanceOf(SocketTimeoutException.class));
        assertThat(onlySlackMessage(), allOf(containsString("failed"), containsString("Read timed out")));
        assertOnlyReadNewestRate();
    }

    @Test
    public void unsuccessfulResponseAlertGivesTheStatusLineNotTheBody() {
        storeNewest("2026-07-01", "0.76");
        IrsMileageRateCheckService notFound = new IrsMileageRateCheckService(dao, slack, url -> {
            throw new UnsuccessfulHttpReqException("A http request to url: " + url + " was unsuccessful. "
                    + "Response had a status code of: 404\nResponse content was: \n<html>Page not found</html>");
        });

        assertThrows(ProviderException.class, notFound::checkMileageRates);

        String message = onlySlackMessage();
        assertThat(message, containsString("status code of: 404"));
        assertThat(message, not(containsString("Page not found")));
        assertOnlyReadNewestRate();
    }

    @Test
    public void parseErrorIsAProviderExceptionAndSentToSlack() {
        irsPage = page(row("2027 (Mid-year)", "78"), row("2026", "76"));
        storeNewest("2026-01-01", "0.725");

        assertThrows(ProviderException.class, service::checkMileageRates);

        assertThat(onlySlackMessage(), allOf(containsString("failed"), containsString("2027 (Mid-year)")));
        assertOnlyReadNewestRate();
    }

    @Test
    public void databaseErrorIsRethrownAsIsAndSentToSlack() {
        when(dao.getNewestMileageRate()).thenThrow(new DataAccessResourceFailureException("Connection refused"));

        assertThrows(DataAccessResourceFailureException.class, service::checkMileageRates);

        assertThat(onlySlackMessage(), allOf(containsString("failed"), containsString("Connection refused")));
        assertOnlyReadNewestRate();
    }

    @Test
    public void emptyRateTableFailsAndIsSentToSlack() {
        when(dao.getNewestMileageRate()).thenReturn(Optional.empty());

        RuntimeException ex = assertThrows(RuntimeException.class, service::checkMileageRates);

        assertThat(ex, not(instanceOf(ProviderException.class)));
        assertThat(onlySlackMessage(), allOf(containsString("failed"), containsString("irs_mileage_rate")));
        assertOnlyReadNewestRate();
    }

    /* --- Slack unavailable --- */

    @Test
    public void slackFailureDoesNotHideTheFindings() {
        storeNewest("2024-01-01", "0.67");
        doThrow(new IllegalStateException("Slack is down")).when(slack).sendMessage(anyString());

        MileageRateCheck check = service.checkMileageRates();

        assertEquals(3, check.newRates().size());
    }

    @Test
    public void slackFailureDoesNotReplaceTheCheckFailure() {
        storeNewest("2026-07-01", "0.76");
        doThrow(new IllegalStateException("Slack is down")).when(slack).sendMessage(anyString());
        IrsMileageRateCheckService failingFetch = new IrsMileageRateCheckService(dao, slack, url -> {
            throw new SocketTimeoutException("Read timed out");
        });

        ProviderException ex = assertThrows(ProviderException.class, failingFetch::checkMileageRates);

        assertThat(ex.getCause(), instanceOf(SocketTimeoutException.class));
    }

    /* --- Nightly job --- */

    @Test
    public void nightlyRunSendsFindingsToSlack() {
        storeNewest("2024-01-01", "0.67");

        service.checkMileageRatesNightly();

        assertThat(onlySlackMessage(), containsString("0.76 from 2026-07-01"));
        assertOnlyReadNewestRate();
    }

    @Test
    public void nightlyRunSendsFailuresToSlack() {
        storeNewest("2026-07-01", "0.76");
        IrsMileageRateCheckService failingFetch = new IrsMileageRateCheckService(dao, slack, url -> {
            throw new SocketTimeoutException("Read timed out");
        });

        failingFetch.checkMileageRatesNightly();

        assertThat(onlySlackMessage(), allOf(containsString("failed"), containsString("Read timed out")));
    }

    @Test
    public void nightlyRunSendsDatabaseFailuresToSlack() {
        when(dao.getNewestMileageRate()).thenThrow(new DataAccessResourceFailureException("Connection refused"));

        service.checkMileageRatesNightly();

        assertThat(onlySlackMessage(), containsString("Connection refused"));
    }

    @Test
    public void nightlyRunSendsNothingWhenUpToDate() {
        storeNewest("2026-07-01", "0.76");

        service.checkMileageRatesNightly();

        verifyNoInteractions(slack);
    }

    /* --- helpers --- */

    private void storeNewest(String startDate, String rate) {
        when(dao.getNewestMileageRate()).thenReturn(Optional.of(
                new MileageRate(LocalDate.parse(startDate), DateUtils.THE_FUTURE, rate)));
    }

    private void assertOnlyReadNewestRate() {
        verify(dao, atLeastOnce()).getNewestMileageRate();
        verifyNoMoreInteractions(dao);
    }

    /** Runs the nightly check twice; each run sends the same single alert. */
    private void assertSameAlertOnEachRun(IrsMileageRateCheckService service) {
        service.checkMileageRatesNightly();
        service.checkMileageRatesNightly();

        ArgumentCaptor<String> messages = ArgumentCaptor.forClass(String.class);
        verify(slack, times(2)).sendMessage(messages.capture());
        assertEquals(messages.getAllValues().get(0), messages.getAllValues().get(1));
        assertOnlyReadNewestRate();
    }

    private String onlySlackMessage() {
        ArgumentCaptor<String> message = ArgumentCaptor.forClass(String.class);
        verify(slack).sendMessage(message.capture());
        verifyNoMoreInteractions(slack);
        return message.getValue();
    }

    private static PublishedMileageRate published(String startDate, String rate) {
        return new PublishedMileageRate(LocalDate.parse(startDate), new BigDecimal(rate));
    }

    private static String row(String period, String businessCents) {
        return "<tr><td>" + period + "</td><td>" + businessCents + "</td><td>14</td></tr>";
    }

    private static String page(String... rows) {
        return "<table><thead><tr><th>Period</th><th>Business use</th><th>Charity use</th></tr></thead><tbody>"
                + String.join("", rows) + "</tbody></table>";
    }

    private static String savedIrsPage() throws IOException {
        try (InputStream in = IrsMileageRateCheckServiceTest.class.getClassLoader()
                .getResourceAsStream("travel/IrsStandardMileageRatesPage.html")) {
            return IOUtils.toString(in, StandardCharsets.UTF_8);
        }
    }
}
