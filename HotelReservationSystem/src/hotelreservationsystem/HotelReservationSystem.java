package hotelreservationsystem;

import hotelreservationsystem.db.PaymentDao;
import hotelreservationsystem.db.ReservationDao;
import hotelreservationsystem.db.RoomDao;
import hotelreservationsystem.db.UserDao;
import hotelreservationsystem.views.LoginView;
import java.sql.SQLException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.JOptionPane;

/** Application entry point. */
public class HotelReservationSystem {

    private static final Logger LOGGER = Logger.getLogger(HotelReservationSystem.class.getName());

    public static void main(String[] args) {
        try {
            initializeDatabase();
        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE,
                    "Database initialization failed. Application startup was aborted.", ex);
            JOptionPane.showMessageDialog(null,
                    "The application database could not be initialized.\n"
                    + "Startup has been stopped to protect existing data.\n\n"
                    + ex.getMessage(),
                    "Database Initialization Error",
                    JOptionPane.ERROR_MESSAGE);
            return;
        }

        LoginView loginView = new LoginView();
        loginView.setVisible(true);
    }

    /** Creates all application tables using the existing DAO/database connection path. */
    static void initializeDatabase() throws SQLException {
        new UserDao().createTable();
        new RoomDao().createTable();
        new ReservationDao().createTable();
        new PaymentDao().createTable();
    }
}
