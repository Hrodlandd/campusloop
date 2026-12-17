package com.hrodland.campusloop.security;

import com.hrodland.campusloop.exception.BusinessException;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.SequenceInputStream;
import java.nio.charset.StandardCharsets;

public class AuthRateLimitFilter extends OncePerRequestFilter {
    private final AuthRateLimiter rateLimiter;
    private final ObjectMapper objectMapper;
    public AuthRateLimitFilter(AuthRateLimiter rateLimiter, ObjectMapper objectMapper) {
        this.rateLimiter = rateLimiter;
        this.objectMapper = objectMapper;
    }

    private boolean isPostTo(HttpServletRequest request, String path) {
        String requestPath = request.getRequestURI().substring(request.getContextPath().length());
        return "POST".equals(request.getMethod()) && path.equals(requestPath);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    jakarta.servlet.FilterChain filterChain) throws IOException,
            jakarta.servlet.ServletException {
        if (isPostTo(request, "/api/auth/register")) {
            try {
                rateLimiter.checkRegistration(request.getRemoteAddr());
            } catch (BusinessException exception) {
                reject(response, exception);
                return;
            }
            filterChain.doFilter(request, response);
            return;
        }
        if (!isPostTo(request, "/api/auth/login")) {
            filterChain.doFilter(request, response);
            return;
        }

        ServletInputStream bodyStream = request.getInputStream();
        byte[] body = bodyStream.readNBytes(16_384);
        try {
            String email = extractEmail(body);
            rateLimiter.checkLogin(request.getRemoteAddr(), email);
        } catch (BusinessException exception) {
            reject(response, exception);
            return;
        }
        filterChain.doFilter(new CachedBodyRequest(request, body, bodyStream), response);
    }

    private void reject(HttpServletResponse response, BusinessException exception) throws IOException {
        response.setStatus(exception.getStatus().value());
        response.setContentType("application/problem+json");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write("{\"status\":" + exception.getStatus().value()
                + ",\"detail\":\"Too many authentication attempts\"}");
    }

    private String extractEmail(byte[] body) {
        try {
            JsonNode root = objectMapper.readTree(body);
            JsonNode email = root == null ? null : root.get("email");
            return email != null && email.isString() ? email.stringValue() : "";
        } catch (tools.jackson.core.JacksonException exception) {
            return "";
        }
    }

    private static final class CachedBodyRequest extends HttpServletRequestWrapper {
        private final byte[] body;
        private final ServletInputStream remainingBody;

        private CachedBodyRequest(HttpServletRequest request, byte[] body, ServletInputStream remainingBody) {
            super(request);
            this.body = body;
            this.remainingBody = remainingBody;
        }

        @Override
        public ServletInputStream getInputStream() {
            var input = new SequenceInputStream(new ByteArrayInputStream(body), remainingBody);
            return new ServletInputStream() {
                private boolean finished;

                @Override
                public int read() throws IOException {
                    int value = input.read();
                    finished = value < 0;
                    return value;
                }

                @Override
                public boolean isFinished() {
                    return finished;
                }

                @Override
                public boolean isReady() {
                    return true;
                }

                @Override
                public void setReadListener(ReadListener listener) {
                    throw new UnsupportedOperationException("Asynchronous request reads are not supported");
                }
            };
        }

        @Override
        public BufferedReader getReader() throws IOException {
            String encoding = getCharacterEncoding();
            return new BufferedReader(encoding == null
                    ? new InputStreamReader(getInputStream(), StandardCharsets.UTF_8)
                    : new InputStreamReader(getInputStream(), encoding));
        }

    }
}
