package com.edi.validator;

import java.util.ArrayList;
import java.util.List;

/** Orchestrates parsing, rule validation and AI risk scoring. */
public class ValidationService {

    public static class Report {
        public String parseError;
        public final List<Issue> envelopeIssues = new ArrayList<>();
        public final List<ClaimRecord> claims = new ArrayList<>();

        public boolean passed() {
            if (parseError != null) return false;
            if (envelopeIssues.stream().anyMatch(i -> i.getSeverity() == Issue.Severity.ERROR)) return false;
            return claims.stream().allMatch(c -> c.errorCount() == 0);
        }
    }

    private final X12Parser parser = new X12Parser();
    private final RuleValidator rules = new RuleValidator();
    private final AiRiskScorer scorer = new AiRiskScorer();

    public Report validate(String content) {
        Report report = new Report();
        X12Parser.ParseResult pr = parser.parse(content);
        if (pr.error != null) { report.parseError = pr.error; return report; }

        RuleValidator.Output out = rules.validate(pr.segments);
        report.envelopeIssues.addAll(out.envelopeIssues);
        for (ClaimRecord c : out.claims) {
            c.aiRisk = scorer.score(c);
            report.claims.add(c);
        }
        return report;
    }
}
