package br.ufmg.mes.shop.api;

import java.util.UUID;
import java.util.concurrent.TimeUnit;

import javax.servlet.RequestDispatcher;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.servlet.handler.HandlerInterceptorAdapter;

public class RequestLoggingInterceptor extends HandlerInterceptorAdapter {

    public static final String REQUEST_ID_HEADER = "X-Request-Id";

    private static final Logger LOG = LoggerFactory.getLogger(RequestLoggingInterceptor.class);
    private static final String ID = RequestLoggingInterceptor.class.getName() + ".id";
    private static final String START = RequestLoggingInterceptor.class.getName() + ".start";

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        // An error dispatch of the same request keeps the original identifier and start time.
        if (request.getAttribute(ID) == null) {
            request.setAttribute(ID, UUID.randomUUID().toString());
            request.setAttribute(START, System.nanoTime());
        }
        response.setHeader(REQUEST_ID_HEADER, (String) request.getAttribute(ID));
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler,
                                Exception exception) {
        Object errorPath = request.getAttribute(RequestDispatcher.ERROR_REQUEST_URI);
        Object path = errorPath == null ? request.getRequestURI() : errorPath;
        if (exception != null) {
            // The status is only defined later, by the security filter or by the error dispatch.
            LOG.warn("{} {} failed with {} [{}]", request.getMethod(), path,
                    exception.getClass().getSimpleName(), request.getAttribute(ID));
            return;
        }
        long elapsed = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - (Long) request.getAttribute(START));
        LOG.info("{} {} {} {}ms [{}]", request.getMethod(), path, response.getStatus(), elapsed,
                request.getAttribute(ID));
    }
}
