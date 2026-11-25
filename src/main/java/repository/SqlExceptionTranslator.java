package repository;

import exceptions.RepositoryException;
import org.sqlite.SQLiteException;
import exceptions.CheckConstraintException;
import exceptions.ForeignKeyConstraintException;
import exceptions.NotNullConstraintException;
import exceptions.UniqueConstraintException;

import java.sql.SQLException;

public final class SqlExceptionTranslator {
    private SqlExceptionTranslator() {}

    public static RepositoryException translateSqlException(String message, SQLException e) {
        if (e instanceof SQLiteException sqliteError) {
            return switch (sqliteError.getResultCode()) {
                case SQLITE_CONSTRAINT_UNIQUE -> new UniqueConstraintException(message, e, "constraint_violation.unique");
                case SQLITE_CONSTRAINT_NOTNULL -> new NotNullConstraintException(message, e, "constraint_violation.not_null");
                case SQLITE_CONSTRAINT_CHECK -> new CheckConstraintException(message, e, "constraint_violation.check");
                case SQLITE_CONSTRAINT_FOREIGNKEY -> new ForeignKeyConstraintException(message, e, "constraint_violation.foreign_key");
                default -> new RepositoryException(message, e, "db.sql_error");
            };
        }

        return new RepositoryException(message, e, "db.sql_error");
    }
}
