package util;

import exceptions.MappingException;

import java.sql.ResultSet;
import java.sql.SQLException;

public class VerifyMapping {
    private VerifyMapping() {}

    public static String requiredText(ResultSet rs, String column) throws SQLException, MappingException {
        Object value = rs.getObject(column);

        if (!(value instanceof String text)) {
            throw new MappingException("Expected text in column: " + column);
        }

        return text;
    }

    public static String nullableText(ResultSet rs, String column) throws SQLException, MappingException {
        Object value = rs.getObject(column);
        if (value == null) return null;
        if (value instanceof String text) return text;
        throw new MappingException("Expected text in column: " + column);
    }

    public static int requiredInt(ResultSet rs, String column) throws SQLException, MappingException {
        Object value = rs.getObject(column);

        if(!(value instanceof Number number) || !(value instanceof Integer || value instanceof Long)) {
            throw new MappingException("Expected an integer in column: " + column);
        }

        long result = number.longValue();

        if (result < Integer.MIN_VALUE || result > Integer.MAX_VALUE) {
            throw new MappingException("Integer out of range in column: " + column);
        }

        return (int) result;
    }

    public static float requiredPositiveFloat(ResultSet rs, String column) throws SQLException, MappingException {
        Object value = rs.getObject(column);

        if (!(value instanceof Number number)) {
            throw new MappingException(("Expected a number in column: " + column));
        }

        float result = number.floatValue();

        if (!Float.isFinite(result) || result <= 0) {
            throw new MappingException("Invalid positive number in column: " + column);
        }

        return result;
    }
}
