package br.ufmg.mes.shop.order;

import junitparams.JUnitParamsRunner;
import junitparams.Parameters;
import org.junit.Test;
import org.junit.runner.RunWith;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

@RunWith(JUnitParamsRunner.class)
public class OrderFilterTest {

    private static final String START = "2026-10-15T00:00:00Z";

    @Test
    @Parameters(method = "invalidInstants")
    public void identifiesTheFieldWithAnInvalidInstant(String value) {
        assertThat(rejected(value, null).getField()).isEqualTo("start");
        assertThat(rejected(null, value).getField()).isEqualTo("end");
        assertThat(rejected(value, null)).hasMessage("deve ser um instante ISO-8601 com Z");
    }

    @SuppressWarnings("unused")
    private Object[] invalidInstants() {
        return new Object[] {
                new Object[] {""},
                new Object[] {"Z"},
                new Object[] {"2026-10-15"},
                new Object[] {"2026-10-15T00:00:00"},
                new Object[] {"2026-10-15T00:00:00-03:00"},
                new Object[] {"2026-02-30T00:00:00Z"}
        };
    }

    @Test
    @Parameters({"2026-10-15T00:00:00Z", "2026-10-14T23:59:59.999999Z"})
    public void requiresTheEndToBeAfterTheStart(String end) {
        InvalidOrderRequestException exception = rejected(START, end);
        assertThat(exception.getField()).isEqualTo("end");
        assertThat(exception).hasMessage("deve ser posterior a start");
    }

    @Test
    public void acceptsOpenAndMinimalIntervals() {
        assertThat(rejected(null, null)).isNull();
        assertThat(rejected(START, null)).isNull();
        assertThat(rejected(null, START)).isNull();
        assertThat(rejected(START, "2026-10-15T00:00:00.000001Z")).isNull();
    }

    private static InvalidOrderRequestException rejected(String start, String end) {
        return catchThrowableOfType(() -> new OrderFilter(null, null, start, end),
                InvalidOrderRequestException.class);
    }
}
