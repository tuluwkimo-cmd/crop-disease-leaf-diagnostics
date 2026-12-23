package com.tuluwario.cropleaf.ml;

import android.content.Context;

import com.tuluwario.cropleaf.data.Library;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;

/** assets/model_info.json, written by the training script next to the model. */
public class ModelInfo {
    public String version;
    public String modelFile;
    public int inputSize, features, hidden, prototypes;
    public String headFile, featureName;
    public String[] classes;
    public float temperature, minConfidence, minSimilarity, minCropShare;
    public float minBrightness, maxBrightness, minSharpness;
    public String summary;

    private static ModelInfo instance;

    public static synchronized ModelInfo get(Context c) {
        if (instance != null) return instance;
        try {
            JSONObject o = new JSONObject(Library.readAsset(c, "model_info.json"));
            ModelInfo m = new ModelInfo();
            m.version = o.getString("version");
            m.modelFile = o.getString("model_file");
            m.inputSize = o.getInt("input_size");
            m.headFile = o.getString("head_file");
            m.featureName = o.getString("feature_name");
            m.features = o.getInt("features");
            m.hidden = o.getInt("hidden");
            m.prototypes = o.getInt("prototypes");
            JSONArray a = o.getJSONArray("classes");
            m.classes = new String[a.length()];
            for (int i = 0; i < a.length(); i++) m.classes[i] = a.getString(i);
            m.temperature = (float) o.getDouble("temperature");
            JSONObject t = o.getJSONObject("thresholds");
            m.minConfidence = (float) t.getDouble("min_confidence");
            m.minSimilarity = (float) t.getDouble("min_similarity");
            m.minCropShare = (float) t.getDouble("min_crop_share");
            JSONObject q = o.getJSONObject("quality");
            m.minBrightness = (float) q.getDouble("min_brightness");
            m.maxBrightness = (float) q.getDouble("max_brightness");
            m.minSharpness = (float) q.getDouble("min_sharpness");
            m.summary = o.optString("summary");
            instance = m;
            return m;
        } catch (IOException | JSONException e) {
            throw new IllegalStateException("model_info.json is missing or broken", e);
        }
    }
}
