package com.goldenerhirsch.repository;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

final class Csv {
    private Csv() {
    }

    static void writeRow(BufferedWriter out, List<String> fields) throws IOException {
        for (int i = 0; i < fields.size(); i++) {
            if (i > 0) {
                out.write(',');
            }
            // Барлық өрісті тырнақшаға аламыз. Ішкі " таңбасы CSV ішінде "" болып жазылады.
            out.write('"');
            out.write(fields.get(i).replace("\"", "\"\""));
            out.write('"');
        }
        out.newLine();
    }

    static List<String> readRow(BufferedReader in) throws IOException {
        List<String> fields = new ArrayList<>();
        StringBuilder value = new StringBuilder();
        boolean quoted = false;
        boolean afterQuote = false;
        boolean started = false;
        int ch;
        while ((ch = in.read()) != -1) {
            started = true;
            if (quoted) {
                if (ch != '"') {
                    value.append((char) ch); // Тырнақша ішіндегі үтір мен жаңа жол мәтіннің бөлігі.
                } else if (takeNext(in, '"')) {
                    value.append('"');
                } else {
                    quoted = false;
                    afterQuote = true;
                }
            } else if (ch == ',') {
                fields.add(value.toString());
                value.setLength(0);
                afterQuote = false;
            } else if (ch == '\r' || ch == '\n') {
                if (ch == '\r') {
                    takeNext(in, '\n');
                }
                fields.add(value.toString());
                return fields;
            } else if (ch == '"' && value.isEmpty() && !afterQuote) {
                quoted = true;
            } else if (afterQuote || ch == '"') {
                throw new IOException("Unexpected character in CSV field.");
            } else {
                value.append((char) ch);
            }
        }
        if (quoted) {
            throw new IOException("Unclosed CSV quote.");
        }
        if (!started) {
            return null;
        }
        fields.add(value.toString());
        return fields;
    }

    private static boolean takeNext(BufferedReader in, char expected) throws IOException {
        in.mark(1);
        if (in.read() == expected) {
            return true;
        }
        in.reset();
        return false;
    }
}
