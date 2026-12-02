package gov.nysenate.ess.travel.provider.miles;

import java.util.ArrayList;
import java.util.List;

import static gov.nysenate.ess.travel.provider.miles.IrsMileageRateParser.IRS_RATES_URL;

/**
 * The text {@link IrsMileageRateCheckService} logs and sends to Slack: a check's findings, or why
 * the check failed. Each ends with a link to the IRS page.
 */
final class MileageRateCheckAlert {

    private MileageRateCheckAlert() {}

    /**
     * Every finding of a check that isn't {@link MileageRateCheck#upToDate() up to date}, in one message:
     * new rates oldest first, then a conflict or no match.
     */
    static String findings(MileageRateCheck check) {
        MileageRate stored = check.newestStored();
        List<String> lines = new ArrayList<>();
        lines.add("IRS mileage rate check: travel.irs_mileage_rate needs a person to look at it. "
                + "Its newest rate is " + describe(stored) + ".");
        if (!check.newRates().isEmpty()) {
            lines.add("New IRS rates that ESS doesn't have yet. Add them with a migration:");
            check.newRates().forEach(rate ->
                    lines.add("• " + rate.rate().toPlainString() + " from " + rate.startDate()));
        }
        check.conflict().ifPresent(irsRate ->
                lines.add("Conflict: for " + stored.startDate() + " ESS has " + stored.rate().toPlainString()
                        + " but the IRS page has " + irsRate.rate().toPlainString() + "."));
        if (check.noMatch()) {
            lines.add("No match: the IRS page has no rate starting " + stored.startDate()
                    + ", the start date of the newest stored rate (" + describe(stored) + ").");
        }
        lines.add(IRS_RATES_URL);
        return String.join("\n", lines);
    }

    /** Why the check failed, from the exception it threw. */
    static String failure(Exception ex) {
        return "IRS mileage rate check failed: " + summary(ex) + "\n" + IRS_RATES_URL;
    }

    /**
     * The exception's type and the first line of its message. The message of an
     * {@code UnsuccessfulHttpReqException} goes on to include the whole response body.
     */
    static String summary(Exception ex) {
        String message = ex.getMessage() == null ? "" : ex.getMessage().lines().findFirst().orElse("");
        return ex.getClass().getSimpleName() + ": " + message;
    }

    private static String describe(MileageRate rate) {
        return rate.rate().toPlainString() + " from " + rate.startDate() + " to " + rate.endDate();
    }
}
