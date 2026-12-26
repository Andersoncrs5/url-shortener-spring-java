package com.read.api.domain.redirect;

@FunctionalInterface
public interface PasswordMatcher {

    boolean matches(String password, String hash);
}
