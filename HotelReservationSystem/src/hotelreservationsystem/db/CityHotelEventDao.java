package hotelreservationsystem.db;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/** Local catalog for city, hotel, and city-level attraction search. */
public class CityHotelEventDao {

    private final DataBase database = new DataBase();

    private static final String[] CITIES = {"Riyadh", "Jeddah"};

    private static final CatalogHotel[] HOTELS = {
        new CatalogHotel("Riyadh", "The Ritz-Carlton, Riyadh",
                "Al Hada Area, Makkah Road",
                "Hotel in Riyadh; its official address is in the Al Hada area.",
                "https://www.ritzcarlton.com/en/hotels/ruhrz-the-ritz-carlton-riyadh/overview/"),
        new CatalogHotel("Riyadh", "Hilton Riyadh Olaya",
                "King Fahd Branch Road, Al Olaya",
                "Hotel on King Fahd Branch Road in Riyadh's Al Olaya district.",
                "https://www.hilton.com/en/hotels/ruhkfhi-hilton-riyadh-olaya/"),
        new CatalogHotel("Jeddah", "The Ritz-Carlton, Jeddah",
                "Al Hamra District, Southern Corniche",
                "Hotel in Jeddah's Al Hamra district on the Southern Corniche.",
                "https://www.ritzcarlton.com/en/hotels/jedrj-the-ritz-carlton-jeddah/overview/"),
        new CatalogHotel("Jeddah", "The Hotel Galleria Jeddah, Curio Collection by Hilton",
                "Prince Mohammed Bin Abdulaziz Street, Al Andalus",
                "Hotel on Prince Mohammed Bin Abdulaziz Street in Jeddah.",
                "https://www.hilton.com/en/hotels/jedgaqq-the-hotel-galleria-jeddah/")
    };

    private static final CatalogAttraction[] ATTRACTIONS = {
        new CatalogAttraction("Riyadh", "Al Masmak Palace", "Historic site",
                "Riyadh", "Historic palace and museum in Riyadh.",
                "https://www.visitsaudi.com/en/riyadh/attractions/al-masmak-palace-in-riyadh"),
        new CatalogAttraction("Riyadh", "The National Museum of Saudi Arabia", "Museum",
                "Riyadh", "Museum documenting Saudi Arabia's heritage.",
                "https://www.visitsaudi.com/en/riyadh/attractions/the-national-museum-of-saudi-arabia"),
        new CatalogAttraction("Jeddah", "Historic Jeddah (Al-Balad)", "Historic district",
                "Historic Jeddah", "Jeddah's historic district and heritage area.",
                "https://www.visitsaudi.com/en/jeddah/attractions/jeddah-al-balad-tour"),
        new CatalogAttraction("Jeddah", "Jeddah Corniche", "Waterfront",
                "Jeddah", "Coastal public area along the Red Sea.",
                "https://www.visitsaudi.com/en/destinations/jeddah/attractions/jeddah-corniche"),
        new CatalogAttraction("Jeddah", "King Fahd's Fountain", "Landmark",
                "Jeddah", "Recognized landmark listed in Visit Saudi's Jeddah city guide.",
                "https://www.visitsaudi.com/content/dam/documents/en-new-jeddah-guide.pdf")
    };

