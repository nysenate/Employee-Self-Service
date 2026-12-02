package gov.nysenate.ess.travel.provider.miles;

import gov.nysenate.ess.core.annotation.UnitTest;
import gov.nysenate.ess.travel.provider.ProviderException;
import org.apache.commons.io.IOUtils;
import org.junit.Test;
import org.junit.experimental.categories.Category;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

import static org.junit.Assert.*;

@Category(UnitTest.class)
public class IrsMileageRateParserTest {

    private static final LocalDate LONG_AGO = LocalDate.of(1900, 1, 1);

    @Test
    public void readsEveryRowOfTheSavedIrsPage() throws IOException {
        List<PublishedMileageRate> rates = IrsMileageRateParser.parseRatesBackTo(savedIrsPage(), LONG_AGO);

        assertEquals(List.of(
                rate("2026-07-01", "0.76"),
                rate("2026-01-01", "0.725"),
                rate("2025-01-01", "0.70"),
                rate("2024-01-01", "0.67"),
                rate("2023-01-01", "0.655"),
                rate("2022-07-01", "0.625"),
                rate("2022-01-01", "0.585"),
                rate("2021-01-01", "0.56"),
                rate("2020-01-01", "0.575"),
                rate("2019-01-01", "0.58"),
                rate("2018-01-01", "0.545"),
                rate("2017-01-01", "0.535"),
                rate("2016-01-01", "0.54"),
                rate("2015-01-01", "0.575"),
                rate("2014-01-01", "0.56"),
                rate("2013-01-01", "0.565"),
                rate("2012-01-01", "0.555"),
                rate("2011-07-01", "0.555"),
                rate("2011-01-01", "0.51")
        ), rates);
    }

    @Test
    public void stopsAtTheFirstRowOnOrBeforeTheGivenDate() throws IOException {
        List<PublishedMileageRate> rates =
                IrsMileageRateParser.parseRatesBackTo(savedIrsPage(), LocalDate.of(2026, 1, 1));

        assertEquals(List.of(rate("2026-07-01", "0.76"), rate("2026-01-01", "0.725")), rates);
    }

    @Test
    public void includesTheFirstRowBeforeTheGivenDateWhenNoRowStartsOnIt() throws IOException {
        List<PublishedMileageRate> rates =
                IrsMileageRateParser.parseRatesBackTo(savedIrsPage(), LocalDate.of(2024, 6, 1));

        assertEquals(List.of(
                rate("2026-07-01", "0.76"),
                rate("2026-01-01", "0.725"),
                rate("2025-01-01", "0.70"),
                rate("2024-01-01", "0.67")
        ), rates);
    }

    @Test
    public void plainYearStartsOnJanuaryFirst() {
        assertEquals(LocalDate.of(2027, 1, 1), startDateOf("2027"));
    }

    @Test
    public void yearWithFootnoteTextStartsOnJanuaryFirst() {
        assertEquals(LocalDate.of(2018, 1, 1), startDateOf("2018TCJA"));
        assertEquals(LocalDate.of(2018, 1, 1), startDateOf("<p>2018</p><ul><li>TCJA</li></ul>"));
    }

    @Test
    public void yearWithMonthRangeStartsOnTheFirstDayOfTheRange() {
        assertEquals(LocalDate.of(2026, 7, 1), startDateOf("2026 (July&nbsp;1 – Dec.&nbsp;31)"));
        assertEquals(LocalDate.of(2026, 1, 1), startDateOf("2026 (Jan.&nbsp;1 – June&nbsp;30)"));
        assertEquals(LocalDate.of(2027, 9, 15), startDateOf("2027 (Sept. 15 - Dec. 31)"));
    }

    @Test
    public void slashDateRangeStartsOnItsFirstDate() {
        assertEquals(LocalDate.of(2022, 7, 1), startDateOf("7/1/2022-12/31/2022"));
        assertEquals(LocalDate.of(2011, 1, 1), startDateOf("1/1/2011-6/30/2011"));
    }

    @Test
    public void businessUseCentsBecomeDollars() {
        assertEquals(new BigDecimal("0.76"), rateOf("76"));
        assertEquals(new BigDecimal("0.725"), rateOf("72.5"));
        assertEquals(new BigDecimal("0.70"), rateOf("70"));
    }

    @Test
    public void findsColumnsByHeaderTextNotPosition() {
        String html = page("<th>Charity use</th><th>Business use</th><th>Period</th>",
                "<td>14</td><td>78</td><td>2027</td>");

        assertEquals(List.of(rate("2027-01-01", "0.78")), IrsMileageRateParser.parseRatesBackTo(html, LONG_AGO));
    }

