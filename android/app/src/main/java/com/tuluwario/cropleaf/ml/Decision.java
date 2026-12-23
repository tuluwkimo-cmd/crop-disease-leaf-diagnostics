package com.tuluwario.cropleaf.ml;

import com.tuluwario.cropleaf.data.Diagnosis;

import java.util.List;

/**
 * Turns raw model output into an answer that may be "not sure" or "cannot judge".
 * The same rules are applied by model/decide.py when the model is evaluated.
 */
public class Decision {
    public static final String OTHER = "other";
    public static final String ANY = "any";

    public static final String LOW_CONFIDENCE = "low_confidence";
    public static final String UNFAMILIAR = "unfamiliar";
    public static final String NOT_A_LEAF = "not_supported_leaf";
    public static final String WRONG_CROP = "wrong_crop";

    public String status;
    public String topKey, secondKey;
    public float topConfidence, secondConfidence;
    public String reasons = "";

    /**
     * @param output one score (logit) per class, followed by the similarity to the closest
     *               class seen in training.
     */
    public static Decision make(float[] output, ModelInfo info, String crop, List<String> quality) {
        int n = info.classes.length;
        double[] p = new double[n];
        double max = -Double.MAX_VALUE;
        for (int i = 0; i < n; i++) max = Math.max(max, output[i] / info.temperature);
        double total = 0;
        for (int i = 0; i < n; i++) {
            p[i] = Math.exp(output[i] / info.temperature - max);
            total += p[i];
        }
        int rawTop = 0;
        for (int i = 0; i < n; i++) {
            p[i] /= total;
            if (p[i] > p[rawTop]) rawTop = i;
        }
        float similarity = output.length > n ? output[n] : 1f;

        double share = 0, other = 0;
        for (int i = 0; i < n; i++) {
            if (info.classes[i].equals(OTHER)) other = p[i];
            else if (inCrop(info.classes[i], crop)) share += p[i];
        }
        int first = -1, second = -1;
        for (int i = 0; i < n; i++) {
            if (info.classes[i].equals(OTHER) || !inCrop(info.classes[i], crop)) continue;
            if (first < 0 || p[i] > p[first]) {
                second = first;
                first = i;
            } else if (second < 0 || p[i] > p[second]) {
                second = i;
            }
        }

        Decision d = new Decision();
        double denominator = Math.max(1e-9, share + other);
        d.topKey = info.classes[first];
        d.topConfidence = (float) (p[first] / denominator);
        d.secondKey = second < 0 ? "" : info.classes[second];
        d.secondConfidence = second < 0 ? 0 : (float) (p[second] / denominator);

        StringBuilder why = new StringBuilder();
        if (info.classes[rawTop].equals(OTHER)) {
            add(why, NOT_A_LEAF);
            d.status = Diagnosis.UNSUPPORTED;
        } else if (!crop.equals(ANY) && share < info.minCropShare) {
            add(why, WRONG_CROP);
            d.status = Diagnosis.UNSUPPORTED;
        } else {
            if (similarity < info.minSimilarity) add(why, UNFAMILIAR);
            if (d.topConfidence < info.minConfidence) add(why, LOW_CONFIDENCE);
            for (String q : quality) add(why, q);
            d.status = why.length() == 0 ? Diagnosis.OK : Diagnosis.UNCERTAIN;
        }
        if (d.status.equals(Diagnosis.UNSUPPORTED)) for (String q : quality) add(why, q);
        d.reasons = why.toString();
        return d;
    }

    private static boolean inCrop(String key, String crop) {
        return crop.equals(ANY) || key.startsWith(crop + "_");
    }

    private static void add(StringBuilder b, String s) {
        if (b.length() > 0) b.append(',');
        b.append(s);
    }
}
