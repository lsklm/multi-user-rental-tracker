package domain;

import java.util.List;

public record ImportResult(
        int inserted,
        int matched,
        List<ImportRejection> rejections
) {
    public int rejected() {
        return rejections.size();
    }
}
