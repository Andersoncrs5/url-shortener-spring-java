package com.read.api.infrastructure.redirect;

import com.read.api.domain.redirect.AccessDenial;
import com.read.api.domain.redirect.RedirectMetrics;
import com.read.api.domain.redirect.Visitor;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class MicrometerRedirectMetrics implements RedirectMetrics {

    private static final String NONE = "none";

    private final MeterRegistry registry;

    @Override
    public void redirected(Visitor visitor) {
        count("redirected", NONE, visitor.browser(), visitor.os());
    }

    @Override
    public void blocked(AccessDenial denial) {
        count("blocked", denial.rule() == null ? "INACTIVE" : denial.rule().name(), null, null);
    }

    @Override
    public void notFound() {
        count("not_found", NONE, null, null);
    }

    private void count(String outcome, String reason, Enum<?> browser, Enum<?> os) {
        registry.counter("short.url.visits", "outcome", outcome, "reason", reason,
                "browser", browser == null ? NONE : browser.name(), "os", os == null ? NONE : os.name()).increment();
    }
}
