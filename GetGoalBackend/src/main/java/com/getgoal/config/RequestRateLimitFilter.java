package com.getgoal.config;

import java.io.IOException;
import java.time.Clock;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;

/** Basic per-instance limits for a single-node deployment. */
public class RequestRateLimitFilter extends OncePerRequestFilter {
    private static final int MAX_IDENTITIES = 10_000;
    private final Map<String, Window> windows = new HashMap<>();
    private final boolean trustRenderProxy;
    private final Clock clock;
    private long lastCleanup;

    public RequestRateLimitFilter(boolean trustRenderProxy) {
        this(trustRenderProxy, Clock.systemUTC());
    }

    RequestRateLimitFilter(boolean trustRenderProxy, Clock clock) {
        this.trustRenderProxy = trustRenderProxy;
        this.clock = clock;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String path = request.getRequestURI();
        int limit;
        long period;
        if ("POST".equals(request.getMethod()) && "/login".equals(path)) {
            limit = 20; period = 10 * 60_000L;
        } else if ("POST".equals(request.getMethod()) && "/add".equals(path)) {
            limit = 5; period = 60 * 60_000L;
        } else if ("/bot/chat".equals(path)) {
            limit = 60; period = 60 * 60_000L;
        } else {
            chain.doFilter(request, response);
            return;
        }
        String address = request.getRemoteAddr();
        String edgeAddress = request.getHeader("CF-Connecting-IP");
        if (trustRenderProxy && edgeAddress != null && edgeAddress.matches("[0-9a-fA-F:.]{3,45}")) address = edgeAddress;
        if (!allow(path + ":" + address, limit, period)) {
            response.setHeader("Retry-After", String.valueOf(period / 1000));
            response.sendError(429, "Too many requests. Please try again later.");
            return;
        }
        chain.doFilter(request, response);
    }

    private synchronized boolean allow(String key, int limit, long period) {
        long now = clock.millis();
        if (now - lastCleanup >= 60_000L) {
            Iterator<Window> it = windows.values().iterator();
            while (it.hasNext()) if (it.next().expiresAt <= now) it.remove();
            lastCleanup = now;
        }
        Window window = windows.get(key);
        if (window == null || window.expiresAt <= now) {
            if (window == null && windows.size() >= MAX_IDENTITIES) return false;
            window = new Window(now + period);
            windows.put(key, window);
        }
        if (window.count >= limit) return false;
        window.count++;
        return true;
    }

    private static final class Window {
        private final long expiresAt;
        private int count;
        private Window(long expiresAt) { this.expiresAt = expiresAt; }
    }
}
