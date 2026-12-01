package hotelreservationsystem.views;

import hotelreservationsystem.db.CityHotelEventDao;
import hotelreservationsystem.db.CityHotelEventDao.Attraction;
import hotelreservationsystem.db.CityHotelEventDao.City;
import hotelreservationsystem.db.CityHotelEventDao.Hotel;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.sql.SQLException;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/** City, hotel, and city-level attraction browser. */
public class CityHotelEventSearchView extends JFrame {

    private static final Logger LOGGER = Logger.getLogger(CityHotelEventSearchView.class.getName());
    private static final String CITY_CARD = "cities";
    private static final String HOTEL_CARD = "hotels";
    private static final String ATTRACTION_CARD = "attractions";

    private final CityHotelEventDao dao = new CityHotelEventDao();
    private final CardLayout cardLayout = new CardLayout();
    private final JPanel cards = new JPanel(cardLayout);

    private final JTextField citySearchField = new JTextField(26);
    private final JTextField hotelSearchField = new JTextField(26);
    private final DefaultListModel<City> cityModel = new DefaultListModel<>();
    private final DefaultListModel<Hotel> hotelModel = new DefaultListModel<>();
    private final DefaultListModel<Attraction> attractionModel = new DefaultListModel<>();
    private final JList<City> cityList = new JList<>(cityModel);
    private final JList<Hotel> hotelList = new JList<>(hotelModel);
    private final JList<Attraction> attractionList = new JList<>(attractionModel);
    private final JLabel cityMessage = new JLabel(" ");
    private final JLabel hotelMessage = new JLabel(" ");
    private final JLabel selectedCityLabel = new JLabel(" ");
    private final JLabel selectedHotelDetails = new JLabel(" ");

    private City selectedCity;
    private Hotel selectedHotel;

    public CityHotelEventSearchView() throws SQLException {
        setTitle("City, Hotel & Attractions");
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setMinimumSize(new Dimension(620, 470));
        setSize(720, 560);
        setLocationRelativeTo(null);

        dao.initializeCatalog();
        buildCityCard();
        buildHotelCard();
        buildAttractionCard();
        getContentPane().setLayout(new BorderLayout());
        getContentPane().add(cards, BorderLayout.CENTER);
        bindSearch(citySearchField, this::refreshCities);
        bindSearch(hotelSearchField, this::refreshHotels);
        refreshCities();
    }

