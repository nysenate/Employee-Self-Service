package gov.nysenate.ess.travel.provider.miles;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * A business mileage rate as the IRS publishes it: the date it takes effect,
 * and its rate in dollars per mile, as ESS stores it (72.5 cents is {@code 0.725}).
 */
public record PublishedMileageRate(LocalDate startDate, BigDecimal rate) {
}
