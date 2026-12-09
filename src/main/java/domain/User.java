package domain;

public record User(
        int id,
        String username,
        String password,
        String createdAt
) {
    @Override
    public String toString() {
        return "User[id=" + id + ", username=" + username + ", createdAt=" + createdAt + "]";
    }
}
