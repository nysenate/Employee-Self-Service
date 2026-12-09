package gov.nysenate.ess.travel.provider.miles;

import gov.nysenate.ess.core.service.notification.slack.service.SlackChatService;
import gov.nysenate.ess.travel.provider.ProviderException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.io.IOException;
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

    private final IrsMileageRateReader irsMileageRateReader;
    private final SlackChatService slackChatService;
    private final PageFetcher pageFetcher;

    @Autowired
    public IrsMileageRateCheckService(IrsMileageRateReader irsMileageRateReader, SlackChatService slackChatService,
                                      PageFetcher pageFetcher) {
        this.irsMileageRateReader = irsMileageRateReader;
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
            String alert = MileageRateCheckAlert.failure(ex);
            logger.error(alert, ex);
            sendToSlack(alert);
            throw ex;
        }
        if (check.upToDate()) {
            logger.info("travel.irs_mileage_rate has the current IRS mileage rates.");
        } else {
            String alert = MileageRateCheckAlert.findings(check);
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
        MileageRate newestStored = irsMileageRateReader.getNewestMileageRate()
                .orElseThrow(() -> new IllegalStateException("travel.irs_mileage_rate has no rates."));
        List<PublishedMileageRate> published =
                IrsMileageRateParser.parseRatesBackTo(fetchIrsPage(), newestStored.startDate());
        return new MileageRateCheck(newestStored, published);
    }

    private String fetchIrsPage() {
        try {
            return pageFetcher.fetch(IrsMileageRateParser.IRS_RATES_URL);
        } catch (IOException | RuntimeException ex) {
            throw new ProviderException("Couldn't fetch the IRS mileage rate page: "
                    + MileageRateCheckAlert.summary(ex), ex);
        }
    }
}
