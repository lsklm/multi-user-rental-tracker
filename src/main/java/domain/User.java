package domain;

public record User(
        int id,
        String username,
        String password,
        String createdAt
) {}
