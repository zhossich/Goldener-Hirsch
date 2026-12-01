package com.goldenerhirsch.repository;

import com.goldenerhirsch.model.Order;
import com.goldenerhirsch.model.OrderItem;
import com.goldenerhirsch.model.Visit;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.channels.FileChannel;
import java.nio.channels.OverlappingFileLockException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class FileVisitRepository extends InMemoryVisitRepository implements AutoCloseable {
    private static final List<String> HEADER = List.of("GOLDENER_HIRSCH", "1");
    private final Path file;
    private final FileChannel lockChannel;

    private record Opened(Path file, FileChannel channel, List<Visit> visits) {
    }

    public FileVisitRepository(Path file) throws IOException {
        this(open(file.toAbsolutePath().normalize()));
    }

    private FileVisitRepository(Opened store) {
        super(store.visits());
        this.file = store.file();
        this.lockChannel = store.channel();
    }

    private static Opened open(Path file) throws IOException {
        Files.createDirectories(file.getParent());
        Path lock = file.resolveSibling(file.getFileName() + ".lock");
        FileChannel channel = FileChannel.open(lock, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
        try {
            // Екі сервер бір CSV-ді қатар өзгертпеуі үшін екіншісі іске қосылғанда бірден хабар береді.
            if (channel.tryLock() == null) {
                throw new IOException("This data file is already open by another server.");
            }
            return new Opened(file, channel, readSnapshot(file));
        } catch (OverlappingFileLockException ex) {
            channel.close();
            throw new IOException("This data file is already open.", ex);
        } catch (IOException | RuntimeException ex) {
            channel.close();
            throw ex;
        }
    }

    @Override
    protected void persist(Collection<Visit> visits) {
        if (!lockChannel.isOpen()) {
            throw new IllegalStateException("Repository is closed.");
        }
        try {
            Path temp = Files.createTempFile(file.getParent(), "visits-", ".tmp");
            try {
                try (BufferedWriter out = Files.newBufferedWriter(temp, StandardCharsets.UTF_8)) {
                    Csv.writeRow(out, HEADER);
                    for (Visit visit : visits) {
                        writeVisit(out, visit);
                    }
                }
                // Көшірме толық жазылғаннан кейін ғана ескі файлды бір операциямен алмастырамыз.
                Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(temp);
            }
        } catch (IOException ex) {
            throw new UncheckedIOException("Could not save visits.", ex);
        }
    }

    private static void writeVisit(BufferedWriter out, Visit visit) throws IOException {
        List<String> row = new ArrayList<>(List.of("VISIT", visit.getCode(), visit.getGuestName(),
                visit.getEmail(), visit.getServiceDate(), visit.getArrivalTime(),
                Integer.toString(visit.getTableId()), visit.getKind(), Long.toString(visit.getCreatedAtEpochMs())));
        row.addAll(visit.getSeatIds());
        Csv.writeRow(out, row);
        for (Order order : visit.getOrders()) {
            row = new ArrayList<>(List.of("ORDER", visit.getCode(), order.code(),
                    order.instructions(), Long.toString(order.createdAtEpochMs())));
            for (OrderItem item : order.items()) {
                row.addAll(List.of(item.dishId(), item.dishName(),
                        Integer.toString(item.unitPriceCents()), Integer.toString(item.quantity())));
            }
            Csv.writeRow(out, row);
        }
        for (var entry : visit.getRequests().entrySet()) {
            row = new ArrayList<>(List.of("REQUEST", visit.getCode(), entry.getKey()));
            row.addAll(entry.getValue());
            Csv.writeRow(out, row);
        }
    }

    public static List<Visit> readSnapshot(Path file) throws IOException {
        if (Files.notExists(file)) {
            return List.of();
        }
        Map<String, Visit> visits = new LinkedHashMap<>();
        try (BufferedReader in = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            if (!HEADER.equals(Csv.readRow(in))) {
                throw new IOException("Unknown or empty dining CSV.");
            }
            List<String> row;
            while ((row = Csv.readRow(in)) != null) {
                restoreRow(visits, row);
            }
        } catch (IndexOutOfBoundsException | IllegalArgumentException ex) {
            throw new IOException("Invalid field in dining CSV.", ex);
        }
        return List.copyOf(visits.values());
    }

    private static void restoreRow(Map<String, Visit> visits, List<String> row) throws IOException {
        String code = row.get(1);
        if (row.getFirst().equals("VISIT")) {
            if (row.size() < 10 || visits.containsKey(code)) {
                throw new IOException("Invalid or repeated visit.");
            }
            visits.put(code, new Visit(code, row.get(2), row.get(3), row.get(4), row.get(5),
                    row.subList(9, row.size()), Integer.parseInt(row.get(6)), row.get(7), Long.parseLong(row.get(8))));
            return;
        }
        Visit visit = visits.get(code);
        if (visit == null) {
            throw new IOException("Missing visit for " + row.getFirst());
        }
        switch (row.getFirst()) {
            case "ORDER" -> {
                if (row.size() < 9 || (row.size() - 5) % 4 != 0) {
                    throw new IOException("Incomplete order item.");
                }
                List<OrderItem> items = new ArrayList<>();
                for (int i = 5; i < row.size(); i += 4) {
                    items.add(new OrderItem(row.get(i), row.get(i + 1),
                            Integer.parseInt(row.get(i + 2)), Integer.parseInt(row.get(i + 3))));
                }
                visit.addOrder(new Order(row.get(2), code, items, row.get(3), Long.parseLong(row.get(4))));
            }
            case "REQUEST" -> visit.rememberRequest(row.get(2), row.subList(3, row.size()));
            default -> throw new IOException("Unknown row type: " + row.getFirst());
        }
    }

    @Override
    public synchronized void close() throws IOException {
        lockChannel.close();
    }
}
