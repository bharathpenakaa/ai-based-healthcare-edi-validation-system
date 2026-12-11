package com.edi.validator;

import java.util.ArrayList;
import java.util.List;

/** Minimal X12 parser: detects delimiters from the fixed-width ISA header and splits segments. */
public class X12Parser {

    public static class ParseResult {
        public final List<Segment> segments = new ArrayList<>();
        public String elementSep = "*";
        public String segmentTerm = "~";
        public String error;
    }

    public ParseResult parse(String content) {
        ParseResult result = new ParseResult();
        String text = content == null ? "" : content.trim();

        if (!text.startsWith("ISA") || text.length() < 106) {
            result.error = "File does not start with a valid 106-character ISA header";
            return result;
        }
        result.elementSep = String.valueOf(text.charAt(3));
        result.segmentTerm = String.valueOf(text.charAt(105));

        String[] raw = text.split(java.util.regex.Pattern.quote(result.segmentTerm));
        int pos = 1;
        for (String r : raw) {
            String s = r.replace("\r", "").replace("\n", "").trim();
            if (s.isEmpty()) continue;
            result.segments.add(new Segment(s, result.elementSep, pos++));
        }
        return result;
    }
}
