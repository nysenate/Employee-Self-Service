package gov.nysenate.ess.travel.provider.miles;

import com.google.maps.errors.ApiException;
import gov.nysenate.ess.travel.provider.ProviderException;
import gov.nysenate.ess.travel.request.address.TravelAddress;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;

@Service
public class MileageAllowanceService {
    private final GoogleMapsService googleMapsService;
    private final IrsMileageRateDao irsMileageRateDao;

    @Autowired
    public MileageAllowanceService(GoogleMapsService googleMapsService, IrsMileageRateDao irsMileageRateDao) {
        this.googleMapsService = googleMapsService;
        this.irsMileageRateDao = irsMileageRateDao;
    }

    /**
     * Calculates the driving mileage from one address to another
     *
     * @throws ProviderException if an error is encountered while communicating with our 3rd party distance provider.
     */
    public double drivingDistance(TravelAddress from, TravelAddress to) {
        double distance;
        try {
            distance = googleMapsService.drivingDistance(from, to);
        } catch (InterruptedException | ApiException | IOException ex) {
            throw new ProviderException(ex);
        }
        return distance;
    }

    /**
     * Gets the IRS mileage rate for the given date.
     */
    public BigDecimal getIrsRate(LocalDate date) {
        return irsMileageRateDao.getMileageRate(date).rate();
    }
}
