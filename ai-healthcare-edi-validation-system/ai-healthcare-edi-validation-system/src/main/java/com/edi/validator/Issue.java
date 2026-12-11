package com.edi.validator;

/** A single validation finding. */
public class Issue {
    public enum Severity { ERROR, WARNING }

    private final Severity severity;
    private final String code;
    private final String message;
    private final int segmentPosition;
    private final String claimId;

    public Issue(Severity severity, String code, String message, int segmentPosition, String claimId) {
        this.severity = severity;
        this.code = code;
        this.message = message;
        this.segmentPosition = segmentPosition;
        this.claimId = claimId;
    }

    public Severity getSeverity() { return severity; }
    public String getCode() { return code; }
    public String getMessage() { return message; }
    public int getSegmentPosition() { return segmentPosition; }
    public String getClaimId() { return claimId; }

    @Override
    public String toString() {
        return String.format("[%s] %s seg#%d%s - %s", severity, code, segmentPosition,
                claimId == null || claimId.isEmpty() ? "" : " claim=" + claimId, message);
    }
}
