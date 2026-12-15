package com.fincore.model;

import java.time.Instant;

/**
 * Immutable audit trail event processed asynchronously.
 */
public record AuditEvent(
        Instant timestamp,
        String action,
        String accountId,
        String details
) {
    public String toLogLine() {
        return String.format("[%s] %-16s | account=%-10s | %s",
                timestamp, action, accountId == null ? "-" : accountId, details);
    }
}
