package uniplace.engine;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;

/**
 * Independent oracle for POST /allowance, written from OFF-05, OFF-07 and the /allowance description in
 * engine/openapi.yaml, not from the Engine's answers.
 *
 * <p>months = whole calendar months from startDate to endDate (both inclusive) + remaining days / 30. Month k
 * (k = 1, 2, ...) ends on the day before the start's day-of-month in the k-th following month, or on the last day of
 * that month when it has no such day. Lines: base = A x months; transport = T x months when weeklyHours >= 30;
 * cap adjustment = -(A + monthly transport - cap) x months when positive; penalty = -subtotal x min(penaltyCap,
 * penaltyRate x started weeks of lateDays); only the total is rounded, to 2 decimals, halves up.
 */
final class AllowanceOracle {

    static final MathContext MC = new MathContext(30);

    private AllowanceOracle() {
    }

    record Input(BigDecimal allowance, LocalDate start, LocalDate end, int weeklyHours, int lateDays,
                 BigDecimal transport, BigDecimal cap, BigDecimal penaltyRate, BigDecimal penaltyCap) {

        static Input of(String allowance, String start, String end, int hours, int lateDays) {
            return new Input(new BigDecimal(allowance), LocalDate.parse(start), LocalDate.parse(end), hours, lateDays,
                    new BigDecimal("300"), new BigDecimal("5000"), new BigDecimal("0.05"), new BigDecimal("0.20"));
        }

        Input withSettings(String transport, String cap, String rate, String penaltyCap) {
            return new Input(allowance, start, end, weeklyHours, lateDays, new BigDecimal(transport),
                    new BigDecimal(cap), new BigDecimal(rate), new BigDecimal(penaltyCap));
        }

        /** Request body with every Settings value sent explicitly. */
        String json() {
            return "{\"monthlyAllowance\":" + allowance.toPlainString() + ",\"startDate\":\"" + start
                    + "\",\"endDate\":\"" + end + "\",\"weeklyHours\":" + weeklyHours + ",\"lateDays\":" + lateDays
                    + ",\"transportSupplement\":" + transport.toPlainString() + ",\"monthlyCap\":"
                    + cap.toPlainString() + ",\"penaltyRate\":" + penaltyRate.toPlainString() + ",\"penaltyCap\":"
                    + penaltyCap.toPlainString() + "}";
        }
    }

    /** Last day of the k-th month counted from {@code start}. */
    static LocalDate endOfMonth(LocalDate start, int k) {
        YearMonth ym = YearMonth.from(start).plusMonths(k);
        return start.getDayOfMonth() <= ym.lengthOfMonth()
                ? ym.atDay(start.getDayOfMonth()).minusDays(1)
                : ym.atEndOfMonth();
    }

    static BigDecimal months(LocalDate start, LocalDate end) {
        int whole = 0;
        while (!endOfMonth(start, whole + 1).isAfter(end)) {
            whole++;
        }
        LocalDate lastCovered = whole == 0 ? start.minusDays(1) : endOfMonth(start, whole);
        long remaining = ChronoUnit.DAYS.between(lastCovered, end);
        return BigDecimal.valueOf(whole).add(BigDecimal.valueOf(remaining).divide(BigDecimal.valueOf(30), MC));
    }

    static BigDecimal total(Input in) {
        BigDecimal m = months(in.start(), in.end());
        boolean transportApplies = in.weeklyHours() >= 30;
        BigDecimal monthlyTransport = transportApplies ? in.transport() : BigDecimal.ZERO;
        BigDecimal subtotal = in.allowance().multiply(m, MC).add(monthlyTransport.multiply(m, MC));
        BigDecimal over = in.allowance().add(monthlyTransport).subtract(in.cap());
        if (over.signum() > 0) {
            subtotal = subtotal.subtract(over.multiply(m, MC));
        }
        int startedWeeks = (in.lateDays() + 6) / 7;
        BigDecimal rate = in.penaltyRate().multiply(BigDecimal.valueOf(startedWeeks)).min(in.penaltyCap());
        BigDecimal total = subtotal.subtract(subtotal.multiply(rate, MC));
        return total.setScale(2, RoundingMode.HALF_UP);
    }
}
