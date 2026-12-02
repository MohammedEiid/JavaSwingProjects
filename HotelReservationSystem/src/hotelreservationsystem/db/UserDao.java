package hotelreservationsystem.db;

import hotelreservationsystem.models.User;
import hotelreservationsystem.security.PasswordHasher;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Data access for user profiles and credential authentication. */
public class UserDao {

    private static final Logger LOGGER = Logger.getLogger(UserDao.class.getName());
    private static final String LEGACY_SCHEME = "LEGACY";
    private static final String HASH_SCHEME = "PBKDF2_SHA256_V1";

    private final DataBase database = new DataBase();

    private static final String CREATE_TABLE = "CREATE TABLE IF NOT EXISTS users ("
            + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
            + "userName TEXT NOT NULL UNIQUE,"
            + "password TEXT NOT NULL,"
            + "fullName TEXT NOT NULL DEFAULT '',"
            + "isAdmin INTEGER NOT NULL DEFAULT 0,"
            + "passwordScheme TEXT NOT NULL DEFAULT 'LEGACY')";

    /** Creates the user table and adds the credential marker to old databases. */
    public void createTable() throws SQLException {
        try (Connection connection = database.getCon();
                Statement statement = connection.createStatement()) {
            statement.execute(CREATE_TABLE);

            boolean hasPasswordScheme = false;
            try (ResultSet columns = statement.executeQuery("PRAGMA table_info(users)")) {
                while (columns.next()) {
                    if ("passwordScheme".equalsIgnoreCase(columns.getString("name"))) {
                        hasPasswordScheme = true;
                        break;
                    }
                }
            }
            if (!hasPasswordScheme) {
                statement.execute("ALTER TABLE users ADD COLUMN passwordScheme TEXT NOT NULL DEFAULT 'LEGACY'");
            }
        }
    }

