package hotelreservationsystem.db;

import hotelreservationsystem.models.Room;
import hotelreservationsystem.models.RoomCategory;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class RoomDao {

    // no more shared ps / rs / sql fields: every method uses its own local variables
    private final DataBase db = new DataBase();

    private static final Logger LOG = Logger.getLogger(RoomDao.class.getName());

    private static final String CREATE_TABLE
            = "create table if not exists rooms ("
            + " id integer primary key autoincrement,"
            + " roomNumber text not null unique,"
            + " category text not null,"
            + " pricePerNight real not null,"
            + " active integer not null default 1)";

    // one place that turns a database row into a Room (it was copied 2 times before)
    private Room map(ResultSet rs) throws SQLException {
        Room room = new Room();
        room.setId(rs.getLong("id"));
        room.setRoomNumber(rs.getString("roomNumber"));
        room.setCategory(RoomCategory.valueOf(rs.getString("category")));
        room.setPricePerNight(rs.getDouble("pricePerNight"));
        room.setActive(rs.getInt("active") == 1);
        return room;
    }

    public void createTable() throws SQLException {
        Connection connection = db.getCon();
        if (connection == null) {
            throw new SQLException("Could not open the SQLite database connection for the rooms table.");
        }

        try (Connection managedConnection = connection;
                Statement statement = managedConnection.createStatement()) {
            statement.execute(CREATE_TABLE);
        }
    }

    // how many rows are in the table
    public int countAll() {
        int count = 0;
        try (Connection con = db.getCon();
                PreparedStatement ps = con.prepareStatement("select count(*) from rooms");
                ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                count = rs.getInt(1);
            }
        } catch (SQLException ex) {
            LOG.log(Level.SEVERE, null, ex);
        }
        return count;
    }

    public void save(Room e) {
        String sql = "insert into rooms (roomNumber, category, pricePerNight, active) values (?, ?, ?, ?)";
        try (Connection con = db.getCon();
                PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, e.getRoomNumber());
            ps.setString(2, e.getCategory().name());
            ps.setDouble(3, e.getPricePerNight());
            ps.setInt(4, e.getActive() == null || e.getActive() ? 1 : 0);
            ps.executeUpdate();

            // put the new id on the object, it is needed for the next step (for example the payment)
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    e.setId(rs.getLong(1));
                }
            }
        } catch (SQLException ex) {
            LOG.log(Level.SEVERE, null, ex);
        }
    }

    public Room findById(Long id) {
        Room room = null;
        try (Connection con = db.getCon();
                PreparedStatement ps = con.prepareStatement("select * from rooms where id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    room = map(rs);
                }
            }
        } catch (SQLException ex) {
            LOG.log(Level.SEVERE, null, ex);
        }
        return room;
    }

    public List<Room> findAll() {
        List<Room> rooms = new ArrayList<>();
        try (Connection con = db.getCon();
                PreparedStatement ps = con.prepareStatement("select * from rooms order by id");
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                rooms.add(map(rs));
            }
        } catch (SQLException ex) {
            LOG.log(Level.SEVERE, null, ex);
        }
        return rooms;
    }

    /** Returns active rooms with no overlapping, non-cancelled reservation. */
    public List<Room> findAvailable(LocalDate checkIn, LocalDate checkOut, String category) {
        List<Room> rooms = new ArrayList<>();
        if (checkIn == null || checkOut == null || !checkOut.isAfter(checkIn)) {
            return rooms;
        }
        String sql = "SELECT r.* FROM rooms r WHERE r.active = 1 "
                + "AND (? IS NULL OR r.category = ?) "
                + "AND NOT EXISTS (SELECT 1 FROM reservations b WHERE b.roomId = r.id "
                + "AND b.status <> 'CANCELLED' AND b.checkIn < ? AND b.checkOut > ?) ORDER BY r.id";
        try (Connection con = db.getCon(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, category);
            ps.setString(2, category);
            ps.setString(3, checkOut.toString());
            ps.setString(4, checkIn.toString());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    rooms.add(map(rs));
                }
            }
        } catch (SQLException ex) {
            LOG.log(Level.SEVERE, "Unable to find available rooms", ex);
        }
        return rooms;
    }

    public void update(Room e) {
        String sql = "update rooms set roomNumber = ?, category = ?, pricePerNight = ?, active = ? where id = ?";
        try (Connection con = db.getCon(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, e.getRoomNumber());
            ps.setString(2, e.getCategory().name());
            ps.setDouble(3, e.getPricePerNight());
            ps.setInt(4, e.getActive() == null || e.getActive() ? 1 : 0);
            ps.setLong(5, e.getId());
            ps.executeUpdate();
        } catch (SQLException ex) {
            LOG.log(Level.SEVERE, null, ex);
        }
    }

}
