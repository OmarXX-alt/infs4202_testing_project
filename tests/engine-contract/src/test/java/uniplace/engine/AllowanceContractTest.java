package uniplace.engine;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * POST /allowance (OFF-05, OFF-07, REL-02). Every expected total comes from {@link AllowanceOracle}, an
 * independent implementation of the formula in the Requirements and engine/openapi.yaml.
 */
@DisplayName("Engine /allowance")
class AllowanceContractTest {

    private static void assertTotal(AllowanceOracle.Input in) {
        EngineApi.Response r = EngineApi.post("/allowance", in.json());
        assertEquals(200, r.status(), "body: " + r.body());
        BigDecimal expected = AllowanceOracle.total(in);
        BigDecimal actual = r.body().get("total").decimalValue();
        assertEquals(0, expected.compareTo(actual),
                "expected total " + expected + " but was " + actual + "; request " + in.json() + "; body " + r.body());
    }

    @ParameterizedTest(name = "{0}: {1} to {2}")
    @CsvSource(delimiter = '|', value = {
            "3 whole months from the 1st     | 2026-01-01 | 2026-03-31",
            "1 whole month mid-month         | 2026-01-15 | 2026-02-14",
            "February from the 1st           | 2026-02-01 | 2026-02-28",
            "6 whole months across year end  | 2026-10-10 | 2027-04-09"
    })
    @DisplayName("TC-OFF-013 [OFF-05] base = monthly allowance x whole months (start and end inclusive)")
    void wholeMonths(String name, String start, String end) {
        assertTotal(AllowanceOracle.Input.of("3000", start, end, 20, 0));
    }

    @ParameterizedTest(name = "{0}: {1} to {2}")
    @CsvSource(delimiter = '|', value = {
            "1 day = 1/30 month             | 2026-01-01 | 2026-01-01",
            "30 days inside one month       | 2026-01-01 | 2026-01-30",
            "1 month + 1 day                | 2026-01-01 | 2026-02-01",
            "1 month + 15 days              | 2026-01-01 | 2026-02-15",
            "2 months + 29 days             | 2026-03-05 | 2026-06-02"
    })
    @DisplayName("TC-OFF-014 [OFF-05] a partial month counts as remaining days / 30")
    void partialMonths(String name, String start, String end) {
        assertTotal(AllowanceOracle.Input.of("3000", start, end, 20, 0));
    }

    @ParameterizedTest(name = "{0}: {1} to {2}")
    @CsvSource(delimiter = '|', value = {
            "31 Jan to 28 Feb is 1 month (Feb has no 31st)  | 2026-01-31 | 2026-02-28",
            "31 Jan to 27 Feb is 28 days                    | 2026-01-31 | 2026-02-27",
            "31 Jan to 30 Mar is 2 months                   | 2026-01-31 | 2026-03-30",
            "30 Jan to 28 Feb is 1 month (Feb has no 30th)  | 2026-01-30 | 2026-02-28",
            "29 Feb 2028 to 28 Mar 2028 is 1 month (leap)   | 2028-02-29 | 2028-03-28"
    })
    @DisplayName("TC-OFF-015 [OFF-05] month-end starts: a month runs to the end of a shorter next month")
    void monthEndStarts(String name, String start, String end) {
        assertTotal(AllowanceOracle.Input.of("3000", start, end, 20, 0));
    }

    @ParameterizedTest(name = "{0} weekly hours")
    @ValueSource(ints = {10, 29, 30, 31, 40})
    @DisplayName("TC-OFF-016 [OFF-05] transport supplement of 300 per month from 30 weekly hours")
    void transportBoundary(int hours) {
        assertTotal(AllowanceOracle.Input.of("3000", "2026-01-01", "2026-03-31", hours, 0));
    }

    @ParameterizedTest(name = "allowance {0}, {1} h")
    @CsvSource({
            "4699, 40", "4700, 40", "4701, 40", "4800, 40", "5000, 40", "5000, 20"
    })
    @DisplayName("TC-OFF-017 [OFF-05] the monthly total after the transport supplement is capped at 5,000")
    void capIncludesTransport(String allowance, int hours) {
        assertTotal(AllowanceOracle.Input.of(allowance, "2026-01-01", "2026-03-31", hours, 0));
    }

    @ParameterizedTest(name = "{0} late days")
    @ValueSource(ints = {0, 1, 7, 8, 21, 22, 28, 29, 60})
    @DisplayName("TC-OFF-018 [OFF-05, OFF-07] penalty 5% per started week of late documents, capped at 20%")
    void latePenalty(int lateDays) {
        assertTotal(AllowanceOracle.Input.of("3000", "2026-01-01", "2026-03-31", 40, lateDays));
    }

    @ParameterizedTest(name = "transport {0}, cap {1}, rate {2}, penalty cap {3}, allowance {4}, {5} h, {6} late days")
    @CsvSource({
            // decision table: transport applies x cap exceeded x penalty applies, with Settings values changed
            "500, 5000, 0.05, 0.20, 3000, 40, 0",
            "500, 5000, 0.10, 0.30, 3000, 40, 15",
            "300, 4000, 0.05, 0.20, 4500, 20, 0",
            "300, 4000, 0.05, 0.20, 4500, 20, 10",
            "0,   5000, 0.05, 0.20, 3000, 40, 0",
            "300, 5000, 0.00, 0.20, 3000, 40, 30"
    })
    @DisplayName("TC-OFF-019 [OFF-05, ADM-01] Settings values sent with the request are used (decision table)")
    void settingsValuesAreUsed(String transport, String cap, String rate, String penaltyCap, String allowance,
                               int hours, int lateDays) {
        assertTotal(AllowanceOracle.Input.of(allowance, "2026-01-01", "2026-03-31", hours, lateDays)
                .withSettings(transport, cap, rate, penaltyCap));
    }