    public int countAll() {
        try (Connection connection = database.getCon();
                PreparedStatement statement = connection.prepareStatement("SELECT COUNT(*) FROM users");
                ResultSet result = statement.executeQuery()) {
            return result.next() ? result.getInt(1) : 0;
        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE, "Unable to count users", ex);
            return 0;
        }
    }

    /** Returns profile data only; credential fields are never exposed on User. */
    public User findByUserName(String userName) {
        String sql = "SELECT id, userName, fullName, isAdmin FROM users WHERE userName = ?";
        try (Connection connection = database.getCon();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, userName);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? readProfile(result) : null;
            }
        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE, "Unable to find user by username", ex);
            return null;
        }
    }

    /** Hashes and stores a newly created account password. */
    public boolean save(User user, char[] password) {
        if (user == null || user.getUserName() == null || password == null || password.length == 0) {
            return false;
        }

        String encoded = PasswordHasher.hash(password);
        String sql = "INSERT INTO users(userName, password, passwordScheme, fullName, isAdmin) VALUES (?, ?, ?, ?, ?)";
        try (Connection connection = database.getCon();
                PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, user.getUserName());
            statement.setString(2, encoded);
            statement.setString(3, HASH_SCHEME);
            statement.setString(4, user.getFullName() == null ? "" : user.getFullName());
            statement.setInt(5, Boolean.TRUE.equals(user.getIsAdmin()) ? 1 : 0);
            if (statement.executeUpdate() != 1) {
                return false;
            }
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (keys.next()) {
                    user.setId(keys.getLong(1));
                }
            }
            return true;
        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE, "Unable to create user", ex);
            return false;
        }
    }

    /**
     * Authenticates a user and upgrades a legacy plain-text credential only after
     * it has been verified. Unsupported hash markers never use legacy comparison.
     */
    public User authenticate(String userName, char[] password) {
        if (userName == null || userName.isBlank() || password == null || password.length == 0) {
            return null;
        }

        String sql = "SELECT id, userName, password, passwordScheme, fullName, isAdmin "
                + "FROM users WHERE userName = ?";
        try (Connection connection = database.getCon()) {
            connection.setAutoCommit(false);
            try {
                long id;
                String storedPassword;
                String scheme;
                User profile;
                try (PreparedStatement statement = connection.prepareStatement(sql)) {
                    statement.setString(1, userName);
                    try (ResultSet result = statement.executeQuery()) {
                        if (!result.next()) {
                            connection.rollback();
                            return null;
                        }
                        id = result.getLong("id");
                        storedPassword = result.getString("password");
                        scheme = result.getString("passwordScheme");
                        profile = readProfile(result);
                    }
                }

                if (HASH_SCHEME.equals(scheme)) {
                    if (!PasswordHasher.verify(password, storedPassword)) {
                        connection.rollback();
                        return null;
                    }
                    if (PasswordHasher.needsRehash(storedPassword)) {
                        String replacement = PasswordHasher.hash(password);
                        if (!replacePassword(connection, id, storedPassword, scheme, replacement)) {
                            connection.rollback();
                            return null;
                        }
                    }
                } else if (LEGACY_SCHEME.equals(scheme)) {
                    if (!PasswordHasher.verifyLegacy(password, storedPassword)) {
                        connection.rollback();
                        return null;
                    }
                    String replacement = PasswordHasher.hash(password);
                    if (!replacePassword(connection, id, storedPassword, scheme, replacement)) {
                        connection.rollback();
                        return null;
                    }
                } else {
                    connection.rollback();
                    return null;
                }

                connection.commit();
                return profile;
            } catch (SQLException | RuntimeException ex) {
                connection.rollback();
                throw ex;
            }
        } catch (SQLException | RuntimeException ex) {
            LOGGER.log(Level.SEVERE, "Unable to authenticate user", ex);
            return null;
        }
    }

    private boolean replacePassword(Connection connection, long id, String oldPassword,
            String oldScheme, String replacement) throws SQLException {
        String sql = "UPDATE users SET password = ?, passwordScheme = ? "
                + "WHERE id = ? AND password = ? AND passwordScheme = ?";
        try (PreparedStatement update = connection.prepareStatement(sql)) {
            update.setString(1, replacement);
            update.setString(2, HASH_SCHEME);
            update.setLong(3, id);
            update.setString(4, oldPassword);
            update.setString(5, oldScheme);
            return update.executeUpdate() == 1;
        }
    }

    public User findById(Long id) {
        if (id == null) {
            return null;
        }
        String sql = "SELECT id, userName, fullName, isAdmin FROM users WHERE id = ?";
        try (Connection connection = database.getCon();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? readProfile(result) : null;
            }
        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE, "Unable to find user by id", ex);
            return null;
        }
    }

    public List<User> findAll() {
        List<User> users = new ArrayList<>();
        String sql = "SELECT id, userName, fullName, isAdmin FROM users ORDER BY id";
        try (Connection connection = database.getCon();
                PreparedStatement statement = connection.prepareStatement(sql);
                ResultSet results = statement.executeQuery()) {
            while (results.next()) {
                users.add(readProfile(results));
            }
        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE, "Unable to list users", ex);
        }
        return users;
    }

    /** Updates profile information while preserving the stored password verifier. */
    public boolean update(User user) {
        if (user == null || user.getId() == null || user.getUserName() == null) {
            return false;
        }
        String sql = "UPDATE users SET userName = ?, fullName = ?, isAdmin = ? WHERE id = ?";
        try (Connection connection = database.getCon();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, user.getUserName());
            statement.setString(2, user.getFullName() == null ? "" : user.getFullName());
            statement.setInt(3, Boolean.TRUE.equals(user.getIsAdmin()) ? 1 : 0);
            statement.setLong(4, user.getId());
            return statement.executeUpdate() == 1;
        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE, "Unable to update user profile", ex);
            return false;
        }
    }

    /** Updates profile fields and changes the password only when a new one is supplied. */
    public boolean update(User user, char[] newPassword) {
        if (newPassword == null || newPassword.length == 0) {
            return update(user);
        }
        if (user == null || user.getId() == null || user.getUserName() == null) {
            return false;
        }

        String encoded = PasswordHasher.hash(newPassword);
        String sql = "UPDATE users SET userName = ?, fullName = ?, isAdmin = ?, password = ?, passwordScheme = ? "
                + "WHERE id = ?";
        try (Connection connection = database.getCon();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, user.getUserName());
            statement.setString(2, user.getFullName() == null ? "" : user.getFullName());
            statement.setInt(3, Boolean.TRUE.equals(user.getIsAdmin()) ? 1 : 0);
            statement.setString(4, encoded);
            statement.setString(5, HASH_SCHEME);
            statement.setLong(6, user.getId());
            return statement.executeUpdate() == 1;
        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE, "Unable to update user", ex);
            return false;
        }
    }

    private static User readProfile(ResultSet result) throws SQLException {
        User user = new User();
        user.setId(result.getLong("id"));
        user.setUserName(result.getString("userName"));
        user.setFullName(result.getString("fullName"));
        user.setIsAdmin(result.getInt("isAdmin") == 1);
        return user;
    }
}
