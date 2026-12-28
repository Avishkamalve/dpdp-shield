package com.example.shield;

import java.util.*;
import java.util.regex.*;

/** DPDP Shield v0: mask Indian identifiers before text reaches an AI model. */
public class DpdpShield {
    record Hit(int start, int end, String label) {}

    static final Map<String, Integer> WORDS = new HashMap<>();
    static {
        String[] w = {"zero shunya शून्य", "one ek एक", "two do दो", "three teen तीन", "four char chaar चार",
                "five paanch panch पांच पाँच", "six che chhe छह छे छः", "seven saat सात", "eight aath आठ", "nine nau नौ"};
        for (int d = 0; d < w.length; d++)
            for (String s : w[d].split(" ")) WORDS.put(s, d);
    }
    static final int FLAGS = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CHARACTER_CLASS;
    static final String ATOM = "(?:\\b(?:double|triple)\\b[\\s\\-]*)?(?:\\d|\\b(?:" + String.join("|", WORDS.keySet()) + ")\\b)";
    static final Pattern ATOMS = Pattern.compile(ATOM, FLAGS);
    static final Pattern RUN = Pattern.compile(ATOM + "(?:[\\s\\-./()]*" + ATOM + ")*", FLAGS);
    static final Pattern PAN = Pattern.compile(
            "(?<![A-Za-z0-9])[A-Za-z]{3}[PCHABGJLFTpchabgjlft][A-Za-z][ \\-]?\\d{4}[ \\-]?[A-Za-z](?![A-Za-z0-9])");
    static final Pattern UPI = Pattern.compile(
            "(?<![\\w.\\-])[\\w.\\-]{2,}(?:@[A-Za-z]{2,}"
                    // spaces around @ are allowed only before common UPI handles
                    + "| ?@ ?(?:ybl|ibl|axl|okaxis|oksbi|okicici|okhdfcbank|paytm|upi))(?![\\w\\-]|\\.\\w)", Pattern.CASE_INSENSITIVE);

    // Verhoeff checksum tables, used by Aadhaar
    static final String[] D = {"0123456789","1234067895","2340178956","3401289567","4012395678",
            "5987604321","6598710432","7659821043","8765932104","9876543210"};
    static final String[] P = {"0123456789","1576283094","5803796142","8916043527",
            "9453126870","4286573901","2793806415","7046913258"};

    static boolean verhoeffOk(String n) {
        int c = 0;
        for (int i = 0; i < n.length(); i++) {
            int digit = n.charAt(n.length() - 1 - i) - '0';
            c = D[c].charAt(P[i % 8].charAt(digit) - '0') - '0';
        }
        return c == 0;
    }

    static String classify(String n) {
        if (n.length() == 12 && n.charAt(0) >= '2' && verhoeffOk(n)) return "AADHAAR";
        if (n.matches("(?:91|0)?[6-9]\\d{9}")) return "PHONE";
        return null;
    }

    static List<Hit> findNumbers(String text) {
        List<Hit> hits = new ArrayList<>();
        Matcher run = RUN.matcher(text);
        while (run.find()) {
            List<MatchResult> atoms = ATOMS.matcher(run.group()).results().toList();
            String[] digits = new String[atoms.size()];
            boolean[] isWord = new boolean[atoms.size()];
            for (int k = 0; k < atoms.size(); k++) {
                String a = atoms.get(k).group().toLowerCase();
                int times = a.startsWith("double") ? 2 : a.startsWith("triple") ? 3 : 1;
                String last = a.replaceFirst("^(double|triple)[\\s\\-]*", "");
                isWord[k] = times > 1 || WORDS.containsKey(last);
                int value = WORDS.containsKey(last) ? WORDS.get(last) : Character.digit(last.charAt(0), 10);
                digits[k] = String.valueOf(value).repeat(times);
            }
            // A number may start or end only where digits are separated, never inside a block
            boolean[] cut = new boolean[atoms.size() + 1];
            cut[0] = cut[atoms.size()] = true;
            for (int k = 1; k < atoms.size(); k++)
                cut[k] = atoms.get(k).start() > atoms.get(k - 1).end() || isWord[k] || isWord[k - 1];
            // Find every valid number, then merge overlaps so no part of a match is left visible
            Hit current = null;
            int currentLen = 0;
            for (int i = 0; i < atoms.size(); i++) {
                if (!cut[i]) continue;
                StringBuilder n = new StringBuilder();
                for (int j = i; j < atoms.size() && n.length() <= 12; j++) {
                    n.append(digits[j]);
                    String label = cut[j + 1] ? classify(n.toString()) : null;
                    if (label == null) continue;
                    int start = run.start() + atoms.get(i).start();
                    int end = run.start() + atoms.get(j).end();
                    // include the opening bracket in "(98765) 43210"
                    if (start > 0 && text.charAt(start - 1) == '(' && text.substring(start, end).contains(")"))
                        start--;
                    if (current != null && start < current.end()) {
                        boolean longer = n.length() > currentLen;
                        current = new Hit(current.start(), Math.max(end, current.end()),
                                longer ? label : current.label());
                        currentLen = Math.max(currentLen, n.length());
                    } else {
                        if (current != null) hits.add(current);
                        current = new Hit(start, end, label);
                        currentLen = n.length();
                    }
                }
            }
            if (current != null) hits.add(current);
        }
        return hits;
    }

    static String redact(String text) {
        List<Hit> hits = new ArrayList<>();
        PAN.matcher(text).results().forEach(m -> hits.add(new Hit(m.start(), m.end(), "PAN")));
        UPI.matcher(text).results().forEach(m -> hits.add(new Hit(m.start(), m.end(), "UPI")));
        for (Hit n : findNumbers(text))
            if (hits.stream().noneMatch(h -> n.start() < h.end() && h.start() < n.end()))
                hits.add(n);
        hits.sort(Comparator.comparingInt(Hit::start).reversed());
        StringBuilder out = new StringBuilder(text);
        for (Hit h : hits) out.replace(h.start(), h.end(), "[" + h.label() + "]");
        return out.toString();
    }

    public static void main(String[] args) {
        String first11 = "23456789012";  // build a fake Aadhaar with a valid checksum
        String a = "0123456789".chars().mapToObj(c -> first11 + (char) c)
                .filter(DpdpShield::verhoeffOk).findFirst().orElseThrow();
        String[] tests = {
                "mera aadhaar " + a.substring(0, 4) + " " + a.substring(4, 8) + " " + a.substring(8) + " hai",
                "PAN abcpe1234f bhej do 9876543210 pe call karna",
                "paisa rahul.k@okaxis pe daalo, mail test@gmail.com",
                "number hai nau aath saat che paanch char teen do ek zero",
                "order id 1234 5678 9012 hai",
                "double nine 87654321 pe call karo",
                "mera number nau triple eight 765432 hai",
                "9876543210 9123456789",
                "2 9876543210 pe call karo",
                "6 9 8 7 6 5 4 3 2 1 0",
                "account 98765432109876543 hai"};
        for (String t : tests) System.out.println(t + "\n  -> " + redact(t));
    }
}
