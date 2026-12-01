package hotelreservationsystem.db;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/** Resolves and opens the application's SQLite database. */
public class DataBase {

    /** Optional absolute or application-relative override for deployments and tests. */
    public static final String DATABASE_PATH_PROPERTY = "hotelreservation.db.path";
    private static final String DATABASE_FILE_NAME = "hotelreservation.db";

    private final Path databasePath;

    public DataBase() {
        this(resolveDatabasePath());
    }

    DataBase(Path databasePath) {
        if (databasePath == null) {
            throw new IllegalArgumentException("Database path must not be null");
        }
        this.databasePath = databasePath.toAbsolutePath().normalize();
    }

    /** Returns the single absolute path used by this instance. */
    public Path getDatabasePath() {
        return databasePath;
    }

    /** Opens a new connection. The caller owns and must close it. */
    public Connection getCon() throws SQLException {
        Path parent = databasePath.getParent();
        try {
            if (parent != null) {
                Files.createDirectories(parent);
            }
        } catch (IOException | SecurityException ex) {
            throw new SQLException("Unable to prepare SQLite database directory: " + parent, ex);
        }
        return DriverManager.getConnection("jdbc:sqlite:" + databasePath);
    }

    private static Path resolveDatabasePath() {
        String configuredPath = System.getProperty(DATABASE_PATH_PROPERTY);
        if (configuredPath != null && !configuredPath.isBlank()) {
            Path configured = Paths.get(configuredPath);
            if (!configured.isAbsolute()) {
                configured = getApplicationLocation().resolve(configured);
            }
            return configured.toAbsolutePath().normalize();
        }

        Path applicationLocation = getApplicationLocation();
        Path projectRoot = findProjectRoot(applicationLocation);
        for (Path directory = applicationLocation; directory != null; directory = directory.getParent()) {
            Path candidate = directory.resolve(DATABASE_FILE_NAME);
            if (Files.isRegularFile(candidate)) {
                return candidate.toAbsolutePath().normalize();
            }
            if (directory.equals(projectRoot)) {
                break;
            }
        }

        return projectRoot.resolve(DATABASE_FILE_NAME).toAbsolutePath().normalize();
    }

    private static Path getApplicationLocation() {
        try {
            Path location = Paths.get(DataBase.class.getProtectionDomain()
                    .getCodeSource().getLocation().toURI()).toAbsolutePath().normalize();
            return Files.isDirectory(location) ? location : location.getParent();
        } catch (URISyntaxException | SecurityException | NullPointerException ex) {
            return Paths.get(System.getProperty("user.home"), ".hotelreservationsystem");
        }
    }

    private static Path findProjectRoot(Path applicationLocation) {
        for (Path directory = applicationLocation; directory != null; directory = directory.getParent()) {
            if (Files.isRegularFile(directory.resolve("build.xml"))
                    || (Files.isDirectory(directory.resolve("src"))
                    && Files.isDirectory(directory.resolve("nbproject")))) {
                return directory;
            }
        }
        return applicationLocation == null
                ? Paths.get(System.getProperty("user.home"), ".hotelreservationsystem")
                : applicationLocation;
    }
}
