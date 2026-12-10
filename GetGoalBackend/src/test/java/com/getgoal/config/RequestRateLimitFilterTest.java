package com.getgoal.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class RequestRateLimitFilterTest {
    @Test void limitsSignupWithoutTrustingUserProvidedProxyHeadersByDefault() throws Exception {
        RequestRateLimitFilter filter = new RequestRateLimitFilter(false, Clock.fixed(Instant.ofEpochMilli(120000), ZoneOffset.UTC));
        for (int i = 0; i < 6; i++) {
            MockHttpServletRequest request = new MockHttpServletRequest("POST", "/add");
            request.setRemoteAddr("127.0.0.1");
            request.addHeader("CF-Connecting-IP", "192.0.2." + i);
            MockHttpServletResponse response = new MockHttpServletResponse();
            filter.doFilter(request, response, new MockFilterChain());
            assertEquals(i < 5 ? 200 : 429, response.getStatus());
        }
    }
}
