package gov.nysenate.ess.travel.provider.miles;

import gov.nysenate.ess.core.client.view.base.ViewObject;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * The findings of an IRS mileage rate check. {@code conflict} is null when there is none.
 */
public class MileageRateCheckView implements ViewObject {

    private final boolean upToDate;
    private final MileageRateView newestStoredRate;
    private final List<PublishedRateView> newRates;
    private final ConflictView conflict;
    private final boolean noMatch;

    public MileageRateCheckView(MileageRateCheck check) {
        this.upToDate = check.upToDate();
        this.newestStoredRate = new MileageRateView(check.newestStored());
        this.newRates = check.newRates().stream().map(PublishedRateView::new).toList();
        this.conflict = check.conflict()
                .map(irsRate -> new ConflictView(irsRate.startDate(), check.newestStored().rate(), irsRate.rate()))
                .orElse(null);
        this.noMatch = check.noMatch();
    }

    public boolean isUpToDate() {
        return upToDate;
    }

    public MileageRateView getNewestStoredRate() {
        return newestStoredRate;
    }

    /** IRS rates that start after the newest stored rate, oldest first. */
    public List<PublishedRateView> getNewRates() {
        return newRates;
    }

    /** The IRS rate for the newest stored start date differs from the stored rate. */
    public ConflictView getConflict() {
        return conflict;
    }

    /** The IRS page has no rate starting on the newest stored rate's start date. */
    public boolean isNoMatch() {
        return noMatch;
    }

    public String getIrsPageUrl() {
        return IrsMileageRateCheckService.IRS_RATES_URL;
    }

    @Override
    public String getViewType() {
        return "Mileage-Rate-Check-View";
    }

    public record PublishedRateView(LocalDate startDate, BigDecimal rate) {
        PublishedRateView(PublishedMileageRate rate) {
            this(rate.startDate(), rate.rate());
        }
    }

    public record ConflictView(LocalDate startDate, BigDecimal storedRate, BigDecimal irsRate) {
    }
}
