package gov.nysenate.ess.travel.provider.miles;

import gov.nysenate.ess.core.service.notification.slack.service.SlackChatService;
import gov.nysenate.ess.core.util.HttpUtils;
import gov.nysenate.ess.travel.provider.ProviderException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Checks that {@code travel.irs_mileage_rate} has the business mileage rates the IRS publishes.
 * <p>
 * The check only reads. When ESS is up to date it sends nothing. Otherwise it sends one Slack
 * message with every finding, so a person can add new rates with a migration or fix the stored
 * data. Nothing records what was sent, so a finding is sent again on every run until the data changes.
 */
@Service
public class IrsMileageRateCheckService {
    private static final Logger logger = LoggerFactory.getLogger(IrsMileageRateCheckService.class);

    public static final String IRS_RATES_URL = "https://www.irs.gov/tax-professionals/standard-mileage-rates";

    /** Fetches a page's HTML. */
    @FunctionalInterface
    public interface PageFetcher {
        String fetch(String url) throws IOException;
    }

    private final IrsMileageRateDao irsMileageRateDao;
    private final SlackChatService slackChatService;
    private final PageFetcher pageFetcher;

    @Autowired
    public IrsMileageRateCheckService(IrsMileageRateDao irsMileageRateDao, SlackChatService slackChatService) {
        this(irsMileageRateDao, slackChatService, HttpUtils::urlToString);
    }

    public IrsMileageRateCheckService(IrsMileageRateDao irsMileageRateDao, SlackChatService slackChatService,
                                      PageFetcher pageFetcher) {
        this.irsMileageRateDao = irsMileageRateDao;
        this.slackChatService = slackChatService;
        this.pageFetcher = pageFetcher;
    }

    /**
     * Compares the newest stored rate with the IRS page, and sends any findings to Slack.
     * A failure is sent to Slack too, then rethrown.
     *
     * @throws ProviderException if the IRS page can't be fetched or read.
     * @throws RuntimeException if the stored rates can't be read, or none are stored.
     */
    public MileageRateCheck checkMileageRates() {
        MileageRateCheck check;
        try {
            check = compareWithIrsPage();
        } catch (RuntimeException ex) {
            String alert = "IRS mileage rate check failed: " + summary(ex) + "\n" + IRS_RATES_URL;
            logger.error(alert, ex);
            sendToSlack(alert);
            throw ex;
        }
        if (check.upToDate()) {
            logger.info("travel.irs_mileage_rate has the current IRS mileage rates.");
        } else {
            String alert = findingsMessage(check);
            logger.warn(alert);
            sendToSlack(alert);
        }
        return check;
    }

    @Scheduled(cron = "${refresh.mileage.rate.cron:0 0 0 * * *}")
    public void checkMileageRatesNightly() {
        try {
            checkMileageRates();
        } catch (RuntimeException ex) {
            // checkMileageRates has already logged the failure and sent it to Slack.
        }
    }

    /**
     * The message is already in the log. A Slack failure is logged as well, but doesn't replace
     * the check's result or failure.
     */
    private void sendToSlack(String message) {
        try {
            slackChatService.sendMessage(message);
        } catch (RuntimeException ex) {
            logger.error("Couldn't send the IRS mileage rate check's message to Slack.", ex);
        }
    }

    private MileageRateCheck compareWithIrsPage() {
        MileageRate newestStored = irsMileageRateDao.getNewestMileageRate()
                .orElseThrow(() -> new IllegalStateException("travel.irs_mileage_rate has no rates."));
        List<PublishedMileageRate> published =
                IrsMileageRateParser.parseRatesBackTo(fetchIrsPage(), newestStored.startDate());
        return new MileageRateCheck(newestStored, published);
    }

    private String fetchIrsPage() {
        try {
            return pageFetcher.fetch(IRS_RATES_URL);
        } catch (IOException | RuntimeException ex) {
            throw new ProviderException("Couldn't fetch the IRS mileage rate page: " + summary(ex), ex);
        }
    }

    private static String findingsMessage(MileageRateCheck check) {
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

    private static String describe(MileageRate rate) {
        return rate.rate().toPlainString() + " from " + rate.startDate() + " to " + rate.endDate();
    }

    /**
     * The exception's type and the first line of its message. The message of an
     * {@code UnsuccessfulHttpReqException} goes on to include the whole response body.
     */
    private static String summary(Exception ex) {
        String message = ex.getMessage() == null ? "" : ex.getMessage().lines().findFirst().orElse("");
        return ex.getClass().getSimpleName() + ": " + message;
    }
}
