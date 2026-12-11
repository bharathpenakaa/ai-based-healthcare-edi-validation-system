package com.edi.validator;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Deterministic structural + business rule checks for an X12 837 (professional) file.
 * Builds claim records and attaches claim-level issues; envelope issues are returned separately.
 */
public class RuleValidator {

    private static final Pattern ICD10 = Pattern.compile("^[A-TV-Z][0-9][0-9AB](\\.?[0-9A-TV-Z]{1,4})?$");
    private static final Pattern CPT = Pattern.compile("^([0-9]{5}|[0-9]{4}[A-Z]|[A-Z][0-9]{4})$");
    private static final Pattern DATE8 = Pattern.compile("^[0-9]{8}$");

    public static class Output {
        public final List<Issue> envelopeIssues = new ArrayList<>();
        public final List<ClaimRecord> claims = new ArrayList<>();
    }

    public Output validate(List<Segment> segs) {
        Output out = new Output();
        validateEnvelope(segs, out);
        buildAndValidateClaims(segs, out);
        return out;
    }

    // ---------------------------------------------------------------- envelope
    private void validateEnvelope(List<Segment> segs, Output out) {
        Segment isa = first(segs, "ISA"), iea = first(segs, "IEA");
        Segment gs = first(segs, "GS"), ge = first(segs, "GE");
        Segment st = first(segs, "ST"), se = first(segs, "SE");

        if (isa == null) env(out, "ENV001", "Missing ISA segment", 0);
        if (iea == null) env(out, "ENV002", "Missing IEA segment", 0);
        if (gs == null) env(out, "ENV003", "Missing GS segment", 0);
        if (ge == null) env(out, "ENV004", "Missing GE segment", 0);
        if (st == null) env(out, "ENV005", "Missing ST segment", 0);
        if (se == null) env(out, "ENV006", "Missing SE segment", 0);

        if (isa != null && iea != null && !isa.get(13).equals(iea.get(2)))
            env(out, "ENV010", "ISA13 control number (" + isa.get(13) + ") does not match IEA02 (" + iea.get(2) + ")", iea.getPosition());
        if (gs != null && ge != null && !gs.get(6).equals(ge.get(2)))
            env(out, "ENV011", "GS06 control number does not match GE02", ge.getPosition());
        if (st != null && se != null) {
            if (!st.get(2).equals(se.get(2)))
                env(out, "ENV012", "ST02 control number does not match SE02", se.getPosition());
            int actual = se.getPosition() - st.getPosition() + 1;
            String declared = se.get(1);
            if (!String.valueOf(actual).equals(declared))
                env(out, "ENV013", "SE01 segment count is " + declared + " but actual count is " + actual, se.getPosition());
            if (!"837".equals(st.get(1)))
                out.envelopeIssues.add(new Issue(Issue.Severity.WARNING, "ENV014",
                        "Transaction set is " + st.get(1) + "; this base validator targets 837", st.getPosition(), ""));
        }
    }

    private void env(Output out, String code, String msg, int pos) {
        out.envelopeIssues.add(new Issue(Issue.Severity.ERROR, code, msg, pos, ""));
    }

    // ------------------------------------------------------------------ claims
    private void buildAndValidateClaims(List<Segment> segs, Output out) {
        String currentBillingNpi = "";
        String currentSubscriber = "";
        boolean inBilling = false;
        ClaimRecord cur = null;

        for (Segment s : segs) {
            switch (s.getId()) {
                case "NM1":
                    if ("85".equals(s.get(1))) { // billing provider
                        currentBillingNpi = s.get(9);
                        if (!"XX".equals(s.get(8)))
                            warnEnv(out, "PRV003", "Billing provider NM108 should be XX (NPI)", s.getPosition());
                    } else if ("IL".equals(s.get(1))) { // subscriber
                        currentSubscriber = s.get(9);
                    }
                    break;
                case "CLM":
                    finishClaim(cur, out);
                    cur = new ClaimRecord();
                    cur.startPosition = s.getPosition();
                    cur.claimId = s.get(1);
                    cur.billingNpi = currentBillingNpi;
                    cur.subscriberId = currentSubscriber;
                    String[] pos = s.get(5).split(":");
                    cur.placeOfService = pos.length > 0 ? pos[0] : "";
                    try { cur.chargeAmount = Double.parseDouble(s.get(2)); }
                    catch (NumberFormatException e) {
                        add(cur, Issue.Severity.ERROR, "CLM002", "CLM02 charge amount '" + s.get(2) + "' is not numeric", s);
                        cur.chargeAmount = -1;
                    }
                    break;
                case "HI":
                    if (cur != null) {
                        for (int i = 1; i <= s.elementCount(); i++) {
                            String[] c = s.get(i).split(":");
                            if (c.length > 1) cur.diagnosisCodes.add(c[1]);
                        }
                    }
                    break;
                case "SV1":
                    if (cur != null) {
                        cur.lineCount++;
                        String[] proc = s.get(1).split(":");
                        String cpt = proc.length > 1 ? proc[1] : "";
                        cur.procedureCodes.add(cpt);
                        if (!CPT.matcher(cpt).matches())
                            add(cur, Issue.Severity.ERROR, "SV101", "Invalid procedure code '" + cpt + "'", s);
                        try { cur.serviceLineTotal += Double.parseDouble(s.get(2)); }
                        catch (NumberFormatException e) {
                            add(cur, Issue.Severity.ERROR, "SV102", "Line charge '" + s.get(2) + "' is not numeric", s);
                        }
                    }
                    break;
                case "DTP":
                    if (cur != null && "472".equals(s.get(1))) {
                        cur.serviceDate = s.get(3);
                        if (!"D8".equals(s.get(2)) || !DATE8.matcher(cur.serviceDate).matches())
                            add(cur, Issue.Severity.ERROR, "DTP001", "Service date '" + cur.serviceDate + "' must be CCYYMMDD (D8)", s);
                    }
                    break;
                case "SE":
                    finishClaim(cur, out);
                    cur = null;
                    break;
                default:
                    break;
            }
        }
        finishClaim(cur, out);
    }

