package gov.nysenate.ess.core.util;

import gov.nysenate.ess.core.model.util.UnsuccessfulHttpReqException;
import org.apache.http.client.config.RequestConfig;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.apache.http.util.EntityUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

public final class HttpUtils {
    private static final Logger logger = LoggerFactory.getLogger(HttpUtils.class);

    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    private HttpUtils() {}

    /**
     * Makes a GET request to the given URL and returns the response content as a String.
     * A response that names no charset is read as UTF-8.
     *
     * @throws UnsuccessfulHttpReqException if status code is unsuccessful (not 2xx).
     * @throws IOException if the request fails, including when it times out.
     */
    public static String urlToString(String url) throws IOException {
        return urlToString(url, TIMEOUT);
    }

    /** {@link #urlToString(String)} with another timeout, so tests needn't wait 30 seconds. */
    static String urlToString(String url, Duration timeout) throws IOException {
        int millis = Math.toIntExact(timeout.toMillis());
        RequestConfig requestConfig = RequestConfig.custom()
                .setConnectTimeout(millis)
                .setConnectionRequestTimeout(millis)
                .setSocketTimeout(millis)
                .build();
        HttpGet httpget = new HttpGet(url);
        try (CloseableHttpClient httpClient = HttpClients.custom().setDefaultRequestConfig(requestConfig).build();
             CloseableHttpResponse response = httpClient.execute(httpget)) {
            int statusCode = response.getStatusLine().getStatusCode();
            String content = EntityUtils.toString(response.getEntity(), StandardCharsets.UTF_8);
            if (statusCode < 200 || statusCode >= 300) {
                String msg = "A http request to url: " + url + " was unsuccessful. " +
                        "Response had a status code of: " + statusCode + "\n" +
                        "Response content was: \n" +
                        content;
                logger.error(msg);
                throw new UnsuccessfulHttpReqException(msg);
            }
            return content;
        }
    }
}
