package com.promanage.infrastructure.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SecurityHeadersFilterTest {

    private SecurityHeadersFilter filter;
    private FilterChain filterChain;

    @BeforeEach
    void setUp() {
        filter = new SecurityHeadersFilter();
        filterChain = mock(FilterChain.class);
        
        // Set default values for @Value fields
        ReflectionTestUtils.setField(filter, "cspEnabled", true);
        ReflectionTestUtils.setField(filter, "hstsEnabled", true);
        ReflectionTestUtils.setField(filter, "hstsMaxAge", 31536000L);
        ReflectionTestUtils.setField(filter, "hstsIncludeSubDomains", true);
    }

    @Test
    void whenRequestIsRegular_thenAddSecurityHeaders() throws ServletException, IOException {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRequestURI("/api/projects");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilterInternal(request, response, filterChain);

        // Verify basic headers
        assertEquals("DENY", response.getHeader("X-Frame-Options"));
        assertEquals("nosniff", response.getHeader("X-Content-Type-Options"));
        assertEquals("strict-origin-when-cross-origin", response.getHeader("Referrer-Policy"));
        assertEquals("1; mode=block", response.getHeader("X-XSS-Protection"));

        // Verify CSP and Nonce
        String csp = response.getHeader("Content-Security-Policy");
        assertNotNull(csp);
        assertTrue(csp.contains("script-src 'self' 'nonce-"));
        
        String nonce = (String) request.getAttribute(SecurityHeadersFilter.CSP_NONCE_ATTRIBUTE);
        assertNotNull(nonce);
        assertTrue(csp.contains("'nonce-" + nonce + "'"));

        verify(filterChain).doFilter(request, response);
    }

    @Test
    void whenRequestIsWebSocket_thenSkipHeaders() throws ServletException, IOException {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Upgrade", "websocket");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilterInternal(request, response, filterChain);

        assertNull(response.getHeader("X-Frame-Options"));
        assertNull(response.getHeader("Content-Security-Policy"));

        verify(filterChain).doFilter(request, response);
    }

    @Test
    void whenRequestIsSensitive_thenAddCacheControl() throws ServletException, IOException {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRequestURI("/api/v1/auth/login");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilterInternal(request, response, filterChain);

        assertEquals("no-store, no-cache, must-revalidate, proxy-revalidate, max-age=0", 
                    response.getHeader("Cache-Control"));
        assertEquals("no-cache", response.getHeader("Pragma"));
        assertEquals("0", response.getHeader("Expires"));
    }

    @Test
    void whenRequestIsSecure_thenAddHsts() throws ServletException, IOException {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSecure(true);
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilterInternal(request, response, filterChain);

        String hsts = response.getHeader("Strict-Transport-Security");
        assertNotNull(hsts);
        assertTrue(hsts.contains("max-age=31536000"));
        assertTrue(hsts.contains("includeSubDomains"));
        assertTrue(hsts.contains("preload"));
    }
}
