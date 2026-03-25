package database;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import models.Admin;

public class AdminDAO {
    public Admin getAdminById(int id) {
        String query = "SELECT * FROM admins WHERE admin_id = ?";
        Connection connection = DatabaseConnection.getConnection();
        if (connection == null) {
            return null;
        }

        try (Connection conn = connection;
             PreparedStatement stmt = conn.prepareStatement(query)) {
            stmt.setInt(1, id);
            return mapAdmin(stmt.executeQuery());
        } catch (Exception e) {
            e.printStackTrace();
        }
        return null;
    }

    public Admin getActiveAdminByIdAndRole(int id, String requiredRole) {
        String query = "SELECT * FROM admins WHERE admin_id = ? AND account_status = 'Active' AND role = ?";
        Connection connection = DatabaseConnection.getConnection();
        if (connection == null) {
            return null;
        }

        try (Connection conn = connection;
             PreparedStatement stmt = conn.prepareStatement(query)) {
            stmt.setInt(1, id);
            stmt.setString(2, requiredRole);
            return mapAdmin(stmt.executeQuery());
        } catch (Exception e) {
            e.printStackTrace();
        }
        return null;
    }

    private Admin mapAdmin(ResultSet rs) throws SQLException {
        if (rs.next()) {
            return new Admin(
                rs.getInt("admin_id"),
                rs.getString("first_name"),
                rs.getString("last_name"),
                rs.getString("email"),
                rs.getString("role"),
                rs.getString("account_status"),
                rs.getDate("date_created")
            );
        }
        return null;
    }
}