    private void warnEnv(Output out, String code, String msg, int pos) {
        out.envelopeIssues.add(new Issue(Issue.Severity.WARNING, code, msg, pos, ""));
    }

    private void finishClaim(ClaimRecord c, Output out) {
        if (c == null) return;
        Segment fake = null;
        int p = c.startPosition;

        if (c.claimId.isEmpty()) addAt(c, Issue.Severity.ERROR, "CLM001", "Missing claim identifier (CLM01)", p);
        if (c.chargeAmount == 0) addAt(c, Issue.Severity.WARNING, "CLM003", "Total charge amount is zero", p);
        if (c.diagnosisCodes.isEmpty()) addAt(c, Issue.Severity.ERROR, "HI001", "Claim has no diagnosis (HI) segment", p);
        for (String dx : c.diagnosisCodes)
            if (!ICD10.matcher(dx).matches()) addAt(c, Issue.Severity.ERROR, "HI002", "Invalid ICD-10 code '" + dx + "'", p);
        if (c.lineCount == 0) addAt(c, Issue.Severity.ERROR, "SV001", "Claim has no service lines (SV1)", p);
        if (c.chargeAmount > 0 && c.lineCount > 0 && Math.abs(c.chargeAmount - c.serviceLineTotal) > 0.01)
            addAt(c, Issue.Severity.ERROR, "CLM004",
                    String.format("CLM02 total %.2f does not equal sum of service lines %.2f", c.chargeAmount, c.serviceLineTotal), p);
        if (c.subscriberId.isEmpty()) addAt(c, Issue.Severity.ERROR, "SBR001", "Missing subscriber member ID (NM109 for IL)", p);
        if (c.billingNpi.isEmpty()) addAt(c, Issue.Severity.ERROR, "PRV001", "Missing billing provider NPI", p);
        else if (!validNpi(c.billingNpi)) addAt(c, Issue.Severity.ERROR, "PRV002", "Billing NPI '" + c.billingNpi + "' fails the Luhn check", p);
        if (c.serviceDate.isEmpty()) addAt(c, Issue.Severity.WARNING, "DTP002", "No service date (DTP*472) found", p);
        out.claims.add(c);
    }

    private void add(ClaimRecord c, Issue.Severity sev, String code, String msg, Segment s) {
        c.issues.add(new Issue(sev, code, msg, s.getPosition(), c.claimId));
    }
    private void addAt(ClaimRecord c, Issue.Severity sev, String code, String msg, int pos) {
        c.issues.add(new Issue(sev, code, msg, pos, c.claimId));
    }

    private Segment first(List<Segment> segs, String id) {
        for (Segment s : segs) if (s.getId().equals(id)) return s;
        return null;
    }

    /** NPI check: Luhn over "80840" + the 10-digit NPI. */
    public static boolean validNpi(String npi) {
        if (npi == null || !npi.matches("[0-9]{10}")) return false;
        String full = "80840" + npi;
        int sum = 0;
        boolean dbl = false;
        for (int i = full.length() - 1; i >= 0; i--) {
            int d = full.charAt(i) - '0';
            if (dbl) { d *= 2; if (d > 9) d -= 9; }
            sum += d;
            dbl = !dbl;
        }
        return sum % 10 == 0;
    }
}
