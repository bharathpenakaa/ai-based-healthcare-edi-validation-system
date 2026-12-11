package com.edi.validator;

import java.util.Random;

/**
 * Tiny "AI" component: a logistic-regression model that estimates the probability a claim
 * will be rejected by a payer. It is trained at start-up on synthetic data so the project runs
 * with zero dependencies. Replace train() with real historical 999/277CA outcomes in production.
 */
public class AiRiskScorer {

    public static final String[] FEATURES = {
            "ruleErrors", "ruleWarnings", "missingDiagnosis", "chargeLog", "lineCount", "invalidNpi", "amountMismatch"
    };

    private final double[] weights = new double[FEATURES.length];
    private double bias = 0;

    public AiRiskScorer() { train(4000, 400, 0.1, 42L); }

    public double[] features(ClaimRecord c) {
        boolean noDx = c.diagnosisCodes.isEmpty();
        boolean badNpi = c.billingNpi.isEmpty() || !RuleValidator.validNpi(c.billingNpi);
        boolean mismatch = c.chargeAmount > 0 && c.lineCount > 0 && Math.abs(c.chargeAmount - c.serviceLineTotal) > 0.01;
        return new double[]{
                Math.min(c.errorCount(), 5),
                Math.min(c.warningCount(), 5),
                noDx ? 1 : 0,
                Math.log10(Math.max(c.chargeAmount, 1)) / 4.0,
                Math.min(c.lineCount, 10) / 10.0,
                badNpi ? 1 : 0,
                mismatch ? 1 : 0
        };
    }

    public double score(ClaimRecord c) { return predict(features(c)); }

    public double predict(double[] x) {
        double z = bias;
        for (int i = 0; i < x.length; i++) z += weights[i] * x[i];
        return 1.0 / (1.0 + Math.exp(-z));
    }

    /** Batch gradient descent on synthetic claims. */
    private void train(int samples, int epochs, double lr, long seed) {
        Random rnd = new Random(seed);
        double[][] X = new double[samples][];
        int[] y = new int[samples];
        for (int i = 0; i < samples; i++) {
            double errs = rnd.nextDouble() < 0.6 ? 0 : rnd.nextInt(5) + 1;
            double warns = rnd.nextInt(3);
            double noDx = rnd.nextDouble() < 0.08 ? 1 : 0;
            double charge = Math.log10(10 + rnd.nextDouble() * 20000) / 4.0;
            double lines = (rnd.nextInt(8) + 1) / 10.0;
            double badNpi = rnd.nextDouble() < 0.07 ? 1 : 0;
            double mismatch = rnd.nextDouble() < 0.10 ? 1 : 0;
            X[i] = new double[]{errs, warns, noDx, charge, lines, badNpi, mismatch};
            double z = -3.0 + 1.1 * errs + 0.25 * warns + 1.5 * noDx + 0.6 * charge + 1.4 * badNpi + 1.2 * mismatch
                    + rnd.nextGaussian() * 0.4;
            y[i] = rnd.nextDouble() < 1.0 / (1.0 + Math.exp(-z)) ? 1 : 0;
        }
        for (int e = 0; e < epochs; e++) {
            double[] gw = new double[weights.length];
            double gb = 0;
            for (int i = 0; i < samples; i++) {
                double err = predict(X[i]) - y[i];
                for (int j = 0; j < gw.length; j++) gw[j] += err * X[i][j];
                gb += err;
            }
            for (int j = 0; j < weights.length; j++) weights[j] -= lr * gw[j] / samples;
            bias -= lr * gb / samples;
        }
    }
}
