/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package hotelreservationsystem.db;

import hotelreservationsystem.models.Payment;
import hotelreservationsystem.models.PaymentMethod;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 *
 * @author Administrator
 */
public class PaymentDao {

    DataBase db = new DataBase();

    PreparedStatement ps;
    ResultSet rs;
    String sql;

    private static final String CREATE_TABLE
            = "create table if not exists payments ("
            + " id integer primary key autoincrement,"
            + " reservationId integer not null,"
            + " amount real not null,"
            + " method text not null,"
            + " reference text not null,"
            + " paidAt text not null)";

    public void createTable() throws SQLException {
        Connection connection = db.getCon();
        if (connection == null) {
            throw new SQLException("Could not open the SQLite database connection for the payments table.");
        }

        try (Connection managedConnection = connection;
                Statement statement = managedConnection.createStatement()) {
            statement.execute(CREATE_TABLE);
        }
    }

    public Double getTotalIncome() {
        sql = "select coalesce(sum(amount), 0) from payments";
        Double total = 0.0;

        try {
            ps = db.getCon().prepareStatement(sql);
            rs = ps.executeQuery();

            if (rs.next()) {
                total = rs.getDouble(1);
            }

            rs.close();
            ps.getConnection().close();
            ps.close();

        } catch (SQLException ex) {
            Logger.getLogger(PaymentDao.class.getName()).log(Level.SEVERE, null, ex);
        }

        return Math.round(total * 100) / 100.0;

    }
    
   

    public int countAll() {

        sql = "select count(*) from payments";
        int count = 0;

        try {
            ps = db.getCon().prepareStatement(sql);
            rs = ps.executeQuery();

            if (rs.next()) {
                count = rs.getInt(1);
            }

            rs.close();
            ps.getConnection().close();
            ps.close();

        } catch (SQLException ex) {
            Logger.getLogger(PaymentDao.class.getName()).log(Level.SEVERE, null, ex);
        }
        return count;
    }

    public void save(Payment e) {

        sql = "insert into payments (reservationId, amount, method, reference, paidAt) values (?, ?, ?, ?, ?)";

        try {
            ps = db.getCon().prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, e.getReservationId());
            ps.setDouble(2, e.getAmount());
            ps.setString(3, e.getMethod().name());
            ps.setString(4, e.getReference());
            ps.setString(5, (e.getPaidAt() == null ? LocalDateTime.now() : e.getPaidAt()).toString());
            ps.executeUpdate();

            rs = ps.getGeneratedKeys();
            if (rs.next()) {
                e.setId(rs.getLong(1));
            }

            rs.close();
            ps.getConnection().close();
            ps.close();

        } catch (SQLException ex) {
            Logger.getLogger(PaymentDao.class.getName()).log(Level.SEVERE, null, ex);
        }
    }

    /**
     * Saves the payment ONLY if the reservation is still BOOKED and has no payment yet.
     * The check and the insert are one step ("begin immediate" locks the database file first),
     * so two clicks or two windows cannot charge the same reservation twice.
     *
     * @return true if the payment was saved, false if it was refused (already paid, cancelled) or on error
     */
    public boolean saveIfNotPaid(Payment e) {

        String check = "select count(*) from reservations r where r.id = ? and r.status = 'BOOKED'"
                + " and not exists (select 1 from payments p where p.reservationId = r.id)";
        String insert = "insert into payments (reservationId, amount, method, reference, paidAt) values (?, ?, ?, ?, ?)";

        try (Connection con = db.getCon(); Statement st = con.createStatement()) {

            st.execute("begin immediate");
            boolean saved = false;

            try {
                try (PreparedStatement chk = con.prepareStatement(check)) {
                    chk.setLong(1, e.getReservationId());
                    try (ResultSet r = chk.executeQuery()) {
                        saved = r.next() && r.getInt(1) == 1;
                    }
                }

                if (saved) {
                    try (PreparedStatement ins = con.prepareStatement(insert, Statement.RETURN_GENERATED_KEYS)) {
                        ins.setLong(1, e.getReservationId());
                        ins.setDouble(2, e.getAmount());
                        ins.setString(3, e.getMethod().name());
                        ins.setString(4, e.getReference());
                        ins.setString(5, (e.getPaidAt() == null ? LocalDateTime.now() : e.getPaidAt()).toString());
                        ins.executeUpdate();
                        try (ResultSet keys = ins.getGeneratedKeys()) {
                            if (keys.next()) {
                                e.setId(keys.getLong(1));
                            }
                        }
                    }
                }

                st.execute("commit");
                return saved;

            } catch (SQLException | RuntimeException ex) {
                st.execute("rollback");
                throw ex;
            }

        } catch (SQLException ex) {
            Logger.getLogger(PaymentDao.class.getName()).log(Level.SEVERE, null, ex);
            return false;
        }
    }

    public Payment findById(Long id) {

        sql = "select * from payments where id = ?";
        Payment payment = null;

        try {
            ps = db.getCon().prepareStatement(sql);
            ps.setLong(1, id);
            rs = ps.executeQuery();

            while (rs.next()) {
                payment = new Payment();
                payment.setId(rs.getLong("id"));
                payment.setReservationId(rs.getLong("reservationId"));
                payment.setAmount(rs.getDouble("amount"));
                payment.setMethod(PaymentMethod.valueOf(rs.getString("method")));
                payment.setReference(rs.getString("reference"));
                payment.setPaidAt(LocalDateTime.parse(rs.getString("paidAt")));
            }

            rs.close();
            ps.getConnection().close();
            ps.close();

        } catch (SQLException ex) {
            Logger.getLogger(PaymentDao.class.getName()).log(Level.SEVERE, null, ex);
        }
        return payment;
    }

    public List<Payment> findAll() {

        List<Payment> payments = new ArrayList<>();
        sql = "select * from payments order by id";

        try {
            ps = db.getCon().prepareStatement(sql);
            rs = ps.executeQuery();

            while (rs.next()) {
                Payment payment = new Payment();
                payment.setId(rs.getLong("id"));
                payment.setReservationId(rs.getLong("reservationId"));
                payment.setAmount(rs.getDouble("amount"));
                payment.setMethod(PaymentMethod.valueOf(rs.getString("method")));
                payment.setReference(rs.getString("reference"));
                payment.setPaidAt(LocalDateTime.parse(rs.getString("paidAt")));
                payments.add(payment);
            }

            rs.close();
            ps.getConnection().close();
            ps.close();

        } catch (SQLException ex) {
            Logger.getLogger(PaymentDao.class.getName()).log(Level.SEVERE, null, ex);
        }
        return payments;
    }

    public Payment findByReservationId(Long reservationId) {

        sql = "select * from payments where reservationId = ?";
        Payment payment = null;

        try {
            ps = db.getCon().prepareStatement(sql);
            ps.setLong(1, reservationId);
            rs = ps.executeQuery();

            while (rs.next()) {
                payment = new Payment();
                payment.setId(rs.getLong("id"));
                payment.setReservationId(rs.getLong("reservationId"));
                payment.setAmount(rs.getDouble("amount"));
                payment.setMethod(PaymentMethod.valueOf(rs.getString("method")));
                payment.setReference(rs.getString("reference"));
                payment.setPaidAt(LocalDateTime.parse(rs.getString("paidAt")));
            }

            rs.close();
            ps.getConnection().close();
            ps.close();

        } catch (SQLException ex) {
            Logger.getLogger(PaymentDao.class.getName()).log(Level.SEVERE, null, ex);
        }
        return payment;
    }

}
