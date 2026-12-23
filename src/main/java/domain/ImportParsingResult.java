package domain;

import java.util.List;

public record ImportParsingResult<T>(
        List<ImportRow<T>> records,
        List<ImportRejection> rejections
) { }
