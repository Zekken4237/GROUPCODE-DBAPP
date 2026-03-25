package database;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.Locale;
import models.Admin;

public class TransactionDAO {
    private static final String RESTAURANT_ADMIN_ROLE = "Restaurant Admin";
    private static final String RIDER_ADMIN_ROLE = "Rider Admin";
    private static final String FINANCE_ADMIN_ROLE = "Finance Admin";

    private final AdminDAO adminDAO = new AdminDAO();
    private String lastError;
    private int lastGeneratedPaymentId;
    private double lastAggregatedGrossSales;

    public boolean approveRestaurantApplication(int applicationId, int adminId, int newRestaurantId, String accountNumber) {
        clearLastState();
        if (isBlank(accountNumber)) {
            return fail("Restaurant approval failed. Account number is required.");
        }

        Admin admin = adminDAO.getActiveAdminByIdAndRole(adminId, RESTAURANT_ADMIN_ROLE);
        if (admin == null) {
            return fail("Restaurant approval failed. Admin " + adminId + " is not an active " + RESTAURANT_ADMIN_ROLE + ".");
        }

        Connection connection = DatabaseConnection.getConnection();
        if (connection == null) {
            return fail(DatabaseConnection.getLastError());
        }

        String updateAppQuery = "UPDATE restaurant_applications SET application_status = 'Approved', reviewed_by_admin_id = ?, review_date = CURRENT_DATE, rejection_reason = NULL WHERE application_id = ? AND application_status = 'Pending'";
        String insertRestoQuery = "INSERT INTO restaurants (restaurant_id, application_id, restaurant_name, account_number) VALUES (?, ?, ?, ?)";

        try (Connection conn = connection) {
            conn.setAutoCommit(false);
            try {
                RestaurantApplicationRecord application = fetchRestaurantApplication(conn, applicationId);
                validateRestaurantApplicationForApproval(application);

                try (PreparedStatement updateStmt = conn.prepareStatement(updateAppQuery);
                     PreparedStatement insertStmt = conn.prepareStatement(insertRestoQuery)) {
                    updateStmt.setInt(1, admin.getAdminId());
                    updateStmt.setInt(2, applicationId);
                    if (updateStmt.executeUpdate() == 0) {
                        throw new SQLException("Application " + applicationId + " is no longer pending.");
                    }

                    insertStmt.setInt(1, newRestaurantId);
                    insertStmt.setInt(2, applicationId);
                    insertStmt.setString(3, application.restaurantName);
                    insertStmt.setString(4, accountNumber.trim());
                    insertStmt.executeUpdate();
                }

                conn.commit();
                System.out.println("Success: Application " + applicationId + " approved by Admin " + adminId);
                return true;
            } catch (SQLException e) {
                conn.rollback();
                return fail("Restaurant approval failed. " + e.getMessage());
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            e.printStackTrace();
            return fail("Restaurant approval failed. " + e.getMessage());
        }
    }

    public boolean rejectRestaurantApplication(int applicationId, int adminId, String rejectionReason) {
        clearLastState();
        if (isBlank(rejectionReason)) {
            return fail("Restaurant rejection failed. Rejection reason is required.");
        }

        Admin admin = adminDAO.getActiveAdminByIdAndRole(adminId, RESTAURANT_ADMIN_ROLE);
        if (admin == null) {
            return fail("Restaurant rejection failed. Admin " + adminId + " is not an active " + RESTAURANT_ADMIN_ROLE + ".");
        }

        Connection connection = DatabaseConnection.getConnection();
        if (connection == null) {
            return fail(DatabaseConnection.getLastError());
        }

        String updateAppQuery = "UPDATE restaurant_applications SET application_status = 'Rejected', reviewed_by_admin_id = ?, review_date = CURRENT_DATE, rejection_reason = ? WHERE application_id = ? AND application_status = 'Pending'";

        try (Connection conn = connection) {
            RestaurantApplicationRecord application = fetchRestaurantApplication(conn, applicationId);
            validateRestaurantApplicationForRejection(application);

            try (PreparedStatement stmt = conn.prepareStatement(updateAppQuery)) {
                stmt.setInt(1, admin.getAdminId());
                stmt.setString(2, rejectionReason.trim());
                stmt.setInt(3, applicationId);
                int rowsAffected = stmt.executeUpdate();

                if (rowsAffected > 0) {
                    System.out.println("Success: Application " + applicationId + " rejected by Admin " + adminId);
                    return true;
                }
                return fail("Restaurant rejection failed. Application " + applicationId + " is no longer pending.");
            }
        } catch (SQLException e) {
            e.printStackTrace();
            return fail("Restaurant rejection failed. " + e.getMessage());
        }
    }

    public boolean processRiderApproval(int onboardingId, int adminId, int newRiderId, String accountNumber) {
        clearLastState();
        if (isBlank(accountNumber)) {
            return fail("Rider approval failed. Account number is required.");
        }

        Admin admin = adminDAO.getActiveAdminByIdAndRole(adminId, RIDER_ADMIN_ROLE);
        if (admin == null) {
            return fail("Rider approval failed. Admin " + adminId + " is not an active " + RIDER_ADMIN_ROLE + ".");
        }

        Connection connection = DatabaseConnection.getConnection();
        if (connection == null) {
            return fail(DatabaseConnection.getLastError());
        }

        String updateOnboardingQuery = "UPDATE rider_onboarding SET background_check_status = 'Cleared', application_status = 'Approved', processed_by_admin_id = ?, decision_date = CURRENT_DATE WHERE onboarding_id = ? AND application_status = 'Pending'";
        String insertRiderQuery = "INSERT INTO riders (rider_id, onboarding_id, rider_name, account_number, status) VALUES (?, ?, ?, ?, 'Active')";

        try (Connection conn = connection) {
            conn.setAutoCommit(false);
            try {
                RiderApplicationRecord riderApplication = fetchRiderApplication(conn, onboardingId);
                validateRiderApplicationForApproval(riderApplication);

                try (PreparedStatement updateStmt = conn.prepareStatement(updateOnboardingQuery);
                     PreparedStatement insertStmt = conn.prepareStatement(insertRiderQuery)) {
                    updateStmt.setInt(1, admin.getAdminId());
                    updateStmt.setInt(2, onboardingId);
                    if (updateStmt.executeUpdate() == 0) {
                        throw new SQLException("Onboarding application " + onboardingId + " is no longer pending.");
                    }

                    insertStmt.setInt(1, newRiderId);
                    insertStmt.setInt(2, onboardingId);
                    insertStmt.setString(3, riderApplication.applicantName);
                    insertStmt.setString(4, accountNumber.trim());
                    insertStmt.executeUpdate();
                }

                conn.commit();
                System.out.println("Success: Rider onboarding " + onboardingId + " approved by Admin " + adminId);
                return true;
            } catch (SQLException e) {
                conn.rollback();
                return fail("Rider approval failed. " + e.getMessage());
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            e.printStackTrace();
            return fail("Rider approval failed. " + e.getMessage());
        }
    }

    public boolean generateMonthlyPayout(int restaurantId, YearMonth payoutPeriod, double commissionPercent, int adminId) {
        clearLastState();
        if (payoutPeriod == null) {
            return fail("Payout generation failed. A payout period is required.");
        }
        if (commissionPercent <= 0 || commissionPercent > 100) {
            return fail("Payout generation failed. Commission percentage must be greater than 0 and at most 100.");
        }

        Admin admin = adminDAO.getActiveAdminByIdAndRole(adminId, FINANCE_ADMIN_ROLE);
        if (admin == null) {
            return fail("Payout generation failed. Admin " + adminId + " is not an active " + FINANCE_ADMIN_ROLE + ".");
        }

        Connection connection = DatabaseConnection.getConnection();
        if (connection == null) {
            return fail(DatabaseConnection.getLastError());
        }

        String insertPayoutQuery = "INSERT INTO payout_settlement (payment_id, restaurant_id, payout_month, payout_year, gross_sales_amount, commission_percentage, commission_amount, net_payout_amount, processed_by_admin_id, payment_date, transfer_status) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, CURRENT_DATE, 'Completed')";

        try (Connection conn = connection) {
            conn.setAutoCommit(false);
            try {
                String restaurantName = fetchRestaurantName(conn, restaurantId);
                double grossSales = fetchAggregatedGrossSales(conn, restaurantId, payoutPeriod);
                if (grossSales <= 0) {
                    throw new SQLException("No recorded sales were found for restaurant " + restaurantId + " during " + formatPeriod(payoutPeriod) + ". Run sql/upgrade_workflows.sql and add sales rows first.");
                }

                int paymentId = getNextId(conn, "payout_settlement", "payment_id", 600001);
                double commissionAmount = grossSales * (commissionPercent / 100.0);
                double netPayout = grossSales - commissionAmount;

                try (PreparedStatement stmt = conn.prepareStatement(insertPayoutQuery)) {
                    stmt.setInt(1, paymentId);
                    stmt.setInt(2, restaurantId);
                    stmt.setString(3, payoutPeriod.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH));
                    stmt.setInt(4, payoutPeriod.getYear());
                    stmt.setDouble(5, grossSales);
                    stmt.setDouble(6, commissionPercent);
                    stmt.setDouble(7, commissionAmount);
                    stmt.setDouble(8, netPayout);
                    stmt.setInt(9, admin.getAdminId());
                    stmt.executeUpdate();
                }

                conn.commit();
                lastGeneratedPaymentId = paymentId;
                lastAggregatedGrossSales = grossSales;
                System.out.printf("Success: Payout of PHP %.2f for %s (%d) processed by Admin %d.%n", netPayout, restaurantName, restaurantId, adminId);
                return true;
            } catch (SQLException e) {
                conn.rollback();
                System.out.println("Error processing payout.");
                e.printStackTrace();
                return fail("Payout generation failed. " + e.getMessage());
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            e.printStackTrace();
            return fail("Payout generation failed. " + e.getMessage());
        }
    }

    public String getLastError() {
        return lastError;
    }

    public int getLastGeneratedPaymentId() {
        return lastGeneratedPaymentId;
    }

    public double getLastAggregatedGrossSales() {
        return lastAggregatedGrossSales;
    }

    private RestaurantApplicationRecord fetchRestaurantApplication(Connection conn, int applicationId) throws SQLException {
        String query = "SELECT application_id, restaurant_name, owner_name, permit_doc_link, submission_date, application_status FROM restaurant_applications WHERE application_id = ?";
        try (PreparedStatement stmt = conn.prepareStatement(query)) {
            stmt.setInt(1, applicationId);
            ResultSet rs = stmt.executeQuery();
            if (!rs.next()) {
                throw new SQLException("Application " + applicationId + " was not found.");
            }
            return new RestaurantApplicationRecord(
                rs.getInt("application_id"),
                rs.getString("restaurant_name"),
                rs.getString("owner_name"),
                rs.getString("permit_doc_link"),
                rs.getDate("submission_date"),
                rs.getString("application_status")
            );
        }
    }

    private RiderApplicationRecord fetchRiderApplication(Connection conn, int onboardingId) throws SQLException {
        String query = "SELECT onboarding_id, applicant_name, vehicle_plate, license_number, background_check_status, application_status, application_date FROM rider_onboarding WHERE onboarding_id = ?";
        try (PreparedStatement stmt = conn.prepareStatement(query)) {
            stmt.setInt(1, onboardingId);
            ResultSet rs = stmt.executeQuery();
            if (!rs.next()) {
                throw new SQLException("Onboarding application " + onboardingId + " was not found.");
            }
            return new RiderApplicationRecord(
                rs.getInt("onboarding_id"),
                rs.getString("applicant_name"),
                rs.getString("vehicle_plate"),
                rs.getString("license_number"),
                rs.getString("background_check_status"),
                rs.getString("application_status"),
                rs.getDate("application_date")
            );
        }
    }

    private void validateRestaurantApplicationForApproval(RestaurantApplicationRecord application) throws SQLException {
        validatePendingStatus("Application", application.applicationId, application.applicationStatus);
        requireValue(application.restaurantName, "Restaurant approval failed. Restaurant name is missing for application " + application.applicationId + ".");
        requireValue(application.ownerName, "Restaurant approval failed. Owner name is missing for application " + application.applicationId + ".");
        requireValue(application.permitDocLink, "Restaurant approval failed. Permit document is missing for application " + application.applicationId + ".");
        if (application.submissionDate == null) {
            throw new SQLException("Restaurant approval failed. Submission date is missing for application " + application.applicationId + ".");
        }
    }

    private void validateRestaurantApplicationForRejection(RestaurantApplicationRecord application) throws SQLException {
        validatePendingStatus("Application", application.applicationId, application.applicationStatus);
        requireValue(application.restaurantName, "Restaurant rejection failed. Restaurant name is missing for application " + application.applicationId + ".");
        requireValue(application.ownerName, "Restaurant rejection failed. Owner name is missing for application " + application.applicationId + ".");
        if (application.submissionDate == null) {
            throw new SQLException("Restaurant rejection failed. Submission date is missing for application " + application.applicationId + ".");
        }
    }

    private void validateRiderApplicationForApproval(RiderApplicationRecord riderApplication) throws SQLException {
        validatePendingStatus("Onboarding application", riderApplication.onboardingId, riderApplication.applicationStatus);
        requireValue(riderApplication.applicantName, "Rider approval failed. Applicant name is missing for onboarding application " + riderApplication.onboardingId + ".");
        requireValue(riderApplication.vehiclePlate, "Rider approval failed. Vehicle plate is missing for onboarding application " + riderApplication.onboardingId + ".");
        requireValue(riderApplication.licenseNumber, "Rider approval failed. License number is missing for onboarding application " + riderApplication.onboardingId + ".");
        if (riderApplication.applicationDate == null) {
            throw new SQLException("Rider approval failed. Application date is missing for onboarding application " + riderApplication.onboardingId + ".");
        }
    }

    private void validatePendingStatus(String entityLabel, int entityId, String status) throws SQLException {
        if (isBlank(status)) {
            throw new SQLException(entityLabel + " " + entityId + " does not have a valid application status.");
        }
        if (!"Pending".equalsIgnoreCase(status)) {
            throw new SQLException(entityLabel + " " + entityId + " is already marked as " + status + ".");
        }
    }

    private void requireValue(String value, String message) throws SQLException {
        if (isBlank(value)) {
            throw new SQLException(message);
        }
    }

    private String fetchRestaurantName(Connection conn, int restaurantId) throws SQLException {
        String query = "SELECT restaurant_name FROM restaurants WHERE restaurant_id = ?";
        try (PreparedStatement stmt = conn.prepareStatement(query)) {
            stmt.setInt(1, restaurantId);
            ResultSet rs = stmt.executeQuery();
            if (!rs.next()) {
                throw new SQLException("Restaurant " + restaurantId + " was not found in the official restaurants table.");
            }
            return rs.getString("restaurant_name");
        }
    }

    private double fetchAggregatedGrossSales(Connection conn, int restaurantId, YearMonth payoutPeriod) throws SQLException {
        String query = "SELECT COALESCE(SUM(sale_amount), 0) AS gross_sales FROM restaurant_sales WHERE restaurant_id = ? AND YEAR(sale_date) = ? AND MONTH(sale_date) = ?";
        try (PreparedStatement stmt = conn.prepareStatement(query)) {
            stmt.setInt(1, restaurantId);
            stmt.setInt(2, payoutPeriod.getYear());
            stmt.setInt(3, payoutPeriod.getMonthValue());
            ResultSet rs = stmt.executeQuery();
            if (rs.next()) {
                return rs.getDouble("gross_sales");
            }
            return 0;
        }
    }

    private int getNextId(Connection conn, String tableName, String columnName, int firstValue) throws SQLException {
        String query = "SELECT COALESCE(MAX(" + columnName + "), ?) + 1 AS next_id FROM " + tableName;
        try (PreparedStatement stmt = conn.prepareStatement(query)) {
            stmt.setInt(1, firstValue - 1);
            ResultSet rs = stmt.executeQuery();
            if (rs.next()) {
                return rs.getInt("next_id");
            }
            return firstValue;
        }
    }

    private String formatPeriod(YearMonth payoutPeriod) {
        return payoutPeriod.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " " + payoutPeriod.getYear();
    }

    private boolean fail(String message) {
        lastError = (message == null || message.isBlank()) ? "Unknown database error." : message;
        return false;
    }

    private void clearLastState() {
        lastError = null;
        lastGeneratedPaymentId = 0;
        lastAggregatedGrossSales = 0;
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static final class RestaurantApplicationRecord {
        private final int applicationId;
        private final String restaurantName;
        private final String ownerName;
        private final String permitDocLink;
        private final Date submissionDate;
        private final String applicationStatus;

        private RestaurantApplicationRecord(int applicationId, String restaurantName, String ownerName, String permitDocLink, Date submissionDate, String applicationStatus) {
            this.applicationId = applicationId;
            this.restaurantName = restaurantName;
            this.ownerName = ownerName;
            this.permitDocLink = permitDocLink;
            this.submissionDate = submissionDate;
            this.applicationStatus = applicationStatus;
        }
    }

    private static final class RiderApplicationRecord {
        private final int onboardingId;
        private final String applicantName;
        private final String vehiclePlate;
        private final String licenseNumber;
        private final String backgroundCheckStatus;
        private final String applicationStatus;
        private final Date applicationDate;

        private RiderApplicationRecord(int onboardingId, String applicantName, String vehiclePlate, String licenseNumber, String backgroundCheckStatus, String applicationStatus, Date applicationDate) {
            this.onboardingId = onboardingId;
            this.applicantName = applicantName;
            this.vehiclePlate = vehiclePlate;
            this.licenseNumber = licenseNumber;
            this.backgroundCheckStatus = backgroundCheckStatus;
            this.applicationStatus = applicationStatus;
            this.applicationDate = applicationDate;
        }
    }
}
