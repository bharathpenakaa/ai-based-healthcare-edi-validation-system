package com.edi.validator;

import java.util.Arrays;
import java.util.List;

/** One X12 segment, e.g. CLM*CLAIM001*150.00***11:B:1~ */
public class Segment {
    private final String id;
    private final List<String> elements;
    private final int position; // 1-based position in the interchange

    public Segment(String raw, String elementSep, int position) {
        String[] parts = raw.split(java.util.regex.Pattern.quote(elementSep), -1);
        this.id = parts[0].trim();
        this.elements = Arrays.asList(parts).subList(1, parts.length);
        this.position = position;
    }

    public String getId() { return id; }
    public int getPosition() { return position; }

    /** 1-based element access (CLM01 -> get(1)). Returns "" if absent. */
    public String get(int index) {
        return (index >= 1 && index <= elements.size()) ? elements.get(index - 1).trim() : "";
    }

    public int elementCount() { return elements.size(); }
}
