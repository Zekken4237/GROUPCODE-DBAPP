package database;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public final class DatabaseConnection {
    private static final String DEFAULT_URL = "jdbc:mysql://localhost:3306/food_delivery_admin";
    private static final String DEFAULT_USERNAME = "root";
    private static final String DEFAULT_PASSWORD = "admin1234";

    private static volatile String lastError;

    private DatabaseConnection() {
    }

    public static Connection getConnection() {
        String url = System.getenv().getOrDefault("DB_URL", DEFAULT_URL);
        String username = System.getenv().getOrDefault("DB_USERNAME", DEFAULT_USERNAME);
        String password = System.getenv().getOrDefault("DB_PASSWORD", DEFAULT_PASSWORD);
        clearLastError();

        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
            return DriverManager.getConnection(url, username, password);
        } catch (ClassNotFoundException e) {
            lastError = "MySQL JDBC driver not found. Start the app with mysql-connector-j on the classpath.";
            System.out.println("Error: " + lastError);
            e.printStackTrace();
        } catch (SQLException e) {
            lastError = "Could not connect to the database at " + url + ". " + e.getMessage();
            System.out.println("Error: " + lastError);
            e.printStackTrace();
        }
        return null;
    }

    public static String getLastError() {
        return lastError;
    }

    public static void clearLastError() {
        lastError = null;
    }
}
