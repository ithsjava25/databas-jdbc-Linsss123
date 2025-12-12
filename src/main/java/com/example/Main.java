package com.example;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Arrays;

public class Main {

    static void main(String[] args) {
        if (isDevMode(args)) {
            DevDatabaseInitializer.start();
        }
        new Main().run();
    }

    public void run() {
        // Resolve DB settings with precedence: System properties -> Environment variables
        String jdbcUrl = resolveConfig("APP_JDBC_URL", "APP_JDBC_URL");
        String dbUser = resolveConfig("APP_DB_USER", "APP_DB_USER");
        String dbPass = resolveConfig("APP_DB_PASS", "APP_DB_PASS");

        if (jdbcUrl == null || dbUser == null || dbPass == null) {
            throw new IllegalStateException(
                    "Missing DB configuration. Provide APP_JDBC_URL, APP_DB_USER, APP_DB_PASS " +
                            "as system properties (-Dkey=value) or environment variables.");
        }

        PrintWriter out = new PrintWriter(System.out, true);
        try (BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
             Connection connection = DriverManager.getConnection(jdbcUrl, dbUser, dbPass)) {

            // Login
            out.print("Username:");
            out.flush();
            String username = readLineOrEmpty(in);

            out.print("Password:");
            out.flush();
            String password = readLineOrEmpty(in);

            boolean authenticated = authenticate(connection, username, password);

            if (!authenticated) {
                out.println("Invalid username or password");
                // Allow exit via option 0
                out.println("0) Exit");
                String choice = readLineOrEmpty(in);
                if ("0".equals(choice.trim())) {
                    return;
                }
                return;
            }

            // Main menu loop
            while (true) {
                printMenu(out);

                String choice = readLineOrEmpty(in).trim();
                switch (choice) {
                    case "1" -> listMoonMissions(connection, out);
                    case "2" -> getMoonMissionById(connection, in, out);
                    case "3" -> countMoonMissionsByYear(connection, in, out);
                    case "4" -> createAccount(connection, in, out);
                    case "5" -> updateAccountPassword(connection, in, out);
                    case "6" -> deleteAccount(connection, in, out);
                    case "0" -> {
                        return;
                    }
                    default -> out.println("Invalid choice");
                }
            }

        } catch (SQLException e) {
            throw new RuntimeException(e);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
        // ... existing code ...
    }

    private static String readLineOrEmpty(BufferedReader in) throws IOException {
        String line = in.readLine();
        return line == null ? "" : line;
    }

    private static void printMenu(PrintWriter out) {
        out.println("1) List moon missions");
        out.println("2) Get a moon mission by mission_id");
        out.println("3) Count missions for a given year");
        out.println("4) Create an account");
        out.println("5) Update an account password");
        out.println("6) Delete an account");
        out.println("0) Exit");
        out.print("> ");
        out.flush();
    }

    private static boolean authenticate(Connection connection, String username, String password) throws SQLException {
        String sql = "SELECT user_id FROM account WHERE name = ? AND password = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, username);
            ps.setString(2, password);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private static void listMoonMissions(Connection connection, PrintWriter out) throws SQLException {
        String sql = "SELECT spacecraft FROM moon_mission ORDER BY mission_id";
        try (PreparedStatement ps = connection.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                out.println(rs.getString("spacecraft"));
            }
        }
    }

    private static void getMoonMissionById(Connection connection, BufferedReader in, PrintWriter out)
            throws IOException, SQLException {
        out.print("Mission id:");
        out.flush();
        long missionId = parseLongOrMinusOne(readLineOrEmpty(in));

        String sql = """
                SELECT mission_id, spacecraft, launch_date, carrier_rocket, operator, mission_type, outcome
                FROM moon_mission
                WHERE mission_id = ?
                """;
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, missionId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    out.println("Mission not found (id=" + missionId + ")");
                    return;
                }
                out.println("Mission id: " + rs.getLong("mission_id"));
                out.println("Spacecraft: " + rs.getString("spacecraft"));
                out.println("Launch date: " + rs.getDate("launch_date"));
                out.println("Carrier rocket: " + rs.getString("carrier_rocket"));
                out.println("Operator: " + rs.getString("operator"));
                out.println("Mission type: " + rs.getString("mission_type"));
                out.println("Outcome: " + rs.getString("outcome"));
            }
        }
    }

    private static void countMoonMissionsByYear(Connection connection, BufferedReader in, PrintWriter out)
            throws IOException, SQLException {
        out.print("Year:");
        out.flush();
        int year = parseIntOrMinusOne(readLineOrEmpty(in));

        String sql = "SELECT COUNT(*) AS c FROM moon_mission WHERE YEAR(launch_date) = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, year);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                int count = rs.getInt("c");
                out.println("Missions in " + year + ": " + count);
            }
        }
    }

    private static void createAccount(Connection connection, BufferedReader in, PrintWriter out)
            throws IOException, SQLException {
        out.print("First name:");
        out.flush();
        String first = readLineOrEmpty(in).trim();

        out.print("Last name:");
        out.flush();
        String last = readLineOrEmpty(in).trim();

        out.print("SSN:");
        out.flush();
        String ssn = readLineOrEmpty(in).trim();

        out.print("Password:");
        out.flush();
        String password = readLineOrEmpty(in);

        String sql = "INSERT INTO account(password, first_name, last_name, ssn) VALUES (?,?,?,?)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, password);
            ps.setString(2, first);
            ps.setString(3, last);
            ps.setString(4, ssn);
            ps.executeUpdate();
        }

        out.println("Account created");
    }

    private static void updateAccountPassword(Connection connection, BufferedReader in, PrintWriter out)
            throws IOException, SQLException {
        out.print("User id:");
        out.flush();
        long userId = parseLongOrMinusOne(readLineOrEmpty(in));

        out.print("New password:");
        out.flush();
        String newPassword = readLineOrEmpty(in);

        String sql = "UPDATE account SET password = ? WHERE user_id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, newPassword);
            ps.setLong(2, userId);
            ps.executeUpdate();
        }

        out.println("Password updated");
    }

    private static void deleteAccount(Connection connection, BufferedReader in, PrintWriter out)
            throws IOException, SQLException {
        out.print("User id:");
        out.flush();
        long userId = parseLongOrMinusOne(readLineOrEmpty(in));

        String sql = "DELETE FROM account WHERE user_id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, userId);
            ps.executeUpdate();
        }

        out.println("Account deleted");
    }

    private static long parseLongOrMinusOne(String s) {
        try {
            return Long.parseLong(s.trim());
        } catch (Exception e) {
            return -1L;
        }
    }

    private static int parseIntOrMinusOne(String s) {
        try {
            return Integer.parseInt(s.trim());
        } catch (Exception e) {
            return -1;
        }
    }

    /**
     * Determines if the application is running in development mode based on system properties,
     * environment variables, or command-line arguments.
     *
     * @param args an array of command-line arguments
     * @return {@code true} if the application is in development mode; {@code false} otherwise
     */
    private static boolean isDevMode(String[] args) {
        if (Boolean.getBoolean("devMode"))  //Add VM option -DdevMode=true
            return true;
        if ("true".equalsIgnoreCase(System.getenv("DEV_MODE")))  //Environment variable DEV_MODE=true
            return true;
        return Arrays.asList(args).contains("--dev"); //Argument --dev
    }

    /**
     * Reads configuration with precedence: Java system property first, then environment variable.
     * Returns trimmed value or null if neither source provides a non-empty value.
     */
    private static String resolveConfig(String propertyKey, String envKey) {
        String v = System.getProperty(propertyKey);
        if (v == null || v.trim().isEmpty()) {
            v = System.getenv(envKey);
        }
        return (v == null || v.trim().isEmpty()) ? null : v.trim();
    }
}
