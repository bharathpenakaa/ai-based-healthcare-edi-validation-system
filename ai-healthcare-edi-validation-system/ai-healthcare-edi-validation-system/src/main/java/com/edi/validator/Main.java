package com.edi.validator;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/** CLI: java -jar edi-validator.jar <file.edi> */
public class Main {

    public static void main(String[] args) throws Exception {
        if (args.length == 0) {
            System.out.println("Usage: java com.edi.validator.Main <path-to-837-file>");
            System.out.println("Try: data/sample_837_valid.edi  or  data/sample_837_errors.edi");
            return;
        }
        Path path = Paths.get(args[0]);
        String content = Files.readString(path);

        ValidationService.Report r = new ValidationService().validate(content);

        System.out.println("=== AI-Based Healthcare EDI Validation Report ===");
        System.out.println("File: " + path.getFileName());
        if (r.parseError != null) {
            System.out.println("PARSE ERROR: " + r.parseError);
            System.exit(2);
        }
        if (!r.envelopeIssues.isEmpty()) {
            System.out.println("\n-- Envelope issues --");
            r.envelopeIssues.forEach(i -> System.out.println("  " + i));
        }
        System.out.println("\n-- Claims (" + r.claims.size() + ") --");
        for (ClaimRecord c : r.claims) {
            String level = c.aiRisk >= 0.7 ? "HIGH" : c.aiRisk >= 0.4 ? "MEDIUM" : "LOW";
            System.out.printf("Claim %s | charge %.2f | errors %d | warnings %d | AI rejection risk %.0f%% (%s)%n",
                    c.claimId, c.chargeAmount, c.errorCount(), c.warningCount(), c.aiRisk * 100, level);
            c.issues.forEach(i -> System.out.println("    " + i));
        }
        System.out.println("\nResult: " + (r.passed() ? "PASSED" : "FAILED"));
        System.exit(r.passed() ? 0 : 1);
    }
}
