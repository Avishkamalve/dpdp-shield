package com.example.shield;

import java.nio.file.*;
import java.util.regex.*;

public class Evaluate {
    static final Pattern LABEL = Pattern.compile("\\[(AADHAAR|PAN|UPI|PHONE)]");
    static final String[] TYPES = {"AADHAAR", "PAN", "UPI", "PHONE"};

    static int count(String s, String label) {
        return (int) LABEL.matcher(s).results().filter(m -> m.group(1).equals(label)).count();
    }

    public static void main(String[] args) throws Exception {
        String file = args.length > 0 ? args[0] : "dev.txt";
        int[] want = new int[4], found = new int[4];
        int masked = 0, lines = 0, exact = 0;
        for (String line : Files.readAllLines(Path.of(file))) {
            if (line.isBlank()) continue;
            String[] part = line.split("\\|", 2);
            String got = DpdpShield.redact(part[0]);
            lines++;
            if (got.equals(part[1])) exact++;
            else if (file.equals("dev.txt")) System.out.println("MISS: " + part[0] + " -> " + got);
            for (int t = 0; t < 4; t++) {
                int w = count(part[1], TYPES[t]), h = count(got, TYPES[t]);
                want[t] += w;
                found[t] += Math.min(w, h);
                masked += h;
            }
        }
        int allWant = 0, allFound = 0;
        for (int t = 0; t < 4; t++) {
            System.out.printf("%-8s recall %.1f%% (%d of %d)%n",
                    TYPES[t], 100.0 * found[t] / want[t], found[t], want[t]);
            allWant += want[t];
            allFound += found[t];
        }
        System.out.printf("Overall recall %.1f%%, precision %.1f%%, exact lines %d of %d (%s)%n",
                100.0 * allFound / allWant, 100.0 * allFound / masked, exact, lines, file);
    }
}