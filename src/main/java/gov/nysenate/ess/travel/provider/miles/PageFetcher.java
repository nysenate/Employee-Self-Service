package gov.nysenate.ess.travel.provider.miles;

import java.io.IOException;

/** Fetches a page's HTML. */
@FunctionalInterface
public interface PageFetcher {
    String fetch(String url) throws IOException;
}
