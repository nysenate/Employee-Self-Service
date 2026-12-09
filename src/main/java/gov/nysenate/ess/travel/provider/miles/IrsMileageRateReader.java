package gov.nysenate.ess.travel.provider.miles;

import java.util.Optional;

/**
 * Reads the IRS business mileage rates stored in {@code travel.irs_mileage_rate}.
 */
@FunctionalInterface
public interface IrsMileageRateReader {

    /**
     * @return the stored rate with the latest start date, or empty if no rates are stored.
     */
    Optional<MileageRate> getNewestMileageRate();
}
