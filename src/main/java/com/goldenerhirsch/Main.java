package com.goldenerhirsch;

import com.goldenerhirsch.model.Dish;
import com.goldenerhirsch.model.Visit;
import com.goldenerhirsch.repository.FileVisitRepository;
import com.goldenerhirsch.service.DiningService;
import com.goldenerhirsch.service.DiningStatistics;
import com.goldenerhirsch.service.MenuCatalog;
import com.goldenerhirsch.web.DiningServer;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;
import java.util.Locale;

public class Main {
    public static void main(String[] args) throws IOException {
        Path file = Path.of(System.getProperty("hirsch.data", "data/visits.csv"));
        MenuCatalog menu = new MenuCatalog();
        if (args.length > 0 && args[0].equals("report")) {
            report(file, menu, args);
            return;
        }

        // Аргумент берілмесе, браузер 8080 портына қосылады.
        int port = args.length == 0 ? 8080 : Integer.parseInt(args[0]);
        FileVisitRepository repository = new FileVisitRepository(file);
        DiningServer server;
        try {
            server = new DiningServer(new DiningService(repository, menu), Clock.systemUTC(), port);
        } catch (IOException | RuntimeException ex) {
            repository.close();
            throw ex;
        }
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            server.close();
            try {
                repository.close();
            } catch (IOException ex) {
                System.err.println(ex.getMessage());
            }
        }));
        System.out.println("Goldener Hirsch  http://127.0.0.1:" + server.port());
        System.out.println("CSV  " + file.toAbsolutePath().normalize());
        System.out.println("Stop with Ctrl+C");
    }

    private static void report(Path file, MenuCatalog menu, String[] args) throws IOException {
        // Файлдан соңғы толық сақталған күйді оқимыз. Сервер жұмыс істеп тұрса да есеп алуға болады.
        List<Visit> visits = FileVisitRepository.readSnapshot(file);
        DiningStatistics stats = new DiningStatistics();
        System.out.printf(Locale.ROOT, "Ordered total: EUR %.2f%n", stats.totalCents(visits) / 100.0);
        for (var sale : stats.popularDishes(visits)) {
            System.out.println(sale.id() + "  " + sale.quantity());
        }
        if (args.length > 1) {
            System.out.println("Menu: " + args[1]);
            for (Dish dish : menu.findByCategory(args[1])) {
                System.out.printf(Locale.ROOT, "%s  EUR %.2f%n", dish.name(), dish.priceCents() / 100.0);
            }
        }
    }
}
