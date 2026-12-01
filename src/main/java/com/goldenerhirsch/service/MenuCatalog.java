package com.goldenerhirsch.service;

import com.goldenerhirsch.model.Dish;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class MenuCatalog {

    // ID арқылы бағаны табамыз. LinkedHashMap мәзірдің бастапқы ретін сақтайды.
    private final Map<String, Dish> dishesById = new LinkedHashMap<>();

    public MenuCatalog() {
        // Vorspeisen
        add(new Dish("rindertatar", "Vorspeisen", "Rindertatar vom Weiderind", 2400));
        add(new Dish("forelle", "Vorspeisen", "Geräucherte Forelle", 2200));
        add(new Dish("carpaccio", "Vorspeisen", "Rote-Bete-Carpaccio", 1900));
        add(new Dish("jakobsmuscheln", "Vorspeisen", "Gebratene Jakobsmuscheln", 2900));

        // Suppen
        add(new Dish("kraftbruehe", "Suppen", "Rinderkraftbrühe", 1600));
        add(new Dish("waldpilzsuppe", "Suppen", "Waldpilzcremesuppe", 1700));
        add(new Dish("kuerbissuppe", "Suppen", "Kürbis-Ingwer-Suppe", 1500));

        // Hauptgerichte
        add(new Dish("hirschruecken", "Hauptgerichte", "Goldener Hirsch – Hirschrücken", 5200));
        add(new Dish("sauerbraten", "Hauptgerichte", "Rheinischer Sauerbraten", 3900));
        add(new Dish("rinderfilet", "Hauptgerichte", "Rinderfilet vom Grill", 5800));
        add(new Dish("schnitzel", "Hauptgerichte", "Wiener Schnitzel vom Kalb", 3800));
        add(new Dish("zanderfilet", "Hauptgerichte", "Gebratenes Zanderfilet", 4200));
        add(new Dish("kaesespaetzle", "Hauptgerichte", "Allgäuer Käsespätzle", 2700));
        add(new Dish("steinpilz-risotto", "Hauptgerichte", "Steinpilz-Risotto", 3200));

        // Desserts
        add(new Dish("kirschtorte", "Desserts", "Schwarzwälder Kirschtorte 2.0", 1900));
        add(new Dish("apfelstrudel", "Desserts", "Hausgemachter Apfelstrudel", 1600));
        add(new Dish("kaiserschmarrn", "Desserts", "Kaiserschmarrn", 1800));
        add(new Dish("bayerische-creme", "Desserts", "Bayerische Creme", 1700));

        // Kaffee & Tee
        add(new Dish("espresso", "Kaffee & Tee", "Doppelter Espresso", 600));
        add(new Dish("cappuccino", "Kaffee & Tee", "Cappuccino", 600));
        add(new Dish("earl-grey", "Kaffee & Tee", "Earl Grey", 700));

        // Getränke & Wein
        add(new Dish("apfelschorle", "Getränke & Wein", "Apfelschorle", 600));
        add(new Dish("riesling", "Getränke & Wein", "Riesling Trocken · Mosel", 1300));
        add(new Dish("golden-stag", "Getränke & Wein", "Golden Stag Cocktail", 1800));
    }

    private void add(Dish dish) {
        dishesById.put(dish.id(), dish);
    }

    public List<Dish> getAllDishes() {
        return List.copyOf(dishesById.values());
    }

    public Optional<Dish> findById(String id) {
        return Optional.ofNullable(dishesById.get(id));
    }

    // "Suppen" берілсе, filter тек сол санаттағы үш сорпаны өткізеді.
    public List<Dish> findByCategory(String category) {
        return dishesById.values().stream()
                .filter(dish -> dish.category().equalsIgnoreCase(category))
                .toList();
    }
}
