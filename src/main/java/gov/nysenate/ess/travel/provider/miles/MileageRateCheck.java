package gov.nysenate.ess.travel.provider.miles;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * The result of comparing ESS's newest stored mileage rate with the rates on the IRS page.
 *
 * @param newestStored the stored rate with the latest start date (not necessarily the one in effect today).
 * @param published the IRS rates, newest first, from the top of the page down to the first one that
 *                  starts on or before {@code newestStored}'s start date.
 */
public record MileageRateCheck(MileageRate newestStored, List<PublishedMileageRate> published) {

    public MileageRateCheck {
        published = List.copyOf(published);
    }

    /** ESS has every IRS rate, and the IRS rate for the newest stored start date has the same value. */
    public boolean upToDate() {
        return newRates().isEmpty() && publishedForNewestStored().filter(this::matchesNewestStored).isPresent();
    }

    /** IRS rates that start after the newest stored rate, oldest first. ESS doesn't have these yet. */
    public List<PublishedMileageRate> newRates() {
        return published.stream()
                .filter(rate -> rate.startDate().isAfter(newestStored.startDate()))
                .sorted(Comparator.comparing(PublishedMileageRate::startDate))
                .toList();
    }

    /** The IRS rate for the newest stored start date, if its value differs from the stored one. */
    public Optional<PublishedMileageRate> conflict() {
        return publishedForNewestStored().filter(rate -> !matchesNewestStored(rate));
    }

    /** The IRS page has no rate that starts on the newest stored rate's start date. */
    public boolean noMatch() {
        return publishedForNewestStored().isEmpty();
    }

    private Optional<PublishedMileageRate> publishedForNewestStored() {
        return published.stream()
                .filter(rate -> rate.startDate().equals(newestStored.startDate()))
                .findFirst();
    }

    private boolean matchesNewestStored(PublishedMileageRate rate) {
        return rate.rate().compareTo(newestStored.rate()) == 0;
    }
}
