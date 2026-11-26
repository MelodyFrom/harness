import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.util.*;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.support.EncodedResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import tools.jackson.databind.ObjectMapper;

/** Fresh installation only. Never deletes or overwrites an existing table. */
class DatabaseInit {
    static String env(String name, String fallback) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? fallback : value;
    }
    public static void main(String[] args) throws Exception {
        String host = env("HARNESS_DB_HOST", "localhost");
        String port = env("HARNESS_DB_PORT", "3306");
        String database = env("HARNESS_DB_NAME", "harness");
        String user = env("HARNESS_DB_USER", "root");
        String password = System.getenv("HARNESS_DB_PASSWORD");
        if (!database.matches("[A-Za-z0-9_]+") || !port.matches("[0-9]+") || !host.matches("[A-Za-z0-9._-]+")) {
            throw new IllegalArgumentException("Invalid database host, port or name");
        }
        if (password == null) {
            if (System.console() == null) throw new IllegalStateException("Set HARNESS_DB_PASSWORD (empty string is allowed)");
            password = new String(System.console().readPassword("MySQL password: "));
        }
        String url = "jdbc:mysql://" + host + ":" + port + "/?useSSL=false&serverTimezone=Asia/Shanghai&characterEncoding=utf8";
        try (Connection connection = DriverManager.getConnection(url, user, password)) {
            try (PreparedStatement statement = connection.prepareStatement("SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA=?")) {
                statement.setString(1, database);
                try (ResultSet result = statement.executeQuery()) {
                    result.next();
                    if (result.getInt(1) != 0) throw new IllegalStateException("Refusing initialization: database " + database + " already contains tables. No changes made.");
                }
            }
            try (Statement statement = connection.createStatement()) {
                statement.executeUpdate("CREATE DATABASE IF NOT EXISTS `" + database + "` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci");
            }
            connection.setCatalog(database);
            for (String file : List.of("01-schema.sql", "02-seed.sql", "03-history.sql")) {
                ScriptUtils.executeSqlScript(connection, new EncodedResource(new FileSystemResource("docs/database/" + file), StandardCharsets.UTF_8));
                System.out.println("Imported " + file);
            }
            ObjectMapper mapper = new ObjectMapper();
            var counts = mapper.readTree(Files.readString(Path.of("docs/database/counts.json")));
            int total = 0;
            for (var tableEntry : counts.properties()) {
                String table = tableEntry.getKey();
                String order = switch (table) {
                    case "agent_skill" -> "agent_id,skill_id";
                    case "agent_tool" -> "agent_id,tool_id";
                    case "conversation_message" -> "session_id,sequence_no";
                    case "conversation_model_call" -> "session_id,turn_no";
                    default -> "id";
                };
                var expected = mapper.readTree(Files.readString(Path.of("docs/database/records/" + table + ".json")));
                int index = 0;
                try (Statement statement = connection.createStatement(); ResultSet result = statement.executeQuery("SELECT * FROM `" + table + "` ORDER BY " + order)) {
                    while (result.next()) {
                        if (index >= expected.size()) throw new IllegalStateException("Extra row in " + table);
                        for (var field : expected.get(index).properties()) {
                            Object value = result.getObject(field.getKey());
                            String actual = value instanceof Boolean ? ((Boolean) value ? "1" : "0") : result.getString(field.getKey());
                            String wanted = field.getValue().isNull() ? null : field.getValue().asString();
                            if (!Objects.equals(actual, wanted)) throw new IllegalStateException("Snapshot mismatch: " + table + " row " + index + " column " + field.getKey());
                        }
                        index++;
                    }
                }
                if (index != tableEntry.getValue().asInt() || index != expected.size()) throw new IllegalStateException("Row count mismatch: " + table);
                total += index;
                System.out.println("Verified " + table + ": " + index + " records, all fields match snapshot");
            }
            System.out.println("Initialization complete: " + database + ", 10 tables, " + total + " records. Customer service Agent id=2, tenantId=1. Replace credential placeholders before live calls.");
        }
    }
}
