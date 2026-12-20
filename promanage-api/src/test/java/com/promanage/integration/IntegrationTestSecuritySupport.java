package com.promanage.integration;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;

final class IntegrationTestSecuritySupport {

    private IntegrationTestSecuritySupport() {
    }

    static RequestPostProcessor authenticatedUser(Long userId, String... authorities) {
        List<GrantedAuthority> grantedAuthorities = new ArrayList<>();
        for (String authority : authorities) {
            grantedAuthorities.add(new SimpleGrantedAuthority(authority));
        }

        UsernamePasswordAuthenticationToken authenticationToken =
                new UsernamePasswordAuthenticationToken("mockUser", "password", grantedAuthorities);
        authenticationToken.setDetails(Collections.singletonMap("userId", userId));
        return authentication(authenticationToken);
    }
}