    @ParameterizedTest(name = "allowance {0} for {1} to {2}")
    @CsvSource({
            "0.15,    2026-01-01, 2026-01-01",   // 0.005
            "3.15,    2026-01-01, 2026-01-01",   // 0.105
            "4.35,    2026-01-01, 2026-01-01",   // 0.145
            "1000,    2026-01-01, 2026-02-01"    // 1033.333...
    })
    @DisplayName("TC-OFF-020 [OFF-05] the total is rounded to 2 decimals, halves up")
    void roundingHalfUp(String allowance, String start, String end) {
        assertTotal(AllowanceOracle.Input.of(allowance, start, end, 20, 0));
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', value = {
            "weeklyHours 9                | weeklyHours      | {\"monthlyAllowance\":3000,\"startDate\":\"2026-01-01\",\"endDate\":\"2026-03-31\",\"weeklyHours\":9,\"lateDays\":0}",
            "weeklyHours 41               | weeklyHours      | {\"monthlyAllowance\":3000,\"startDate\":\"2026-01-01\",\"endDate\":\"2026-03-31\",\"weeklyHours\":41,\"lateDays\":0}",
            "monthlyAllowance -0.01       | monthlyAllowance | {\"monthlyAllowance\":-0.01,\"startDate\":\"2026-01-01\",\"endDate\":\"2026-03-31\",\"weeklyHours\":20,\"lateDays\":0}",
            "monthlyAllowance 5000.01     | monthlyAllowance | {\"monthlyAllowance\":5000.01,\"startDate\":\"2026-01-01\",\"endDate\":\"2026-03-31\",\"weeklyHours\":20,\"lateDays\":0}",
            "lateDays -1                  | lateDays         | {\"monthlyAllowance\":3000,\"startDate\":\"2026-01-01\",\"endDate\":\"2026-03-31\",\"weeklyHours\":20,\"lateDays\":-1}",
            "endDate before startDate     | endDate          | {\"monthlyAllowance\":3000,\"startDate\":\"2026-03-01\",\"endDate\":\"2026-01-01\",\"weeklyHours\":20,\"lateDays\":0}",
            "startDate 30 February        | startDate        | {\"monthlyAllowance\":3000,\"startDate\":\"2026-02-30\",\"endDate\":\"2026-03-31\",\"weeklyHours\":20,\"lateDays\":0}"
    })
    @DisplayName("TC-OFF-021 [REL-02] out-of-domain input gives 400 naming the field")
    void invalidInputRefused(String name, String field, String json) {
        EngineApi.Response r = EngineApi.post("/allowance", json);
        assertAll(() -> assertEquals(400, r.status(), "body: " + r.body()),
                () -> assertEquals(field, r.body().path("field").asText(), "body: " + r.body()));
    }

    @ParameterizedTest(name = "allowance {0}, {1} h")
    @CsvSource({"0, 10", "5000, 10", "3000, 40"})
    @DisplayName("TC-OFF-021b [REL-02] domain limits themselves are accepted")
    void domainLimitsAccepted(String allowance, int hours) {
        assertTotal(AllowanceOracle.Input.of(allowance, "2026-01-01", "2026-03-31", hours, 0));
    }

    @ParameterizedTest(name = "without {0}")
    @ValueSource(strings = {"monthlyAllowance", "startDate", "endDate", "weeklyHours", "lateDays"})
    @DisplayName("TC-OFF-022 [REL-02] a missing required field gives 400 naming it, never 500")
    void missingRequiredField(String missing) {
        List<String> parts = new ArrayList<>(List.of("\"monthlyAllowance\":3000", "\"startDate\":\"2026-01-01\"",
                "\"endDate\":\"2026-03-31\"", "\"weeklyHours\":20", "\"lateDays\":0"));
        parts.removeIf(p -> p.startsWith("\"" + missing + "\""));
        EngineApi.Response r = EngineApi.post("/allowance", "{" + String.join(",", parts) + "}");
        assertAll(() -> assertEquals(400, r.status(), "body: " + r.body()),
                () -> assertEquals(missing, r.body().path("field").asText(), "body: " + r.body()));
    }

    @Test
    @DisplayName("TC-OFF-023 [OFF-05, OFF-06] statement lines in contract order: base, transport, cap, penalty, total")
    void lineOrder() {
        AllowanceOracle.Input in = AllowanceOracle.Input.of("4500", "2026-01-01", "2026-03-31", 40, 10)
                .withSettings("300", "4000", "0.05", "0.20");
        EngineApi.Response r = EngineApi.post("/allowance", in.json());
        assertEquals(200, r.status());
        List<String> labels = new ArrayList<>();
        for (JsonNode line : r.body().get("lines")) {
            labels.add(line.get("label").asText().split(" ")[0]);
        }
        assertEquals(List.of("Base", "Transport", "Monthly", "Late", "Total"), labels, "body: " + r.body());
    }
}
