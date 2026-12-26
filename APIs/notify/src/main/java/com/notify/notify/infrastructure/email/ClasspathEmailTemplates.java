package com.notify.notify.infrastructure.email;

import com.notify.notify.application.email.EmailTemplates;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

/** Modelos em {@code templates/*.html}, com campos {@code {{nome}}}. Todo valor é escapado: o nome é escolhido pelo usuário. */
@Component
public class ClasspathEmailTemplates implements EmailTemplates {

    private static final Pattern FIELD = Pattern.compile("\\{\\{(\\w+)}}");

    private final Map<String, Object> links;

    public ClasspathEmailTemplates(@org.springframework.beans.factory.annotation.Value("${app.public-url}") String publicUrl) {
        this.links = Map.of("publicUrl", publicUrl);
    }

    @Override
    public String render(String template, Map<String, ?> values) {
        return FIELD.matcher(read(template)).replaceAll(field -> {
            String name = field.group(1);
            Object value = values.containsKey(name) ? values.get(name) : links.get(name);
            if (value == null) throw new IllegalArgumentException("Missing value for " + name + " in " + template);
            return Matcher.quoteReplacement(HtmlUtils.htmlEscape(value.toString(), StandardCharsets.UTF_8.name()));
        });
    }

    private static String read(String template) {
        try {
            return new ClassPathResource("templates/" + template + ".html").getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
