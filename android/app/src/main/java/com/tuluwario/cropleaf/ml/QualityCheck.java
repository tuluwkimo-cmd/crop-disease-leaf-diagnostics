package com.tuluwario.cropleaf.ml;

import android.graphics.Bitmap;

import java.util.ArrayList;
import java.util.List;

/** Cheap checks for photos that are too dark, washed out or blurred to judge. */
public final class QualityCheck {
    public static final String DARK = "dark";
    public static final String BRIGHT = "bright";
    public static final String BLURRY = "blurry";
    private static final int SIZE = 256;

    public static List<String> problems(Bitmap photo, ModelInfo info) {
        Bitmap b = ImagePrep.resize(ImagePrep.padSquare(photo), SIZE, SIZE);  // as model/evaluate.py sees it
        int[] px = new int[SIZE * SIZE];
        b.getPixels(px, 0, SIZE, 0, 0, SIZE, SIZE);
        float[] gray = new float[px.length];
        double sum = 0;
        for (int i = 0; i < px.length; i++) {
            int p = px[i];
            gray[i] = 0.299f * ((p >> 16) & 0xFF) + 0.587f * ((p >> 8) & 0xFF) + 0.114f * (p & 0xFF);
            sum += gray[i];
        }
        double mean = sum / px.length;

        // Variance of the Laplacian: a sharp photo has strong local changes.
        double s = 0, s2 = 0;
        int n = 0;
        for (int y = 1; y < SIZE - 1; y++) {
            for (int x = 1; x < SIZE - 1; x++) {
                int i = y * SIZE + x;
                double v = gray[i - 1] + gray[i + 1] + gray[i - SIZE] + gray[i + SIZE] - 4 * gray[i];
                s += v;
                s2 += v * v;
                n++;
            }
        }
        double sharpness = s2 / n - (s / n) * (s / n);

        List<String> out = new ArrayList<>();
        if (mean < info.minBrightness) out.add(DARK);
        if (mean > info.maxBrightness) out.add(BRIGHT);
        if (sharpness < info.minSharpness) out.add(BLURRY);
        return out;
    }
}
