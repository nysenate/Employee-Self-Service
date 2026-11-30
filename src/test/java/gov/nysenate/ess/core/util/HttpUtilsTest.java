package gov.nysenate.ess.core.util;

import com.sun.net.httpserver.HttpServer;
import gov.nysenate.ess.core.annotation.UnitTest;
import gov.nysenate.ess.core.model.util.UnsuccessfulHttpReqException;
import org.junit.After;
import org.junit.Test;
import org.junit.experimental.categories.Category;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.CountDownLatch;

import static org.hamcrest.CoreMatchers.containsString;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.Assert.*;

@Category(UnitTest.class)
public class HttpUtilsTest {

    private static final String PERIOD = "2026 (July 1 – Dec. 31)";
    private static final Duration TIMEOUT = Duration.ofMillis(500);

    private HttpServer server;

    @After
    public void stopServer() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    public void returnsTheBody() throws IOException {
        String url = serve(200, "text/html; charset=UTF-8", PERIOD.getBytes(StandardCharsets.UTF_8));

        assertEquals(PERIOD, HttpUtils.urlToString(url, TIMEOUT));
    }

    @Test
    public void htmlWithNoCharsetIsReadAsUtf8() throws IOException {
        String url = serve(200, "text/html", PERIOD.getBytes(StandardCharsets.UTF_8));

        assertEquals(PERIOD, HttpUtils.urlToString(url, TIMEOUT));
    }

    /** What the GSA API sends. */
    @Test
    public void jsonWithNoCharsetIsReadAsUtf8() throws IOException {
        String json = "{\"city\":\"Montréal\"}";
        String url = serve(200, "application/json", json.getBytes(StandardCharsets.UTF_8));

        assertEquals(json, HttpUtils.urlToString(url, TIMEOUT));
    }

    @Test
    public void aCharsetTheServerGivesIsUsed() throws IOException {
        String url = serve(200, "text/html; charset=ISO-8859-1", "Café".getBytes(StandardCharsets.ISO_8859_1));

        assertEquals("Café", HttpUtils.urlToString(url, TIMEOUT));
    }

    @Test
    public void unsuccessfulStatusFailsWithTheStatusOnTheFirstLine() throws IOException {
        String url = serve(404, "text/html", "<html>Page not found</html>".getBytes(StandardCharsets.UTF_8));

        UnsuccessfulHttpReqException ex =
                assertThrows(UnsuccessfulHttpReqException.class, () -> HttpUtils.urlToString(url, TIMEOUT));

        assertThat(ex.getMessage().lines().findFirst().orElseThrow(), containsString("404"));
        assertThat(ex.getMessage(), containsString("Page not found"));
    }

    /** Without a timeout this waits forever, and the JUnit timeout fails it. */
    @Test(timeout = 10_000)
    public void responseThatStopsPartwayTimesOut() throws Exception {
        CountDownLatch done = new CountDownLatch(1);
        try (ServerSocket socket = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            Thread stalling = new Thread(() -> {
                try (Socket connection = socket.accept()) {
                    OutputStream out = connection.getOutputStream();
                    out.write(("HTTP/1.1 200 OK\r\nContent-Type: text/html\r\nContent-Length: 1000\r\n\r\n<html>")
                            .getBytes(StandardCharsets.US_ASCII));
                    out.flush();
                    done.await();
                } catch (IOException | InterruptedException ignored) {
                    // The test is over.
                }
            });
            stalling.setDaemon(true);
            stalling.start();

            try {
                assertThrows(SocketTimeoutException.class,
                        () -> HttpUtils.urlToString("http://127.0.0.1:" + socket.getLocalPort() + "/", TIMEOUT));
            } finally {
                done.countDown();
            }
        }
    }

    private String serve(int status, String contentType, byte[] body) throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {
            exchange.getResponseHeaders().set("Content-Type", contentType);
            exchange.sendResponseHeaders(status, body.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(body);
            }
        });
        server.start();
        return "http://127.0.0.1:" + server.getAddress().getPort() + "/";
    }
}