    @Test
    public void findsTheRateTableAmongOtherTables() {
        String html = page(HEADERS, row("2027", "78"))
                .replace("<body>", "<body><table><tr><th>Topic</th><th>Link</th></tr></table>");

        assertEquals(List.of(rate("2027-01-01", "0.78")), IrsMileageRateParser.parseRatesBackTo(html, LONG_AGO));
    }

    @Test
    public void missingTableFails() {
        assertParseFails("<html><body><p>Moved</p></body></html>", "no table");
    }

    @Test
    public void missingBusinessUseHeaderFails() {
        assertParseFails(page("<th>Period</th><th>Charity use</th>", "<td>2027</td><td>14</td>"), "Business use");
    }

    @Test
    public void missingPeriodHeaderFails() {
        assertParseFails(page("<th>Year</th><th>Business use</th>", "<td>2027</td><td>78</td>"), "Period");
    }

    @Test
    public void tableWithNoDataRowsFails() {
        assertParseFails(page(HEADERS), "no data rows");
    }

    @Test
    public void emptyPageFails() {
        assertParseFails("", "no table");
    }

    @Test
    public void unreadablePeriodAboveTheCutoffFailsWithTheCellText() {
        String html = page(HEADERS, row("2027 (Mid-year)", "78"), row("2026", "76"));

        assertParseFails(html, "2027 (Mid-year)");
    }

    @Test
    public void yearFollowedByAnythingButAKnownFootnoteFailsWithTheCellText() {
        // Read as January 1, these would hide a mid-year rate.
        for (String period : List.of("2027 July 1 – Dec. 31", "2027 Jan. 1 – June 30", "2027 Mid-year", "2027 H2")) {
            assertParseFails(page(HEADERS, row(period, "78"), row("2026", "76")), period);
        }
    }

    @Test
    public void unreadableBusinessUseAboveTheCutoffFailsWithTheCellText() {
        String html = page(HEADERS, row("2027", "78¢"), row("2026", "76"));

        assertParseFails(html, "78¢");
    }

    @Test
    public void unreadableCutoffRowFails() {
        String html = page(HEADERS, row("2027", "78"), row("2026", "n/a"));

        assertParseFails(html, LocalDate.of(2026, 1, 1), "n/a");
    }

    @Test
    public void rowMissingTheBusinessUseCellFails() {
        String html = page(HEADERS, "<td>2027</td>");

        assertParseFails(html, "2027");
    }

    @Test
    public void rowsBelowTheCutoffAreNotRead() {
        String html = page(HEADERS, row("2027", "78"), row("2026", "76"), row("sometime", "?"), "<td>footnote</td>");

        assertEquals(List.of(rate("2027-01-01", "0.78"), rate("2026-01-01", "0.76")),
                IrsMileageRateParser.parseRatesBackTo(html, LocalDate.of(2026, 1, 1)));
    }

    /* --- helpers --- */

    private static final String HEADERS = "<th>Period</th><th>Business use</th><th>Charity use</th>";

    private static String savedIrsPage() throws IOException {
        try (InputStream in = IrsMileageRateParserTest.class.getClassLoader()
                .getResourceAsStream("travel/IrsStandardMileageRatesPage.html")) {
            return IOUtils.toString(in, StandardCharsets.UTF_8);
        }
    }

    private static String row(String period, String businessCents) {
        return "<td>" + period + "</td><td>" + businessCents + "</td><td>14</td>";
    }

    private static String page(String headerCells, String... rowCells) {
        StringBuilder html = new StringBuilder("<html><body><table><thead><tr>")
                .append(headerCells).append("</tr></thead><tbody>");
        for (String cells : rowCells) {
            html.append("<tr>").append(cells).append("</tr>");
        }
        return html.append("</tbody></table></body></html>").toString();
    }

    private static LocalDate startDateOf(String periodCell) {
        return onlyRate(page(HEADERS, row(periodCell, "70"))).startDate();
    }

    private static BigDecimal rateOf(String businessCell) {
        return onlyRate(page(HEADERS, row("2027", businessCell))).rate();
    }

    private static PublishedMileageRate onlyRate(String html) {
        List<PublishedMileageRate> rates = IrsMileageRateParser.parseRatesBackTo(html, LONG_AGO);
        assertEquals(1, rates.size());
        return rates.get(0);
    }

    private static PublishedMileageRate rate(String startDate, String rate) {
        return new PublishedMileageRate(LocalDate.parse(startDate), new BigDecimal(rate));
    }

    private static void assertParseFails(String html, String expectedInMessage) {
        assertParseFails(html, LONG_AGO, expectedInMessage);
    }

    private static void assertParseFails(String html, LocalDate until, String expectedInMessage) {
        ProviderException ex = assertThrows(ProviderException.class,
                () -> IrsMileageRateParser.parseRatesBackTo(html, until));
        assertTrue("Expected \"" + expectedInMessage + "\" in: " + ex.getMessage(),
                ex.getMessage().contains(expectedInMessage));
    }
}
