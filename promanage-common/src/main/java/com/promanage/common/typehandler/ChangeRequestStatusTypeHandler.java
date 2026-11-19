package com.promanage.common.typehandler;

import com.promanage.common.enums.ChangeRequestStatus;
import org.apache.ibatis.type.BaseTypeHandler;
import org.apache.ibatis.type.JdbcType;

import java.sql.CallableStatement;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Arrays;

/**
 * MyBatis type handler for {@link ChangeRequestStatus}.
 * <p>
 * Stores the enum {@code order} (integer) in the database column while exposing
 * the string {@code code} on the entity field, keeping the existing Java API unchanged.
 */
public class ChangeRequestStatusTypeHandler extends BaseTypeHandler<String> {

    @Override
    public void setNonNullParameter(final PreparedStatement ps, final int i, final String parameter, JdbcType jdbcType) throws SQLException {
        final ChangeRequestStatus status = ChangeRequestStatus.fromCode(parameter);
        ps.setInt(i, status != null ? status.getOrder() : -1);
    }

    @Override
    public String getNullableResult(final ResultSet rs, final String columnName) throws SQLException {
        final int order = rs.getInt(columnName);
        return rs.wasNull() ? null : fromOrder(order);
    }

    @Override
    public String getNullableResult(final ResultSet rs, final int columnIndex) throws SQLException {
        final int order = rs.getInt(columnIndex);
        return rs.wasNull() ? null : fromOrder(order);
    }

    @Override
    public String getNullableResult(final CallableStatement cs, final int columnIndex) throws SQLException {
        final int order = cs.getInt(columnIndex);
        return cs.wasNull() ? null : fromOrder(order);
    }

    private static String fromOrder(final int order) {
        return Arrays.stream(ChangeRequestStatus.values())
                .filter(status -> status.getOrder() == order)
                .findFirst()
                .map(ChangeRequestStatus::getCode)
                .orElse(null);
    }
}
