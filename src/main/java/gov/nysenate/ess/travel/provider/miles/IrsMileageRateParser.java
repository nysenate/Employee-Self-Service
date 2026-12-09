package gov.nysenate.ess.travel.provider.miles;

import gov.nysenate.ess.travel.provider.ProviderException;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;

import java.math.BigDecimal;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.Month;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads business mileage rates from the IRS standard mileage rates page,
 * {@link #IRS_RATES_URL}.
 * <p>
 * The page has one table, newest row first. Its "Period" column gives when each rate starts,
 * and its "Business use" column gives the rate in cents per mile.
 */
public final class IrsMileageRateParser {
    public static final String IRS_RATES_URL = "https://www.irs.gov/tax-professionals/standard-mileage-rates";

    private static final String PERIOD_HEADER = "Period";
    private static final String BUSINESS_USE_HEADER = "Business use";

    /** Hyphen, en dash or em dash. */
    private static final String DASH = "[-\\u2013\\u2014]";
    /** "7/1/2022-12/31/2022": starts on the first date. */
    private static final Pattern DATE_RANGE =
            Pattern.compile("(\\d{1,2})/(\\d{1,2})/(\\d{4})\\s*" + DASH + ".*");
    /** "2026 (July 1 – Dec. 31)": starts on the first month and day, in that year. */
    private static final Pattern YEAR_WITH_MONTH_RANGE =
            Pattern.compile("(\\d{4})\\s*\\(\\s*([A-Za-z]+)\\.?\\s*(\\d{1,2})\\s*" + DASH + ".*\\)");
    /**
     * "2025", or a year followed by a known footnote, "2018 TCJA": starts on January 1.
     * Any other text after the year fails, because "2027 July 1 – Dec. 31" read as January 1
     * would hide a mid-year rate. Add a footnote here when the IRS adds one.
     */
    private static final Pattern YEAR = Pattern.compile("(\\d{4})(\\s*TCJA)?");
    private static final Pattern CENTS = Pattern.compile("\\d+(\\.\\d+)?");

    private IrsMileageRateParser() {}

    /**
     * Reads the rate table from the top (newest first) down to and including the first row
     * that starts on or before {@code until}. Rows below that one are not read, so an odd
     * format in old history doesn't matter.
     *
     * @throws ProviderException if the page has no rate table, the table has no "Period" or
     * "Business use" header or no data rows, or a row that has to be read can't be parsed.
     */
    public static List<PublishedMileageRate> parseRatesBackTo(String html, LocalDate until) {
        Element table = rateTable(html);
        List<String> headers = headers(table);
        int periodColumn = columnIndex(headers, PERIOD_HEADER);
        int businessColumn = columnIndex(headers, BUSINESS_USE_HEADER);

        Elements rows = table.select("tbody tr");
        if (rows.isEmpty()) {
            throw new ProviderException("The IRS mileage rate table has no data rows.");
        }
        List<PublishedMileageRate> rates = new ArrayList<>();
        for (Element row : rows) {
            PublishedMileageRate rate = new PublishedMileageRate(
                    startDate(cell(row, periodColumn, PERIOD_HEADER)),
                    dollarsFromCents(cell(row, businessColumn, BUSINESS_USE_HEADER)));
            rates.add(rate);
            if (!rate.startDate().isAfter(until)) {
                break;
            }
        }
        return rates;
    }

    private static Element rateTable(String html) {
        Elements tables = Jsoup.parse(html).select("table");
        if (tables.isEmpty()) {
            throw new ProviderException("The IRS mileage rate page has no table.");
        }
        return tables.stream()
                .filter(table -> headers(table).stream().anyMatch(BUSINESS_USE_HEADER::equalsIgnoreCase))
                .findFirst()
                .orElseThrow(() -> new ProviderException(
                        "No table on the IRS mileage rate page has a \"" + BUSINESS_USE_HEADER + "\" column header."));
    }

    private static List<String> headers(Element table) {
        return table.select("thead th").eachText().stream()
                .map(IrsMileageRateParser::normalize)
                .toList();
    }

    private static int columnIndex(List<String> headers, String header) {
        for (int i = 0; i < headers.size(); i++) {
            if (headers.get(i).equalsIgnoreCase(header)) {
                return i;
            }
        }
        throw new ProviderException("The IRS mileage rate table has no \"" + header
                + "\" column header. Its headers are " + headers + ".");
    }

    private static String cell(Element row, int column, String header) {
        Elements cells = row.children();
        if (column >= cells.size()) {
            throw new ProviderException("A row of the IRS mileage rate table has no \"" + header
                    + "\" cell: \"" + normalize(row.text()) + "\"");
        }
        return normalize(cells.get(column).text());
    }

    private static LocalDate startDate(String period) {
        try {
            Matcher m = DATE_RANGE.matcher(period);
            if (m.matches()) {
                return LocalDate.of(Integer.parseInt(m.group(3)), Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)));
            }
            m = YEAR_WITH_MONTH_RANGE.matcher(period);
            if (m.matches()) {
                return LocalDate.of(Integer.parseInt(m.group(1)), month(m.group(2)), Integer.parseInt(m.group(3)));
            }
            m = YEAR.matcher(period);
            if (m.matches()) {
                return LocalDate.of(Integer.parseInt(m.group(1)), 1, 1);
            }
        } catch (DateTimeException ignored) {
            // An impossible date is as unreadable as an unknown format.
        }
        throw new ProviderException("Can't read the start date from the IRS mileage rate Period \"" + period + "\"");
    }

    /** A full month name or an abbreviation of at least three letters: "Jan", "Sept", "July". */
    private static Month month(String name) {
        String lower = name.toLowerCase(Locale.US);
        return Arrays.stream(Month.values())
                .filter(month -> lower.length() >= 3
                        && month.getDisplayName(TextStyle.FULL, Locale.US).toLowerCase(Locale.US).startsWith(lower))
                .findFirst()
                .orElseThrow(() -> new DateTimeException("Unknown month " + name));
    }

    private static BigDecimal dollarsFromCents(String cents) {
        if (!CENTS.matcher(cents).matches()) {
            throw new ProviderException("Can't read the rate in cents from the IRS mileage rate Business use \""
                    + cents + "\"");
        }
        return new BigDecimal(cents).movePointLeft(2);
    }

    /** Cell text with non-breaking spaces as plain spaces, and runs of whitespace collapsed. */
    private static String normalize(String text) {
        return text.replace(' ', ' ').replaceAll("\\s+", " ").trim();
    }
}
