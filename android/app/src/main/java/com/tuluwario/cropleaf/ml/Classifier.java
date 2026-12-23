package com.tuluwario.cropleaf.ml;

import android.content.Context;
import android.graphics.Bitmap;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.Collections;
import java.util.List;

import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtException;
import ai.onnxruntime.OrtSession;

/**
 * Runs on the phone: MobileNetV2 turns the photo into features, then two small layers trained
 * for this app (head.bin) score each class. Mirrors model/net.py.
 */
public final class Classifier {
    private static Classifier instance;
    private final ModelInfo info;
    private final OrtEnvironment environment;
    private final OrtSession session;
    private final String inputName;
    private final float[] mean, std, w1, b1, w2, b2, prototypes;

    public static synchronized Classifier get(Context c) throws IOException, OrtException {
        if (instance == null) instance = new Classifier(c.getApplicationContext());
        return instance;
    }

    private Classifier(Context c) throws IOException, OrtException {
        info = ModelInfo.get(c);
        environment = OrtEnvironment.getEnvironment();
        OrtSession.SessionOptions options = new OrtSession.SessionOptions();
        options.setIntraOpNumThreads(Math.max(1, Math.min(4, Runtime.getRuntime().availableProcessors())));
        session = environment.createSession(asset(c, info.modelFile), options);
        inputName = session.getInputNames().iterator().next();

        int d = info.features, h = info.hidden, n = info.classes.length, p = info.prototypes;
        FloatBuffer f = ByteBuffer.wrap(asset(c, info.headFile)).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer();
        if (f.remaining() != d * 2 + d * h + h + h * n + n + p * d) throw new IOException("head.bin does not match");
        mean = read(f, d);
        std = read(f, d);
        w1 = read(f, d * h);
        b1 = read(f, h);
        w2 = read(f, h * n);
        b2 = read(f, n);
        prototypes = read(f, p * d);
    }

    private static float[] read(FloatBuffer f, int count) {
        float[] a = new float[count];
        f.get(a);
        return a;
    }

    private static byte[] asset(Context c, String name) throws IOException {
        try (InputStream in = c.getAssets().open(name)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream(Math.max(32, in.available()));
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return out.toByteArray();
        }
    }

    private float[] features(Bitmap photo) throws OrtException {
        int size = info.inputSize;
        FloatBuffer input = ImagePrep.toInput(photo, size);
        try (OnnxTensor tensor = OnnxTensor.createTensor(environment, input, new long[]{1, 3, size, size});
             OrtSession.Result result = session.run(Collections.singletonMap(inputName, tensor),
                     Collections.singleton(info.featureName))) {
            return read(((OnnxTensor) result.get(0)).getFloatBuffer(), info.features);
        }
    }

    /** One score per class, then the similarity to the closest class seen in training. */
    public synchronized float[] run(Bitmap photo) throws OrtException {
        float[] x = features(photo);
        int d = info.features, h = info.hidden, n = info.classes.length;
        float[] hidden = b1.clone();
        double norm = 0;
        for (int i = 0; i < d; i++) {
            norm += (double) x[i] * x[i];
            float z = (x[i] - mean[i]) / std[i];
            for (int j = 0; j < h; j++) hidden[j] += z * w1[i * h + j];
        }
        float[] out = new float[n + 1];
        System.arraycopy(b2, 0, out, 0, n);
        for (int j = 0; j < h; j++) {
            float v = Math.max(0, hidden[j]);
            for (int k = 0; k < n; k++) out[k] += v * w2[j * n + k];
        }
        double length = Math.sqrt(norm) + 1e-9;
        double best = -1;
        for (int p = 0; p < info.prototypes; p++) {
            double dot = 0;
            for (int i = 0; i < d; i++) dot += x[i] * prototypes[p * d + i];
            best = Math.max(best, dot / length);
        }
        out[n] = (float) best;
        return out;
    }

    public Decision diagnose(Bitmap photo, String crop) throws OrtException {
        List<String> quality = QualityCheck.problems(photo, info);
        return Decision.make(run(photo), info, crop, quality);
    }
}