    /** Creates the catalog schema and inserts curated local records once. */
    public void initializeCatalog() throws SQLException {
        Connection connection = database.getCon();
        if (connection == null) {
            throw new SQLException("Could not connect to the application database for city search.");
        }

        try (connection) {
            try (Statement statement = connection.createStatement()) {
                statement.execute("PRAGMA foreign_keys = ON");
            }

            boolean originalAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                try (Statement statement = connection.createStatement()) {
                    statement.execute("CREATE TABLE IF NOT EXISTS cities ("
                            + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                            + "name TEXT NOT NULL COLLATE NOCASE UNIQUE,"
                            + "country TEXT NOT NULL)");
                    statement.execute("CREATE TABLE IF NOT EXISTS hotels ("
                            + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                            + "cityId INTEGER NOT NULL,"
                            + "name TEXT NOT NULL,"
                            + "location TEXT NOT NULL,"
                            + "description TEXT NOT NULL,"
                            + "sourceUrl TEXT NOT NULL,"
                            + "UNIQUE(cityId, name),"
                            + "FOREIGN KEY(cityId) REFERENCES cities(id))");
                    statement.execute("CREATE TABLE IF NOT EXISTS attractions ("
                            + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                            + "cityId INTEGER NOT NULL,"
                            + "name TEXT NOT NULL,"
                            + "category TEXT NOT NULL,"
                            + "location TEXT NOT NULL,"
                            + "description TEXT NOT NULL,"
                            + "sourceUrl TEXT NOT NULL,"
                            + "UNIQUE(cityId, name),"
                            + "FOREIGN KEY(cityId) REFERENCES cities(id))");
                }

                for (String city : CITIES) {
                    try (PreparedStatement insert = connection.prepareStatement(
                            "INSERT OR IGNORE INTO cities(name, country) VALUES (?, 'Saudi Arabia')")) {
                        insert.setString(1, city);
                        insert.executeUpdate();
                    }
                }
                for (CatalogHotel hotel : HOTELS) {
                    long cityId = cityId(connection, hotel.cityName());
                    try (PreparedStatement insert = connection.prepareStatement(
                            "INSERT OR IGNORE INTO hotels(cityId, name, location, description, sourceUrl) "
                            + "VALUES (?, ?, ?, ?, ?)")) {
                        insert.setLong(1, cityId);
                        insert.setString(2, hotel.name());
                        insert.setString(3, hotel.location());
                        insert.setString(4, hotel.description());
                        insert.setString(5, hotel.sourceUrl());
                        insert.executeUpdate();
                    }
                }
                for (CatalogAttraction attraction : ATTRACTIONS) {
                    long cityId = cityId(connection, attraction.cityName());
                    try (PreparedStatement insert = connection.prepareStatement(
                            "INSERT OR IGNORE INTO attractions(cityId, name, category, location, description, sourceUrl) "
                            + "VALUES (?, ?, ?, ?, ?, ?)")) {
                        insert.setLong(1, cityId);
                        insert.setString(2, attraction.name());
                        insert.setString(3, attraction.category());
                        insert.setString(4, attraction.location());
                        insert.setString(5, attraction.description());
                        insert.setString(6, attraction.sourceUrl());
                        insert.executeUpdate();
                    }
                }
                connection.commit();
            } catch (SQLException ex) {
                connection.rollback();
                throw ex;
            } finally {
                connection.setAutoCommit(originalAutoCommit);
            }
        }
    }

    public List<City> searchCities(String query) throws SQLException {
        String sql = "SELECT id, name, country FROM cities WHERE lower(name) LIKE lower(?) ORDER BY name";
        List<City> results = new ArrayList<>();
        try (Connection connection = openConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, "%" + normalizeQuery(query) + "%");
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    results.add(new City(rows.getLong("id"), rows.getString("name"), rows.getString("country")));
                }
            }
        }
        return results;
    }

    public List<Hotel> searchHotels(long cityId, String query) throws SQLException {
        String sql = "SELECT id, name, location, description FROM hotels "
                + "WHERE cityId = ? AND (lower(name) LIKE lower(?) OR lower(location) LIKE lower(?)) ORDER BY name";
        List<Hotel> results = new ArrayList<>();
        String pattern = "%" + normalizeQuery(query) + "%";
        try (Connection connection = openConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, cityId);
            statement.setString(2, pattern);
            statement.setString(3, pattern);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    results.add(new Hotel(rows.getLong("id"), rows.getString("name"),
                            rows.getString("location"), rows.getString("description")));
                }
            }
        }
        return results;
    }

    public List<Attraction> findAttractionsByCity(long cityId) throws SQLException {
        String sql = "SELECT id, name, category, location, description FROM attractions "
                + "WHERE cityId = ? ORDER BY category, name";
        List<Attraction> results = new ArrayList<>();
        try (Connection connection = openConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, cityId);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    results.add(new Attraction(rows.getLong("id"), rows.getString("name"),
                            rows.getString("category"), rows.getString("location"), rows.getString("description")));
                }
            }
        }
        return results;
    }

    private Connection openConnection() throws SQLException {
        Connection connection = database.getCon();
        if (connection == null) {
            throw new SQLException("Could not connect to the application database for city search.");
        }
        return connection;
    }

    private static long cityId(Connection connection, String cityName) throws SQLException {
        try (PreparedStatement query = connection.prepareStatement("SELECT id FROM cities WHERE name = ?")) {
            query.setString(1, cityName);
            try (ResultSet result = query.executeQuery()) {
                if (!result.next()) {
                    throw new SQLException("City catalog initialization failed for " + cityName + ".");
                }
                return result.getLong(1);
            }
        }
    }

    private static String normalizeQuery(String query) {
        return query == null ? "" : query.trim();
    }

    public record City(long id, String name, String country) {
        @Override
        public String toString() {
            return name + ", " + country;
        }
    }

    public record Hotel(long id, String name, String location, String description) {
        @Override
        public String toString() {
            return name;
        }
    }

    public record Attraction(long id, String name, String category, String location, String description) {
        @Override
        public String toString() {
            return name + "  •  " + category;
        }
    }

    private record CatalogHotel(String cityName, String name, String location,
            String description, String sourceUrl) { }

    private record CatalogAttraction(String cityName, String name, String category,
            String location, String description, String sourceUrl) { }
}
