package domain;

import java.util.List;

public record ImportDatabase(
        List<ImportRow<User>> users,
        List<ImportRow<Item>> items,
        List<ImportRow<Rental>> rentals,
        List<ImportRejection> rejections
) {}
