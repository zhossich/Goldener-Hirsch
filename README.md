# Goldener Hirsch

[Қазақша нұсқасы](README-KZ.md)

Goldener Hirsch is my restaurant reservation project. For the design, I imagined a European restaurant with the atmosphere of a library. I wanted guests to see the dining room and choose exactly where they would like to sit.

A guest can select a date and time, then choose seats at a table. For a group of two, the seats need to be next to each other. The React interface sends the selection to the Java server, which checks whether the seats are still available. If a reservation already covers those seats at that time, the server rejects the second request.

My favourite part is that a guest can come back to a reservation later. The server saves the booking details in a CSV file and gives the guest a booking code that starts with `GH-`. The code still works after a server restart. There is also a demo ordering flow. Java calculates the total using the prices in the menu. For example, two portions of Hirschrücken cost **€104.00**.

## Run locally

Use **JDK 21** and **Maven 3.9+**. From the project root in a fresh checkout, build the project with:

```powershell
mvn clean package
```

Once the build succeeds, start the server:

```powershell
java '-Dhirsch.data=data/readme-demo.csv' -jar target/goldener-hirsch.jar
```

Open [http://127.0.0.1:8080/](http://127.0.0.1:8080/). The server serves the bundled React interface, and the command saves demo bookings in `data/readme-demo.csv`.

## Try a reservation

1. Choose **14:00 tomorrow** and select two available seats next to each other at the first table.
2. Confirm the booking and save the `GH-` code. Check the same time again to see the seats marked as reserved.
3. Stop the server with `Ctrl+C` and start it again with the same command. Open **My visit** and enter the code to see the original date, time, and seats.

The website shows the booking confirmation. Confirmation emails are pending.

## Inside the Java project

| Class | What it does |
| --- | --- |
| `DiningServer` | Serves the website and handles HTTP requests. |
| `DiningService` | Validates reservations, checks for conflicts, and calculates order totals. |
| `FileVisitRepository` | Saves and reloads visits and orders in CSV format. |

The repository includes **20 JUnit tests** covering booking rules, CSV storage, and HTTP requests. Run them with `mvn test`.

I started with my original Java models, menu, and time service. I used AI assistance for the React interface, some additions to the Java backend, the tests, and this documentation.
