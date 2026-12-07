package campus.melody.model;

import java.time.Instant;

public record AppSettings(
        String announcement,
        String rules,
        boolean requestsOpen,
        boolean votesOpen,
        Instant updatedAt
) {
}
