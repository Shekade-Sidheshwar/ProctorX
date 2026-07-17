import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;

public class SeedSampleExams {
    public static void main(String[] args) throws Exception {
        String url = System.getenv().getOrDefault(
                "PROCTORX_JDBC_URL",
                "jdbc:mysql://localhost:3306/proctorx_db?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true");
        String user = System.getenv().getOrDefault("PROCTORX_DB_USER", "root");
        String password = System.getenv().getOrDefault("PROCTORX_DB_PASSWORD", "");
        String sql = Files.readString(Path.of("database", "seed_sample_exams.sql"));

        try (Connection conn = DriverManager.getConnection(url, user, password);
             Statement stmt = conn.createStatement()) {
            StringBuilder current = new StringBuilder();
            for (String line : sql.split("\\R")) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("--")) {
                    continue;
                }
                current.append(line).append('\n');
                if (trimmed.endsWith(";")) {
                    String statement = current.toString().trim();
                    statement = statement.substring(0, statement.length() - 1).trim();
                    if (!statement.isBlank()) {
                        stmt.execute(statement);
                    }
                    current.setLength(0);
                }
            }
        }

        System.out.println("Seeded Java Fundamentals Exam and Python Fundamentals Exam.");
    }
}
