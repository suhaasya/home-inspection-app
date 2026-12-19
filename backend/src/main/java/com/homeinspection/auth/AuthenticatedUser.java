package com.homeinspection.auth;

import com.homeinspection.users.UserRole;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.security.Principal;
import java.util.Collection;
import java.util.List;

public record AuthenticatedUser(
        String id,
        String email,
        UserRole role,
        boolean mustChangePassword
) implements Principal {

    @Override
    public String getName() {
        return id;
    }

    public Collection<? extends GrantedAuthority> authorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }
}
