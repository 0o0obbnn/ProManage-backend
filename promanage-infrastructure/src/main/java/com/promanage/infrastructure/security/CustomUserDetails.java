package com.promanage.infrastructure.security;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.promanage.common.entity.User;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.Collections;
import java.util.List;

public class CustomUserDetails implements UserDetails, SecurityUtils.UserDetailsWithId {
    private static final long serialVersionUID = 1L;

    private final Long id;
    private final String username;
    @JsonIgnore
    private final String password;
    private final Long organizationId;
    private final boolean isActive;
    private final boolean locked;
    private final Collection<? extends GrantedAuthority> authorities;

    public CustomUserDetails(final Long id, final String username, final String password, final Long organizationId, final boolean isActive, final boolean locked, final Collection<? extends GrantedAuthority> authorities) {
        this.id = id;
        this.username = username;
        this.password = password;
        this.organizationId = organizationId;
        this.isActive = isActive;
        this.locked = locked;
        this.authorities = authorities;
    }

    /**
     * Create a CustomUserDetails with explicit authorities (roles + permissions).
     * This is the preferred factory method - call it with authorities loaded from the database.
     */
    public static CustomUserDetails create(final User user, final Collection<? extends GrantedAuthority> authorities) {
        return new CustomUserDetails(
                user.getId(),
                user.getUsername(),
                user.getPassword(),
                user.getOrganizationId(),
                user.getStatus() != null && user.getStatus() == 1,
                user.getStatus() != null && user.getStatus() == 2,
                authorities
        );
    }

    /**
     * @deprecated Use {@link #create(User, Collection)} instead, passing real authorities loaded from the database.
     *             This fallback always grants ROLE_USER which is incorrect for admin/manager users.
     */
    @Deprecated
    public static CustomUserDetails create(final User user) {
        final List<GrantedAuthority> authorities = Collections.singletonList(new SimpleGrantedAuthority("ROLE_USER"));

        return new CustomUserDetails(
                user.getId(),
                user.getUsername(),
                user.getPassword(),
                user.getOrganizationId(),
                user.getStatus() != null && user.getStatus() == 1, // status 1 = active
                user.getStatus() != null && user.getStatus() == 2, // status 2 = locked
                authorities
        );
    }

    public Long getId() {
        return id;
    }

    @Override
    public Long getUserId() {
        return id;
    }

    public Long getOrganizationId() {
        return organizationId;
    }

    @Override
    public String getUsername() {
        return username;
    }

    @Override
    public String getPassword() {
        return password;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return !locked;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }



    @Override
    public boolean isEnabled() {
        return isActive;
    }
}
