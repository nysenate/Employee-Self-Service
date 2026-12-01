package gov.nysenate.ess.travel.provider.miles;

import gov.nysenate.ess.core.util.HttpUtils;
import org.springframework.stereotype.Component;

import java.io.IOException;

/** Fetches a page over HTTP with {@link HttpUtils#urlToString(String)}. */
@Component
public class HttpPageFetcher implements PageFetcher {

    @Override
    public String fetch(String url) throws IOException {
        return HttpUtils.urlToString(url);
    }
}
