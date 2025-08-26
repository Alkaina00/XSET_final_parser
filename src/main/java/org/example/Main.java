package org.example;

import java.io.*;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

//TIP To <b>Run</b> code, press <shortcut actionId="Run"/> or
// click the <icon src="AllIcons.Actions.Execute"/> icon in the gutter.
public class Main {
    public static void main(String[] args) {
        Map<Integer, HourStats> hourlyStats = new TreeMap<>();

        String[] trackedApis = {
                "/api/signDoc",
                "/api/sendMessage/",
                "/api/getMessage",
                "/api/addDoc",
                "/api/getDocByName"
        };

        try (BufferedReader br = new BufferedReader(new FileReader("./src/main/java/org/example/production_log.csv"))) {
            String line;
            DateTimeFormatter dtf = DateTimeFormatter.ISO_OFFSET_DATE_TIME;

            while ((line = br.readLine()) != null) {
                try {
                    String[] parts = line.split("~");
                    if (parts.length >= 2) {
                        OffsetDateTime dateTime = OffsetDateTime.parse(parts[0], dtf);
                        int hour = dateTime.getHour();

                        HourStats stats = hourlyStats.computeIfAbsent(hour, k -> new HourStats());
                        stats.totalRequests++;

                        String requestPart = parts[1];
                        boolean isTracked = false;
                        for (String api : trackedApis) {
                            if (requestPart.contains(api)) {
                                String key = api.equals("/api/sendMessage/") ? "/api/sendMessage/{message}" : api;
                                stats.apiCounts.merge(key, 1, Integer::sum);
                                isTracked = true;
                                break;
                            }
                        }
                        if (!isTracked) {
                            stats.otherRequests++;
                        }
                    }
                } catch (Exception e) {
                    System.err.println("Ошибка парсинга строки: " + line);
                }
            }

            // Находим пиковый час
            Map.Entry<Integer, HourStats> peakHourEntry = hourlyStats.entrySet().stream()
                    .max(Comparator.comparingInt(entry -> entry.getValue().totalRequests))
                    .orElse(null);

            // Вывод общей статистики
            System.out.println("=".repeat(80));
            System.out.println("ОБЩАЯ СТАТИСТИКА ПО API");
            System.out.println("=".repeat(80));

            Map<String, Integer> totalApiCounts = new HashMap<>();
            hourlyStats.values().forEach(stats -> {
                stats.apiCounts.forEach((api, count) -> {
                    totalApiCounts.merge(api, count, Integer::sum);
                });
            });

            totalApiCounts.forEach((api, count) ->
                    System.out.printf("%-25s: %,10d запросов%n", api, count));

            // Вывод информации о пиковом часе
            if (peakHourEntry != null) {
                HourStats peakStats = peakHourEntry.getValue();
                System.out.println("\n" + "=".repeat(80));
                System.out.println("ПИКОВАЯ НАГРУЗКА");
                System.out.println("=".repeat(80));
                System.out.printf("Пиковый час: %02d:00 - %02d:59%n",
                        peakHourEntry.getKey(), peakHourEntry.getKey());
                System.out.printf("Общее количество запросов: %,d%n", peakStats.totalRequests);
                System.out.printf("Из них отслеживаемых API: %,d (%5.2f%%)%n",
                        peakStats.totalRequests - peakStats.otherRequests,
                        (double)(peakStats.totalRequests - peakStats.otherRequests) / peakStats.totalRequests * 100);
                System.out.printf("Прочих запросов: %,d (%5.2f%%)%n",
                        peakStats.otherRequests,
                        (double)peakStats.otherRequests / peakStats.totalRequests * 100);

                System.out.println("\nРаспределение отслеживаемых API в пиковый час:");
                peakStats.apiCounts.entrySet().stream()
                        .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                        .forEach(entry -> {
                            String api = entry.getKey();
                            int count = entry.getValue();
                            double percent = (double) count / peakStats.totalRequests * 100;
                            System.out.printf("  %-25s: %,8d запросов (%6.2f%%)%n",
                                    api, count, percent);
                        });
            }

            // Вывод почасовой статистики
            System.out.println("\n" + "=".repeat(80));
            System.out.println("ПОДРОБНАЯ СТАТИСТИКА ПО ЧАСАМ");
            System.out.println("=".repeat(80));

            for (Map.Entry<Integer, HourStats> hourEntry : hourlyStats.entrySet()) {
                int hour = hourEntry.getKey();
                HourStats stats = hourEntry.getValue();

                System.out.printf("%n%02d:00 - %02d:59 | Всего запросов: %,d%n",
                        hour, hour, stats.totalRequests);
                System.out.printf("Отслеживаемых API: %,d (%5.2f%%) | Прочих запросов: %,d (%5.2f%%)%n",
                        stats.totalRequests - stats.otherRequests,
                        (double)(stats.totalRequests - stats.otherRequests) / stats.totalRequests * 100,
                        stats.otherRequests,
                        (double)stats.otherRequests / stats.totalRequests * 100);
                System.out.println("-".repeat(80));

                stats.apiCounts.entrySet().stream()
                        .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                        .forEach(entry -> {
                            String api = entry.getKey();
                            int count = entry.getValue();
                            double percent = (double) count / stats.totalRequests * 100;
                            System.out.printf("  %-25s: %,8d запросов (%6.2f%%)%n",
                                    api, count, percent);
                        });
            }

        } catch (IOException ex) {
            System.out.println(ex.getMessage());
        }
    }

    static class HourStats {
        int totalRequests = 0;
        int otherRequests = 0;
        Map<String, Integer> apiCounts = new HashMap<>();
    }
}