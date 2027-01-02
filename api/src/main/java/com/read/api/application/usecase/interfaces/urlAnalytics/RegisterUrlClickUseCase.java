package com.read.api.application.usecase.interfaces.urlAnalytics;

import com.read.api.domain.event.UrlClickedEvent;
import com.read.api.utils.result.Result;

public interface RegisterUrlClickUseCase {
    Result<Void> execute(UrlClickedEvent event);
}
