package gov.nysenate.ess.travel.admin;

import gov.nysenate.ess.core.client.response.base.ViewObjectResponse;
import gov.nysenate.ess.core.client.response.error.ErrorCode;
import gov.nysenate.ess.core.client.response.error.ErrorResponse;
import gov.nysenate.ess.core.controller.api.BaseRestApiCtrl;
import gov.nysenate.ess.core.model.auth.SimpleEssPermission;
import gov.nysenate.ess.travel.provider.ProviderException;
import gov.nysenate.ess.travel.provider.miles.IrsMileageRateCheckService;
import gov.nysenate.ess.travel.provider.miles.MileageRateCheckView;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(BaseRestApiCtrl.ADMIN_REST_PATH + "/travel/miles/")
public class MileageRateCtrl extends BaseRestApiCtrl {

    private final IrsMileageRateCheckService checkService;

    @Autowired
    public MileageRateCtrl(IrsMileageRateCheckService checkService) {
        this.checkService = checkService;
    }

    /**
     * Runs the nightly IRS mileage rate check now, sending the same Slack messages. Writes nothing.
     */
    @RequestMapping(value = "")
    public ViewObjectResponse<MileageRateCheckView> checkMileageRates() {
        checkPermission(SimpleEssPermission.ADMIN.getPermission());
        return new ViewObjectResponse<>(new MileageRateCheckView(checkService.checkMileageRates()));
    }

    /** The IRS page couldn't be fetched or read. */
    @ExceptionHandler(ProviderException.class)
    @ResponseStatus(HttpStatus.BAD_GATEWAY)
    @ResponseBody
    public ErrorResponse providerException(ProviderException ex) {
        return new ErrorResponse(ErrorCode.DATA_PROVIDER_ERROR);
    }
}