    private void buildCityCard() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(18, 20, 18, 20));
        panel.add(title("1. Search for a city"), BorderLayout.NORTH);

        JPanel searchPanel = new JPanel(new BorderLayout(8, 8));
        searchPanel.add(new JLabel("City name:"), BorderLayout.WEST);
        searchPanel.add(citySearchField, BorderLayout.CENTER);
        JButton selectButton = new JButton("Show hotels");
        JPanel center = new JPanel(new BorderLayout(8, 8));
        center.add(searchPanel, BorderLayout.NORTH);
        cityList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        center.add(new JScrollPane(cityList), BorderLayout.CENTER);
        center.add(cityMessage, BorderLayout.SOUTH);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        actions.add(selectButton);
        panel.add(center, BorderLayout.CENTER);
        panel.add(actions, BorderLayout.SOUTH);

        selectButton.addActionListener(event -> selectCity());
        cityList.addListSelectionListener(event -> selectButton.setEnabled(cityList.getSelectedValue() != null));
        selectButton.setEnabled(false);
        cards.add(panel, CITY_CARD);
    }

    private void buildHotelCard() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(18, 20, 18, 20));
        panel.add(title("2. Browse hotels"), BorderLayout.NORTH);

        JPanel center = new JPanel(new BorderLayout(8, 8));
        JPanel searchPanel = new JPanel(new BorderLayout(8, 8));
        searchPanel.add(new JLabel("Search hotel or area:"), BorderLayout.WEST);
        searchPanel.add(hotelSearchField, BorderLayout.CENTER);
        center.add(searchPanel, BorderLayout.NORTH);
        hotelList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        center.add(new JScrollPane(hotelList), BorderLayout.CENTER);
        JPanel resultPanel = new JPanel(new BorderLayout(4, 4));
        resultPanel.add(selectedCityLabel, BorderLayout.NORTH);
        resultPanel.add(hotelMessage, BorderLayout.SOUTH);
        center.add(resultPanel, BorderLayout.SOUTH);

        JButton backButton = new JButton("Back to cities");
        JButton viewButton = new JButton("View city suggestions");
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        actions.add(backButton);
        actions.add(viewButton);
        panel.add(center, BorderLayout.CENTER);
        panel.add(actions, BorderLayout.SOUTH);

        backButton.addActionListener(event -> cardLayout.show(cards, CITY_CARD));
        viewButton.addActionListener(event -> selectHotel());
        hotelList.addListSelectionListener(event -> viewButton.setEnabled(hotelList.getSelectedValue() != null));
        viewButton.setEnabled(false);
        cards.add(panel, HOTEL_CARD);
    }

    private void buildAttractionCard() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(18, 20, 18, 20));
        panel.add(title("3. Events & attractions"), BorderLayout.NORTH);

        JPanel center = new JPanel(new BorderLayout(8, 8));
        center.add(selectedHotelDetails, BorderLayout.NORTH);
        attractionList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        center.add(new JScrollPane(attractionList), BorderLayout.CENTER);
        JLabel note = new JLabel("City-wide suggestions only; distances from the selected hotel are not available. "
                + "This catalog does not list dated events.");
        center.add(note, BorderLayout.SOUTH);

        JButton backButton = new JButton("Back to hotels");
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        actions.add(backButton);
        panel.add(center, BorderLayout.CENTER);
        panel.add(actions, BorderLayout.SOUTH);
        backButton.addActionListener(event -> cardLayout.show(cards, HOTEL_CARD));
        cards.add(panel, ATTRACTION_CARD);
    }

    private JLabel title(String text) {
        JLabel label = new JLabel(text);
        label.setFont(label.getFont().deriveFont(Font.BOLD, 18f));
        return label;
    }

    private void bindSearch(JTextField field, Runnable search) {
        field.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent event) {
                search.run();
            }

            @Override
            public void removeUpdate(DocumentEvent event) {
                search.run();
            }

            @Override
            public void changedUpdate(DocumentEvent event) {
                search.run();
            }
        });
    }

    private void refreshCities() {
        try {
            List<City> cities = dao.searchCities(citySearchField.getText());
            cityModel.clear();
            cities.forEach(cityModel::addElement);
            cityMessage.setText(cities.isEmpty() ? "No matching city found." : "Select a city to view its hotels.");
        } catch (SQLException ex) {
            showDatabaseError(ex);
        }
    }

    private void refreshHotels() {
        if (selectedCity == null) {
            return;
        }
        try {
            List<Hotel> hotels = dao.searchHotels(selectedCity.id(), hotelSearchField.getText());
            hotelModel.clear();
            hotels.forEach(hotelModel::addElement);
            hotelMessage.setText(hotels.isEmpty() ? "No hotels match this search in the selected city."
                    : "Select a hotel to view city-wide suggestions.");
        } catch (SQLException ex) {
            showDatabaseError(ex);
        }
    }

    private void selectCity() {
        selectedCity = cityList.getSelectedValue();
        if (selectedCity == null) {
            return;
        }
        selectedCityLabel.setText("Hotels in " + selectedCity.name() + ":");
        hotelSearchField.setText("");
        refreshHotels();
        cardLayout.show(cards, HOTEL_CARD);
    }

    private void selectHotel() {
        selectedHotel = hotelList.getSelectedValue();
        if (selectedHotel == null || selectedCity == null) {
            return;
        }
        try {
            List<Attraction> attractions = dao.findAttractionsByCity(selectedCity.id());
            attractionModel.clear();
            attractions.forEach(attractionModel::addElement);
            selectedHotelDetails.setText("<html><b>" + escapeHtml(selectedHotel.name()) + "</b><br>"
                    + escapeHtml(selectedHotel.location()) + "<br>"
                    + escapeHtml(selectedHotel.description()) + "</html>");
            cardLayout.show(cards, ATTRACTION_CARD);
        } catch (SQLException ex) {
            showDatabaseError(ex);
        }
    }

    private void showDatabaseError(SQLException exception) {
        LOGGER.log(Level.SEVERE, "Unable to load city and hotel search data", exception);
        javax.swing.JOptionPane.showMessageDialog(this,
                "Search data could not be loaded from the application database.\n" + exception.getMessage(),
                "Search Error", javax.swing.JOptionPane.ERROR_MESSAGE);
    }

    private static String escapeHtml(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
