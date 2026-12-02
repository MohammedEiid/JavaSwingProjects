package hotelreservationsystem.db;

import hotelreservationsystem.models.Reservation;
import hotelreservationsystem.models.ReservationStatus;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ReservationDao {

    // no more shared ps / rs / sql fields: every method uses its own local variables
    private final DataBase db = new DataBase();

    private static final Logger LOG = Logger.getLogger(ReservationDao.class.getName());

    private static final String CREATE_TABLE
            = "create table if not exists reservations ("
            + " id integer primary key autoincrement,"
            + " userId integer not null,"
            + " roomId integer not null,"
            + " checkIn text not null,"
            + " checkOut text not null,"
            + " totalPrice real not null,"
            + " status text not null,"
            + " createdAt text not null)";

    // one place that turns a database row into a Reservation (it was copied 3 times before)
    private Reservation map(ResultSet rs) throws SQLException {
        Reservation reservation = new Reservation();
        reservation.setId(rs.getLong("id"));
        reservation.setUserId(rs.getLong("userId"));
        reservation.setRoomId(rs.getLong("roomId"));
        reservation.setCheckIn(LocalDate.parse(rs.getString("checkIn")));
        reservation.setCheckOut(LocalDate.parse(rs.getString("checkOut")));
        reservation.setTotalPrice(rs.getDouble("totalPrice"));
        reservation.setStatus(ReservationStatus.valueOf(rs.getString("status")));
        reservation.setCreatedAt(LocalDateTime.parse(rs.getString("createdAt")));
        return reservation;
    }

    public void createTable() throws SQLException {
        Connection connection = db.getCon();
        if (connection == null) {
            throw new SQLException("Could not open the SQLite database connection for the reservations table.");
        }

        try (Connection managedConnection = connection;
                Statement statement = managedConnection.createStatement()) {
            statement.execute(CREATE_TABLE);
        }
    }

    public int countAll() {
        int count = 0;
        try (Connection con = db.getCon();
                PreparedStatement ps = con.prepareStatement("select count(*) from reservations");
                ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                count = rs.getInt(1);
            }
        } catch (SQLException ex) {
            LOG.log(Level.SEVERE, null, ex);
        }
        return count;
    }

    public int countByUserId(Long userId) {
        int count = 0;
        try (Connection con = db.getCon();
                PreparedStatement ps = con.prepareStatement("select count(*) from reservations where userId = ?")) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    count = rs.getInt(1);
                }
            }
        } catch (SQLException ex) {
            LOG.log(Level.SEVERE, null, ex);
        }
        return count;
    }

    public void save(Reservation e) {
        String sql = "insert into reservations (userId, roomId, checkIn, checkOut, totalPrice, status, createdAt) values (?, ?, ?, ?, ?, ?, ?)";
        try (Connection con = db.getCon();
                PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, e.getUserId());
            ps.setLong(2, e.getRoomId());
            ps.setString(3, e.getCheckIn().toString());
            ps.setString(4, e.getCheckOut().toString());
            ps.setDouble(5, e.getTotalPrice());
            ps.setString(6, e.getStatus() == null ? ReservationStatus.BOOKED.name() : e.getStatus().name());
            ps.setString(7, (e.getCreatedAt() == null ? LocalDateTime.now() : e.getCreatedAt()).toString());
            ps.executeUpdate();

            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    e.setId(rs.getLong(1));
                }
            }
        } catch (SQLException ex) {
            LOG.log(Level.SEVERE, null, ex);
        }
    }

    /** Atomically inserts a reservation only if no active booking overlaps. */
    public boolean saveIfAvailable(Reservation reservation) {
        if (reservation == null || reservation.getUserId() == null || reservation.getRoomId() == null
                || reservation.getCheckIn() == null || reservation.getCheckOut() == null
                || !reservation.getCheckOut().isAfter(reservation.getCheckIn())) {
            return false;
        }
        String sql = "INSERT INTO reservations(userId, roomId, checkIn, checkOut, totalPrice, status, createdAt) "
                + "SELECT ?, ?, ?, ?, ?, ?, ? WHERE NOT EXISTS ("
                + "SELECT 1 FROM reservations WHERE roomId = ? AND status <> 'CANCELLED' "
                + "AND checkIn < ? AND checkOut > ?)";
        try (Connection con = db.getCon()) {
            con.setAutoCommit(false);
            try (PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setLong(1, reservation.getUserId());
                ps.setLong(2, reservation.getRoomId());
                ps.setString(3, reservation.getCheckIn().toString());
                ps.setString(4, reservation.getCheckOut().toString());
                ps.setDouble(5, reservation.getTotalPrice());
                ps.setString(6, reservation.getStatus() == null ? ReservationStatus.BOOKED.name() : reservation.getStatus().name());
                ps.setString(7, (reservation.getCreatedAt() == null ? LocalDateTime.now() : reservation.getCreatedAt()).toString());
                ps.setLong(8, reservation.getRoomId());
                ps.setString(9, reservation.getCheckOut().toString());
                ps.setString(10, reservation.getCheckIn().toString());
                if (ps.executeUpdate() != 1) {
                    con.rollback();
                    return false;
                }
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        reservation.setId(keys.getLong(1));
                    }
                }
                con.commit();
                return reservation.getId() != null;
            } catch (SQLException | RuntimeException ex) {
                con.rollback();
                throw ex;
            }
        } catch (SQLException ex) {
            LOG.log(Level.SEVERE, "Unable to save reservation", ex);
            return false;
        }
    }

    public Reservation findById(Long id) {
        Reservation reservation = null;
        try (Connection con = db.getCon();
                PreparedStatement ps = con.prepareStatement("select * from reservations where id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    reservation = map(rs);
                }
            }
        } catch (SQLException ex) {
            LOG.log(Level.SEVERE, null, ex);
        }
        return reservation;
    }

    public List<Reservation> findAll() {
        List<Reservation> reservations = new ArrayList<>();
        try (Connection con = db.getCon();
                PreparedStatement ps = con.prepareStatement("select * from reservations order by id");
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                reservations.add(map(rs));
            }
        } catch (SQLException ex) {
            LOG.log(Level.SEVERE, "Unable to read reservations", ex);
        }
        return reservations;
    }

    public List<Reservation> findByUserId(Long userId) {
        List<Reservation> reservations = new ArrayList<>();
        if (userId == null) {
            return reservations;
        }
        try (Connection con = db.getCon();
                PreparedStatement ps = con.prepareStatement("select * from reservations where userId = ? order by id desc")) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    reservations.add(map(rs));
                }
            }
        } catch (SQLException ex) {
            LOG.log(Level.SEVERE, "Unable to read reservations for user", ex);
        }
        return reservations;
    }

    public void update(Reservation reservation) {
        String sql = "update reservations set roomId = ?, checkIn = ?, checkOut = ?, totalPrice = ?, status = ? where id = ?";
        try (Connection con = db.getCon(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setLong(1, reservation.getRoomId());
            ps.setString(2, reservation.getCheckIn().toString());
            ps.setString(3, reservation.getCheckOut().toString());
            ps.setDouble(4, reservation.getTotalPrice());
            ps.setString(5, reservation.getStatus() == null ? ReservationStatus.BOOKED.name() : reservation.getStatus().name());
            ps.setLong(6, reservation.getId());
            ps.executeUpdate();
        } catch (SQLException ex) {
            LOG.log(Level.SEVERE, "Unable to update reservation", ex);
        }
    }
}
