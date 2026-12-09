package gov.nysenate.ess.travel.provider.miles;

import gov.nysenate.ess.core.annotation.UnitTest;
import gov.nysenate.ess.core.model.util.UnsuccessfulHttpReqException;
import gov.nysenate.ess.core.util.DateUtils;
import org.junit.Test;
import org.junit.experimental.categories.Category;

import java.math.BigDecimal;
import java.net.SocketTimeoutException;
import java.time.LocalDate;
import java.util.List;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;

@Category(UnitTest.class)
public class MileageRateCheckAlertTest {

    private static final String IRS_URL = "https://www.irs.gov/tax-professionals/standard-mileage-rates";

    /** The newest business rates on the IRS page, newest first. */
    private static final List<PublishedMileageRate> IRS_PAGE = List.of(
            published("2026-07-01", "0.76"), published("2026-01-01", "0.725"),
            published("2025-01-01", "0.70"), published("2024-01-01", "0.67"));

    /* --- Findings --- */

    @Test
    public void newIrsRateIsListedWithALinkToTheIrsPage() {
        String alert = findingsFor(stored("2026-07-01", "0.76"),
                published("2027-01-01", "0.78"), published("2026-07-01", "0.76"));

        assertThat(alert, containsString("0.78 from 2027-01-01"));
        assertThat(alert, containsString(IRS_URL));
    }

    @Test
    public void everyNewRateIsListedOldestFirst() {
        String alert = findingsFor(stored("2024-01-01", "0.67"));

        assertThat(alert, stringContainsInOrder(List.of(
                "0.70 from 2025-01-01", "0.725 from 2026-01-01", "0.76 from 2026-07-01")));
    }

    @Test
    public void conflictGivesTheStoredAndIrsRates() {
        String alert = findingsFor(stored("2026-07-01", "0.75"));

        assertThat(alert, stringContainsInOrder(List.of("Conflict", "2026-07-01", "0.75", "0.76")));
    }

    @Test
    public void noMatchGivesTheStoredRate() {
        String alert = findingsFor(stored("2026-08-01", "0.76"));

        assertThat(alert, stringContainsInOrder(List.of(
                "No match", "2026-08-01", "0.76 from 2026-08-01 to 2999-12-31")));
    }

    @Test
    public void noMatchAndNewRatesGoInOneAlert() {
        String alert = findingsFor(stored("2024-06-01", "0.67"));

        assertThat(alert, allOf(containsString("No match"), containsString("0.67 from 2024-06-01"),
                containsString("0.70 from 2025-01-01"), containsString("0.76 from 2026-07-01")));
    }

    @Test
    public void conflictAndNewRatesGoInOneAlert() {
        String alert = findingsFor(stored("2026-01-01", "0.72"));

        assertThat(alert, allOf(containsString("Conflict"), containsString("0.72 "),
                containsString("0.725"), containsString("0.76 from 2026-07-01")));
    }

    /* --- Failures --- */

    @Test
    public void failureGivesTheExceptionWithALinkToTheIrsPage() {
        String alert = MileageRateCheckAlert.failure(new SocketTimeoutException("Read timed out"));

        assertThat(alert, allOf(containsString("failed"), containsString("SocketTimeoutException"),
                containsString("Read timed out"), containsString(IRS_URL)));
    }

    @Test
    public void failureWithoutAMessageGivesTheExceptionType() {
        String alert = MileageRateCheckAlert.failure(new IllegalStateException());

        assertThat(alert, allOf(containsString("failed"), containsString("IllegalStateException"),
                not(containsString("null")), containsString(IRS_URL)));
    }

    @Test
    public void unsuccessfulResponseFailureGivesTheStatusLineNotTheBody() {
        String alert = MileageRateCheckAlert.failure(new UnsuccessfulHttpReqException(
                "A http request to url: " + IRS_URL + " was unsuccessful. "
                        + "Response had a status code of: 404\nResponse content was: \n<html>Page not found</html>"));

        assertThat(alert, containsString("status code of: 404"));
        assertThat(alert, not(containsString("Page not found")));
    }

    /* --- helpers --- */

    /** The findings alert for {@code newestStored} against the saved IRS page. */
    private static String findingsFor(MileageRate newestStored) {
        return MileageRateCheckAlert.findings(new MileageRateCheck(newestStored, IRS_PAGE));
    }

    private static String findingsFor(MileageRate newestStored, PublishedMileageRate... newestFirst) {
        return MileageRateCheckAlert.findings(new MileageRateCheck(newestStored, List.of(newestFirst)));
    }

    private static MileageRate stored(String startDate, String rate) {
        return new MileageRate(LocalDate.parse(startDate), DateUtils.THE_FUTURE, rate);
    }

    private static PublishedMileageRate published(String startDate, String rate) {
        return new PublishedMileageRate(LocalDate.parse(startDate), new BigDecimal(rate));
    }
}
