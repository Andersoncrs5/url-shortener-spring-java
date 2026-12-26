package com.notify.notify.application.email;

import java.util.Map;

/** Porta: monta o HTML de um modelo. */
public interface EmailTemplates {

    String render(String template, Map<String, ?> values);
}
