package domain;

import java.nio.file.Path;

public record ImportRejection(
        Path file,
        long lineNumber,
        String reason
) {}
