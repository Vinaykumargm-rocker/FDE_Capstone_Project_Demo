package com.bookworm.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;

/** The return window starts at the FORWARD shipment's delivery timestamp. */
@Component
public class ReturnPolicy {

    private final Duration window;

    public ReturnPolicy(@Value("${app.returns.window-days:7}") long windowDays) {
        this.window = Duration.ofDays(windowDays);
    }

    public Duration window() {
        return window;
    }
}
