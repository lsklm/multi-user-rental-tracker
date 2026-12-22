package domain;

import java.nio.file.Path;

public record ImportRow<T>(
        T data,
        Path file,
        long lineNumber
) {}
