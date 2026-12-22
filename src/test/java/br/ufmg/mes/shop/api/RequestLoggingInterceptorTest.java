package br.ufmg.mes.shop.api;

import javax.servlet.RequestDispatcher;

import org.junit.Rule;
import org.junit.Test;
import org.springframework.boot.test.rule.OutputCapture;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;

public class RequestLoggingInterceptorTest {

    @Rule
    public final OutputCapture output = new OutputCapture();

    private final RequestLoggingInterceptor interceptor = new RequestLoggingInterceptor();
    private final MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/products");
    private final MockHttpServletResponse response = new MockHttpServletResponse();

    @Test
    public void logsTheOutcomeWithTheIdentifierSentToTheClient() {
        request.setQueryString("page=1");
        assertThat(interceptor.preHandle(request, response, this)).isTrue();
        response.setStatus(404);
        interceptor.afterCompletion(request, response, this, null);

        assertThat(response.getHeader("X-Request-Id")).matches("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}");
        assertThat(output.toString()).contains("INFO").contains("GET /api/products 404 ")
                .contains("[" + response.getHeader("X-Request-Id") + "]").doesNotContain("page=1");
    }

    @Test
    public void keepsTheIdentifierAndThePathInTheErrorDispatch() {
        interceptor.preHandle(request, response, this);
        String id = response.getHeader("X-Request-Id");
        interceptor.afterCompletion(request, response, this, new IllegalStateException("detalhe interno"));
        assertThat(output.toString()).contains("WARN")
                .contains("GET /api/products failed with IllegalStateException [" + id + "]")
                .doesNotContain("detalhe interno");

        MockHttpServletResponse error = new MockHttpServletResponse();
        request.setRequestURI("/error");
        request.setAttribute(RequestDispatcher.ERROR_REQUEST_URI, "/api/products");
        interceptor.preHandle(request, error, this);
        error.setStatus(500);
        interceptor.afterCompletion(request, error, this, null);
        assertThat(error.getHeader("X-Request-Id")).isEqualTo(id);
        assertThat(output.toString()).contains("GET /api/products 500 ").doesNotContain("/error");
    }

    @Test
    public void identifiesEachRequestSeparately() {
        MockHttpServletResponse other = new MockHttpServletResponse();
        interceptor.preHandle(request, response, this);
        interceptor.preHandle(new MockHttpServletRequest("GET", "/api/products"), other, this);
        assertThat(other.getHeader("X-Request-Id")).isNotEqualTo(response.getHeader("X-Request-Id"));
    }
}
