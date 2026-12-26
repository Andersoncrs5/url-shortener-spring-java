package com.read.api.infrastructure.config.security;

import java.time.LocalDateTime;
import com.read.api.domain.model.UserModel;
import com.read.api.domain.repository.UserRepository;
import com.read.api.utils.metrics.observed.ObservedMetric;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import com.read.api.infrastructure.config.security.classes.UserPrincipal;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
@RequiredArgsConstructor
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository users;

    @Override
    @ObservedMetric("custom.user.details.load.user.username")
    public @NonNull UserDetails loadUserByUsername(@NonNull String email) throws UsernameNotFoundException {
        return toPrincipal(users.findByEmailIgnoreCase(email));
    }

    /** Sem cache: perder um papel ou ser bloqueado vale na requisição seguinte. */
    @ObservedMetric("custom.user.details.load.user.id")
    public UserPrincipal loadUserById(Long id) {
        return toPrincipal(users.findById(id));
    }

    private UserPrincipal toPrincipal(Optional<UserModel> found) {
        UserModel user = found.orElseThrow(() -> new UsernameNotFoundException("User not found"));
        if (!user.isActive()) throw new DisabledException("User disabled");
        if (user.isBlocked(LocalDateTime.now())) throw new LockedException("User blocked");

        return new UserPrincipal(user.getId(), user.getEmail(), "",
                user.getRoles().stream().map(role -> new SimpleGrantedAuthority("ROLE_" + role)).toList(), user);
    }
}
