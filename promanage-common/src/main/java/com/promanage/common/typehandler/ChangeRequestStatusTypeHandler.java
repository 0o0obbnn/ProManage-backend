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
    public void setNonNullParameter(PreparedStatement ps, int i, String parameter, JdbcType jdbcType) throws SQLException {
        ChangeRequestStatus status = ChangeRequestStatus.fromCode(parameter);
        ps.setInt(i, status != null ? status.getOrder() : -1);
    }

    @Override
    public String getNullableResult(ResultSet rs, String columnName) throws SQLException {
        int order = rs.getInt(columnName);
        return rs.wasNull() ? null : fromOrder(order);
    }

    @Override
    public String getNullableResult(ResultSet rs, int columnIndex) throws SQLException {
        int order = rs.getInt(columnIndex);
        return rs.wasNull() ? null : fromOrder(order);
    }

    @Override
    public String getNullableResult(CallableStatement cs, int columnIndex) throws SQLException {
        int order = cs.getInt(columnIndex);
        return cs.wasNull() ? null : fromOrder(order);
    }

    private static String fromOrder(int order) {
        return Arrays.stream(ChangeRequestStatus.values())
                .filter(status -> status.getOrder() == order)
                .findFirst()
                .map(ChangeRequestStatus::getCode)
                .orElse(null);
    }
}
