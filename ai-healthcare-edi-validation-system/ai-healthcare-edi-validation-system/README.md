# AI-Based Healthcare EDI Validation System (Base Project)

A simple, dependency-free Java base project that validates healthcare X12 837 (professional claim)
files and uses a small machine-learning model to estimate each claim's rejection risk.

## What it does
1. **Parse** – `X12Parser` detects delimiters from the ISA header and splits segments.
2. **Rule validation** – `RuleValidator` checks:
   - Envelope integrity (ISA/IEA, GS/GE, ST/SE control numbers, SE segment count)
   - Claim fields: claim ID, numeric charge, ICD-10 format, CPT/HCPCS format, service date (D8)
   - Business rules: CLM02 total equals sum of SV1 lines, billing NPI Luhn check, subscriber ID present
3. **AI risk scoring** – `AiRiskScorer` is a logistic-regression model (trained at start-up on
   synthetic data) that outputs a 0–100% probability the payer will reject the claim.
4. **Report** – console report with issues per segment and a PASS/FAIL result.

## Project layout
```
pom.xml
run.sh / run.bat          build + run helpers (no Maven needed)
data/                     sample_837_valid.edi, sample_837_errors.edi
src/main/java/com/edi/validator/
    Main.java  ValidationService.java  X12Parser.java  Segment.java
    RuleValidator.java  AiRiskScorer.java  ClaimRecord.java  Issue.java
```

## Run
Requires JDK 17+.
```
./run.sh data/sample_837_valid.edi
./run.sh data/sample_837_errors.edi
```
or with Maven: `mvn package && java -jar target/ai-healthcare-edi-validation-system-1.0.0.jar data/sample_837_errors.edi`

## Next steps
- Train `AiRiskScorer` on real historical 999/277CA rejection outcomes
- Add 835/270/271 support and payer-specific companion-guide rules
- Expose as a REST API (Spring Boot) and add a dashboard
