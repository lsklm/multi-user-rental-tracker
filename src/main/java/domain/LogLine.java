package domain;

import java.time.Instant;

public record LogLine(
        Instant timestamp,
        Severity severity,
        String action,
        String details
) {
    public LogLine(Severity severity, String action, String details) {
        this(Instant.now(), severity, action, details);
    }

    @Override
    public String toString() {
        return timestamp + " | " + severity.name() + " | " + action + " | " + details;
    }
}
