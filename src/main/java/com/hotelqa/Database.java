package com.hotelqa;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

/** Opens connections and loads the SQL scripts. */
public class Database {
    private final String url;
    private final String user;
    private final String password;

    public Database(String url, String user, String password) {
        this.url = url;
        this.user = user;
        this.password = password;
    }

    /** Reads DB_URL, DB_USER and DB_PASSWORD, with defaults that match docker-compose.yml. */
    public static Database fromEnv() {
        return new Database(
                env("DB_URL", "jdbc:mariadb://localhost:3306/hotel?allowPublicKeyRetrieval=true"),
                env("DB_USER", "hotel"), env("DB_PASSWORD", "hotel"));
    }

    private static String env(String key, String fallback) {
        String value = System.getenv(key);
        return value == null || value.isBlank() ? fallback : value;
    }

    public Connection connect() throws SQLException {
        return DriverManager.getConnection(url, user, password);
    }

    /** Drops and recreates the tables, then adds the sample rooms. */
    public void reset() throws SQLException, IOException {
        try (Connection c = connect(); Statement s = c.createStatement()) {
            for (String file : new String[] {"db/schema.sql", "db/seed.sql"}) {
                for (String sql : Files.readString(Path.of(file)).split(";")) {
                    if (!sql.isBlank()) s.execute(sql);
                }
            }
        }
    }
}
