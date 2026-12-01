package com.goldenerhirsch.service;

import com.goldenerhirsch.exception.InvalidBookingException;
import com.goldenerhirsch.exception.SeatConflictException;
import com.goldenerhirsch.exception.VisitNotFoundException;
import com.goldenerhirsch.model.Dish;
import com.goldenerhirsch.model.Order;
import com.goldenerhirsch.model.OrderItem;
import com.goldenerhirsch.model.SeatStatus;
import com.goldenerhirsch.model.Visit;
import com.goldenerhirsch.repository.VisitRepository;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class DiningService {
    public record Place(String date, String time, List<String> seats, int party) {
        public Place {
            if (seats == null || seats.stream().anyMatch(id -> id == null)) {
                throw new InvalidBookingException("Choose a seat for each guest.");
            }
            seats = List.copyOf(seats);
        }
    }

    public record ItemQuantity(String id, int quantity) {
    }

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private final VisitRepository repository;
    private final MenuCatalog menu;
    private final DiningRoom room = new DiningRoom();

    public DiningService(VisitRepository repository, MenuCatalog menu) {
        this.repository = repository;
        this.menu = menu;
    }

    public Map<String, SeatStatus> getAvailability(String date, String time, long now) {
        if (!ServiceTime.isValidSlot(date, time, now)) {
            throw new InvalidBookingException("Choose a valid date and a half-hour sitting.");
        }
        return RoomAvailability.forSlot(room, repository.findByDate(date), date, time, now);
    }

    public VisitCard createReservation(Place place, String name, String email, String requestId, long now) {
        String key = requestKey("reservation", requestId);
        String guest = name == null ? "" : name.strip();
        String address = email == null ? "" : email.strip();
        if (guest.length() < 2 || guest.length() > 80 || address.length() > 200
                || !address.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")) {
            throw new InvalidBookingException("Enter a guest name and valid email.");
        }
        List<String> fields = placeFields(place);
        fields.add(guest);
        fields.add(address);
        // Екі қонақ бір орынға қатар басса, тексеру мен сақтау бір кезекпен орындалады.
        synchronized (repository) {
            Visit previous = replay(key, fields);
            if (previous != null) {
                return new VisitCard(previous, now);
            }
            Visit visit = newVisit(place, guest, address, "reservation", now);
            visit.rememberRequest(key, fields);
            repository.save(visit);
            return new VisitCard(visit, now);
        }
    }

    public VisitCard getVisit(String code, long now) {
        Visit visit = repository.findByCode(code)
                .orElseThrow(() -> new VisitNotFoundException("Visit not found. Check the reference code."));
        return new VisitCard(visit, now);
    }

    public VisitCard createOrder(String visitCode, Place place, List<ItemQuantity> items,
                                 String instructions, String requestId, long now) {
        String key = requestKey("order", requestId);
        if (instructions == null || instructions.length() > 400) {
            throw new InvalidBookingException("Use up to 400 characters for kitchen notes.");
        }
        String note = instructions.strip();
        List<OrderItem> lines = priceItems(items);
        boolean walkIn = visitCode == null || visitCode.isEmpty();
        List<String> fields = new ArrayList<>();
        if (walkIn) {
            fields.add("walk-in");
            fields.addAll(placeFields(place));
        } else {
            fields.add(visitCode);
        }
        fields.add(note);
        for (OrderItem line : lines) {
            fields.add(line.dishId() + "=" + line.quantity());
        }

        synchronized (repository) {
            Visit previous = replay(key, fields);
            if (previous != null) {
                return new VisitCard(previous, now);
            }
            Visit visit;
            if (walkIn) {
                visit = newVisit(place, "Table guest", "", "walk-in", now);
            } else {
                VisitCard card = getVisit(visitCode, now);
                if (card.expired()) {
                    throw new InvalidBookingException("This sitting has ended.");
                }
                visit = card.visit();
            }
            Order order = new Order(code("FO"), visit.getCode(), lines, note, now);
            visit.addOrder(order);
            visit.rememberRequest(key, fields);
            // Бір save орын мен тапсырысты бірге жазады. Сәтсіз тапсырыс бос орынды жауып тастамайды.
            repository.save(visit);
            return new VisitCard(visit, now);
        }
    }

    private List<String> placeFields(Place place) {
        if (place == null || place.date() == null || place.time() == null
                || !room.isValidAdjacentBlock(place.seats()) || place.party() != place.seats().size()) {
            throw new InvalidBookingException("Choose one adjacent chair per guest at the same table.");
        }
        List<String> fields = new ArrayList<>();
        fields.add(place.date());
        fields.add(place.time());
        fields.add(Integer.toString(place.party()));
        fields.add(String.join(",", place.seats()));
        return fields;
    }

    private Visit newVisit(Place place, String guest, String email, String kind, long now) {
        Map<String, SeatStatus> status = getAvailability(place.date(), place.time(), now);
        for (String id : place.seats()) {
            if (status.get(id) != SeatStatus.AVAILABLE) {
                throw new SeatConflictException("Those seats are already booked.");
            }
        }
        String reference;
        do {
            reference = code("GH");
        } while (repository.findByCode(reference).isPresent());
        // Орындар тексерілді. Мысалы, "3-2" үшін үстел нөмірі 3.
        int tableId = Integer.parseInt(place.seats().getFirst().split("-")[0]);
        return new Visit(reference, guest, email, place.date(), place.time(),
                place.seats(), tableId, kind, now);
    }

    private List<OrderItem> priceItems(List<ItemQuantity> items) {
        if (items == null || items.isEmpty() || items.size() > menu.getAllDishes().size()) {
            throw new InvalidBookingException("Add a dish to your order.");
        }
        Set<String> seen = new HashSet<>();
        List<OrderItem> lines = new ArrayList<>();
        for (ItemQuantity item : items) {
            if (item == null || item.quantity() < 1 || item.quantity() > 12 || !seen.add(item.id())) {
                throw new InvalidBookingException("Choose 1 to 12 of each dish, once per order.");
            }
            Dish dish = menu.findById(item.id())
                    .orElseThrow(() -> new InvalidBookingException("Unknown dish."));
            // Браузер басқа баға жіберсе де, сервер мәзірдегі бағаны пайдаланады.
            lines.add(new OrderItem(dish.id(), dish.name(), dish.priceCents(), item.quantity()));
        }
        return lines;
    }

    private String requestKey(String operation, String id) {
        if (id == null || !id.matches("[A-Za-z0-9-]{20,80}")) {
            throw new InvalidBookingException("Submit the form with a valid request ID.");
        }
        return operation + "/" + id;
    }

    private Visit replay(String key, List<String> fields) {
        for (Visit visit : repository.findAll()) {
            List<String> saved = visit.getRequests().get(key);
            if (saved == null) {
                continue;
            }
            if (!saved.equals(fields)) {
                throw new SeatConflictException("This request ID was used for a different submission.");
            }
            return visit; // Қос басылса, бұрынғы визит қайтады.
        }
        return null;
    }

    private static String code(String prefix) {
        StringBuilder result = new StringBuilder(prefix);
        for (int group = 0; group < 4; group++) {
            result.append('-');
            for (int i = 0; i < 4; i++) {
                result.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
            }
        }
        return result.toString();
    }
}
