package gov.nysenate.ess.travel.provider.miles;

import gov.nysenate.ess.core.annotation.UnitTest;
import gov.nysenate.ess.core.util.DateUtils;
import org.junit.Test;
import org.junit.experimental.categories.Category;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.Assert.*;

@Category(UnitTest.class)
public class MileageRateCheckTest {

    /* --- Up to date --- */

    @Test
    public void upToDateWhenTheIrsRateForTheStoredStartDateMatchesAndNothingIsNewer() {
        MileageRateCheck check = check(stored("2026-07-01", "0.76"),
                published("2026-07-01", "0.76"), published("2026-01-01", "0.725"));

        assertTrue(check.upToDate());
    }

    @Test
    public void ratesAreComparedByValueNotScale() {
        MileageRateCheck check = check(stored("2025-01-01", "0.7"), published("2025-01-01", "0.70"));

        assertTrue(check.upToDate());
        assertTrue(check.conflict().isEmpty());
    }

    @Test
    public void notUpToDateWhenTheIrsHasANewerRate() {
        MileageRateCheck check = check(stored("2026-01-01", "0.725"),
                published("2026-07-01", "0.76"), published("2026-01-01", "0.725"));

        assertFalse(check.upToDate());
    }

    @Test
    public void notUpToDateWhenTheIrsRateForTheStoredStartDateDiffers() {
        MileageRateCheck check = check(stored("2026-07-01", "0.75"), published("2026-07-01", "0.76"));

        assertFalse(check.upToDate());
    }

    @Test
    public void notUpToDateWhenTheIrsHasNoRateForTheStoredStartDate() {
        MileageRateCheck check = check(stored("2026-08-01", "0.76"), published("2026-07-01", "0.76"));

        assertFalse(check.upToDate());
    }

    /* --- New rates --- */

    @Test
    public void newRatesAreTheIrsRatesThatStartAfterTheStoredRateOldestFirst() {
        MileageRateCheck check = check(stored("2024-01-01", "0.67"),
                published("2026-07-01", "0.76"), published("2026-01-01", "0.725"),
                published("2025-01-01", "0.70"), published("2024-01-01", "0.67"));

        assertEquals(List.of(published("2025-01-01", "0.70"), published("2026-01-01", "0.725"),
                published("2026-07-01", "0.76")), check.newRates());
    }

    @Test
    public void noNewRatesWhenNoIrsRateStartsAfterTheStoredRate() {
        MileageRateCheck check = check(stored("2026-07-01", "0.76"),
                published("2026-07-01", "0.76"), published("2026-01-01", "0.725"));

        assertTrue(check.newRates().isEmpty());
    }

    /* --- Conflict --- */

    @Test
    public void differentIrsRateForTheStoredStartDateIsAConflict() {
        MileageRateCheck check = check(stored("2026-07-01", "0.75"),
                published("2026-07-01", "0.76"), published("2026-01-01", "0.725"));

        assertEquals(Optional.of(published("2026-07-01", "0.76")), check.conflict());
    }

    @Test
    public void sameIrsRateForTheStoredStartDateIsNoConflict() {
        MileageRateCheck check = check(stored("2026-07-01", "0.76"),
                published("2026-07-01", "0.76"), published("2026-01-01", "0.725"));

        assertTrue(check.conflict().isEmpty());
    }

    @Test
    public void newerIrsRateIsANewRateNotAConflict() {
        MileageRateCheck check = check(stored("2026-07-01", "0.76"),
                published("2027-01-01", "0.78"), published("2026-07-01", "0.76"));

        assertTrue(check.conflict().isEmpty());
        assertEquals(List.of(published("2027-01-01", "0.78")), check.newRates());
    }

    @Test
    public void olderIrsRateIsNotAConflict() {
        MileageRateCheck check = check(stored("2026-08-01", "0.77"), published("2026-07-01", "0.76"));

        assertTrue(check.conflict().isEmpty());
    }

    /* --- No match --- */

    @Test
    public void storedStartDateMissingFromTheIrsRatesIsNoMatch() {
        MileageRateCheck check = check(stored("2026-08-01", "0.77"), published("2026-07-01", "0.76"));

        assertTrue(check.noMatch());
    }

    @Test
    public void irsRateForTheStoredStartDateIsAMatchEvenWhenItsValueDiffers() {
        MileageRateCheck check = check(stored("2026-07-01", "0.75"), published("2026-07-01", "0.76"));

        assertFalse(check.noMatch());
    }

    /* --- helpers --- */

    private static MileageRateCheck check(MileageRate newestStored, PublishedMileageRate... newestFirst) {
        return new MileageRateCheck(newestStored, List.of(newestFirst));
    }

    private static MileageRate stored(String startDate, String rate) {
        return new MileageRate(LocalDate.parse(startDate), DateUtils.THE_FUTURE, rate);
    }

    private static PublishedMileageRate published(String startDate, String rate) {
        return new PublishedMileageRate(LocalDate.parse(startDate), new BigDecimal(rate));
    }
}
