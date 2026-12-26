package com.read.api.infrastructure.redirect;

import com.read.api.domain.redirect.RedirectRuleSelector;
import com.read.api.domain.redirect.UrlAccessPolicy;
import com.read.api.domain.redirect.VisitCounter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class RedirectConfig {

    @Bean
    UrlAccessPolicy urlAccessPolicy(PasswordEncoder encoder, VisitCounter visits) {
        return new UrlAccessPolicy(encoder::matches, visits);
    }

    @Bean
    RedirectRuleSelector redirectRuleSelector() {
        return new RedirectRuleSelector();
    }
}
