package com.tuluwario.cropleaf.ui;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Matrix;
import android.graphics.RectF;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.core.content.FileProvider;

import com.tuluwario.cropleaf.R;
import com.tuluwario.cropleaf.data.Db;
import com.tuluwario.cropleaf.data.Diagnosis;
import com.tuluwario.cropleaf.ml.Classifier;
import com.tuluwario.cropleaf.ml.Decision;
import com.tuluwario.cropleaf.ml.ImagePrep;

import java.io.File;
import java.util.UUID;

/** Choose the crop, take or pick a photo, frame the leaf, analyse. */
public class ScanActivity extends BaseActivity {
    private static final String[] CROPS = {"coffee", "bean", Decision.ANY};

    private String crop = "coffee";
    private Bitmap photo;
    private RectF selection;
    private CropView cropView;
    private boolean busy;

    private ActivityResultLauncher<Uri> camera;
    private ActivityResultLauncher<PickVisualMediaRequest> gallery;

    @Override
    protected void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        camera = registerForActivityResult(new ActivityResultContracts.TakePicture(), taken -> {
            if (taken) load(Uri.fromFile(captureFile()));
        });
        gallery = registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
            if (uri != null) load(uri);
        });
        crop = prefs().getString("crop", "coffee");
        if (state != null) {
            // Low-memory phones may close the app while the camera is open.
            crop = state.getString("crop", crop);
            selection = state.getParcelable("selection");
            if (state.getBoolean("has_photo") && workFile().isFile()) {
                photo = thumbnail(workFile(), ImagePrep.MAX_SIDE);
            }
        }
        build();
        if (state == null) openShared(getIntent());
    }

    /** A photo shared into the app. Only content:// addresses, never a path to our own files. */
    private void openShared(Intent intent) {
        if (!Intent.ACTION_SEND.equals(intent.getAction())) return;
        Uri uri = intent.getParcelableExtra(Intent.EXTRA_STREAM);
        if (uri != null && "content".equals(uri.getScheme())
                && !(getPackageName() + ".files").equals(uri.getAuthority())) {
            crop = Decision.ANY;   // the sharer was not asked which crop it is
            load(uri);
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putString("crop", crop);
        out.putBoolean("has_photo", photo != null);
        if (cropView != null) out.putParcelable("selection", cropView.selection());
    }

    private File cacheDir(String name) {
        File dir = new File(getCacheDir(), name);
        //noinspection ResultOfMethodCallIgnored
        dir.mkdirs();
        return dir;
    }

    private File captureFile() {
        return new File(cacheDir("capture"), "camera.jpg");
    }

    private File workFile() {
        return new File(cacheDir("capture"), "work.jpg");
    }

    private void build() {
        cropView = null;
        if (photo == null) {
            buildStart();
        } else {
            buildPreview();
        }
    }

    private void buildStart() {
        LinearLayout page = page();
        LinearLayout which = Ui.card(page);
        Ui.h2(which, getString(R.string.which_crop));
        RadioGroup group = new RadioGroup(this);
        int[] labels = {R.string.crop_coffee, R.string.crop_bean, R.string.crop_unsure};
        for (int i = 0; i < CROPS.length; i++) {
            RadioButton b = new RadioButton(this);
            b.setId(View.generateViewId());
            b.setText(labels[i]);
            b.setTag(CROPS[i]);
            b.setMinHeight(Ui.dp(this, 44));
            group.addView(b);
            if (CROPS[i].equals(crop)) group.check(b.getId());
        }
        group.setOnCheckedChangeListener((g, id) -> {
            crop = (String) g.findViewById(id).getTag();
            prefs().edit().putString("crop", crop).apply();
        });
        which.addView(group);

        LinearLayout tips = Ui.card(page);
        Ui.h2(tips, getString(R.string.tips_title));
        for (String tip : getResources().getStringArray(R.array.photo_tips)) Ui.body(tips, "\u2022  " + tip);

        Ui.button(page, getString(R.string.take_photo), v -> takePhoto()).setIconResource(R.drawable.ic_camera);
        Ui.outlined(page, getString(R.string.choose_photo), v -> pick());
        Ui.soft(page, getString(R.string.why_camera));
    }

    private void takePhoto() {
        File f = captureFile();
        //noinspection ResultOfMethodCallIgnored
        f.delete();
        try {
            camera.launch(FileProvider.getUriForFile(this, getPackageName() + ".files", f));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, R.string.no_camera, Toast.LENGTH_LONG).show();
        }
    }

    private void pick() {
        gallery.launch(new PickVisualMediaRequest.Builder()
                .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                .build());
    }

    private void load(Uri uri) {
        WORK.execute(() -> {
            try {
                Bitmap b = ImagePrep.decode(getApplicationContext(), uri, ImagePrep.MAX_SIDE);
                ImagePrep.saveJpeg(b, workFile());
                runOnUiThread(() -> {
                    photo = b;
                    selection = null;
                    if (!isFinishing()) build();
                });
            } catch (Exception | OutOfMemoryError e) {
                runOnUiThread(() -> Toast.makeText(this, R.string.bad_image, Toast.LENGTH_LONG).show());
            }
        });
    }

    private void buildPreview() {
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 10);
        column.setPadding(p, p, p, p);
        Ui.body(column, getString(R.string.frame_leaf));
        cropView = new CropView(this);
        cropView.setPhoto(photo, selection);
        column.addView(cropView, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        ProgressBar progress = new ProgressBar(this);
        progress.setVisibility(View.GONE);
        column.addView(progress);
        Ui.button(column, getString(R.string.analyse), v -> {
            if (busy) return;
            busy = true;
            progress.setVisibility(View.VISIBLE);
            analyse(cropView.selection(), progress);
        });
        LinearLayout row = new LinearLayout(this);
        column.addView(row);
        half(row, getString(R.string.rotate), v -> {
            Matrix m = new Matrix();
            m.postRotate(90);
            photo = Bitmap.createBitmap(photo, 0, 0, photo.getWidth(), photo.getHeight(), m, true);
            selection = null;
            try {
                ImagePrep.saveJpeg(photo, workFile());
            } catch (Exception ignored) {
                // The rotated photo is still in memory; only restoring after a restart is lost.
            }
            build();
        });
        half(row, getString(R.string.retake), v -> {
            photo = null;
            selection = null;
            build();
        });
        half(row, getString(R.string.replace), v -> pick());
        setContentView(column);
    }

    private void half(LinearLayout row, String label, View.OnClickListener action) {
        LinearLayout holder = new LinearLayout(this);
        holder.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        p.setMargins(Ui.dp(this, 2), 0, Ui.dp(this, 2), 0);
        row.addView(holder, p);
        Ui.outlined(holder, label, action);
    }

    private void analyse(RectF area, ProgressBar progress) {
        Bitmap source = photo;
        String chosen = crop;
        WORK.execute(() -> {
            try {
                Bitmap leaf = CropView.crop(source, area);
                Classifier model = Classifier.get(getApplicationContext());
                String file = UUID.randomUUID() + ".jpg";
                File stored = photoFile(this, file);
                ImagePrep.saveJpeg(leaf, stored);
                // Analyse the stored copy, so the saved record can always be reproduced.
                Decision result = model.diagnose(thumbnail(stored, ImagePrep.MAX_SIDE), chosen);

                Diagnosis d = new Diagnosis();
                d.createdAt = System.currentTimeMillis();
                d.image = file;
                d.cropChoice = chosen;
                d.status = result.status;
                d.classKey = result.topKey;
                d.confidence = result.topConfidence;
                d.secondKey = result.secondKey;
                d.secondConfidence = result.secondConfidence;
                d.reasons = result.reasons;
                d.modelVersion = com.tuluwario.cropleaf.ml.ModelInfo.get(this).version;
                long id = Db.get(this).insert(d);
                runOnUiThread(() -> {
                    busy = false;
                    startActivity(new Intent(this, ResultActivity.class).putExtra("id", id));
                    finish();
                });
            } catch (Exception | OutOfMemoryError e) {
                android.util.Log.e("Scan", "analysis failed: " + e.getClass().getSimpleName());
                runOnUiThread(() -> {
                    busy = false;
                    progress.setVisibility(View.GONE);
                    Toast.makeText(this, R.string.analysis_failed, Toast.LENGTH_LONG).show();
                });
            }
        });
    }
}
