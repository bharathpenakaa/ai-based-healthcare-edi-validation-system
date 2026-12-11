package com.edi.validator;

import java.util.ArrayList;
import java.util.List;

/** A claim assembled from the CLM loop of an 837 transaction. */
public class ClaimRecord {
    public String claimId = "";
    public double chargeAmount = 0;
    public String placeOfService = "";
    public String billingNpi = "";
    public String subscriberId = "";
    public final List<String> diagnosisCodes = new ArrayList<>();
    public final List<String> procedureCodes = new ArrayList<>();
    public double serviceLineTotal = 0;
    public int lineCount = 0;
    public String serviceDate = "";
    public int startPosition;
    public final List<Issue> issues = new ArrayList<>();
    public double aiRisk = 0;

    public long errorCount() {
        return issues.stream().filter(i -> i.getSeverity() == Issue.Severity.ERROR).count();
    }
    public long warningCount() {
        return issues.stream().filter(i -> i.getSeverity() == Issue.Severity.WARNING).count();
    }
}
