package com.tuluwario.cropleaf.ui;

import android.content.ClipData;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.FileProvider;

import com.google.android.material.button.MaterialButton;
import com.tuluwario.cropleaf.R;
import com.tuluwario.cropleaf.data.Db;
import com.tuluwario.cropleaf.data.Diagnosis;
import com.tuluwario.cropleaf.data.Library;
import com.tuluwario.cropleaf.ml.Decision;
import com.tuluwario.cropleaf.ml.QualityCheck;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/** One result: what the app thinks, how sure it is, and what to do next. */
public class ResultActivity extends BaseActivity {
    private Diagnosis d;
    private EditText notes;

    @Override
    protected void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        d = Db.get(this).byId(getIntent().getLongExtra("id", -1));
        if (d == null) {
            finish();
            return;
        }
        build();
    }

    @Override
    protected void onPause() {
        keepNotes();
        super.onPause();
    }

    private void keepNotes() {
        if (d == null || notes == null) return;
        String value = notes.getText().toString().trim();
        if (!value.equals(d.notes)) {
            d.notes = value;
            Db.get(this).update(d);
        }
    }

    static String percent(float v) {
        return Math.round(v * 100) + "%";
    }

    /** Short name of a record for lists. */
    static String heading(android.content.Context c, Diagnosis d) {
        if (d.status.equals(Diagnosis.UNSUPPORTED)) return c.getString(R.string.cannot_judge);
        Library.Entry e = Library.byKey(c, d.classKey);
        String name = e == null ? d.classKey : e.title();
        return d.status.equals(Diagnosis.UNCERTAIN) ? c.getString(R.string.not_sure_title, name) : name;
    }

    private String reasons() {
        StringBuilder b = new StringBuilder();
        for (String r : d.reasons.split(",")) {
            int text = 0;
            if (r.equals(Decision.LOW_CONFIDENCE)) text = R.string.why_low;
            else if (r.equals(Decision.UNFAMILIAR)) text = R.string.why_unfamiliar;
            else if (r.equals(Decision.NOT_A_LEAF)) text = R.string.why_not_leaf;
            else if (r.equals(Decision.WRONG_CROP)) text = R.string.why_wrong_crop;
            else if (r.equals(QualityCheck.DARK)) text = R.string.why_dark;
            else if (r.equals(QualityCheck.BRIGHT)) text = R.string.why_bright;
            else if (r.equals(QualityCheck.BLURRY)) text = R.string.why_blurry;
            if (text != 0) b.append("\n\u2022  ").append(getString(text));
        }
        return b.toString();
    }

    private void build() {
        LinearLayout page = page();
        File file = photoFile(this, d.image);
        if (file.isFile()) Ui.image(page, thumbnail(file, 900), 280);
        Ui.soft(page, date(d.createdAt));

        Library.Entry entry = Library.byKey(this, d.classKey);
        boolean sure = d.status.equals(Diagnosis.OK);

        if (d.status.equals(Diagnosis.UNSUPPORTED)) {
            Ui.banner(page, getString(R.string.unsupported_message) + reasons(), R.color.bad_bg, R.color.bad_text);
        } else if (!sure) {
            Ui.banner(page, getString(R.string.uncertain_message) + "\n" + reasons(), R.color.warn_bg, R.color.warn_text);
            LinearLayout card = Ui.card(page);
            Ui.h2(card, getString(R.string.possible_title));
            possibility(card, d.classKey, d.confidence);
            if (d.secondKey != null && !d.secondKey.isEmpty()) possibility(card, d.secondKey, d.secondConfidence);
        } else if (entry != null) {
            LinearLayout card = Ui.card(page);
            Ui.soft(card, getString(R.string.crop_label, entry.cropName));
            Ui.h1(card, entry.name);
            Ui.body(card, getString(R.string.confidence_label, percent(d.confidence)));
            ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
            bar.setProgress(Math.round(d.confidence * 100));
            card.addView(bar);
            Ui.soft(card, getString(R.string.confidence_meaning));
        }

        Ui.banner(page, getString(R.string.disclaimer), R.color.green_pale, R.color.green_dark);

        if (sure && entry != null) {
            Ui.section(page, getString(R.string.about_condition), entry.description);
            Ui.section(page, getString(R.string.symptoms), entry.symptoms);
            Ui.section(page, getString(R.string.prevention), entry.prevention);
            Ui.section(page, getString(R.string.next_steps), entry.nextSteps);
            Ui.outlined(page, getString(R.string.read_more), v -> startActivity(
                    new Intent(this, DiseaseActivity.class).putExtra("key", d.classKey)));
        } else {
            Ui.section(page, getString(R.string.next_steps),
                    java.util.Arrays.asList(getResources().getStringArray(R.array.unsure_steps)));
        }

        MaterialButton save = Ui.button(page, getString(d.saved ? R.string.unsave : R.string.save), null);
        save.setOnClickListener(v -> {
            d.saved = !d.saved;
            Db.get(this).update(d);
            save.setText(d.saved ? R.string.unsave : R.string.save);
        });

        LinearLayout mine = Ui.card(page);
        Ui.h2(mine, getString(R.string.notes_title));
        notes = new EditText(this);
        notes.setHint(R.string.notes_hint);
        notes.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        notes.setMinLines(2);
        notes.setText(d.notes);
        mine.addView(notes);

        Ui.h2(mine, getString(R.string.verify_title));
        RadioGroup group = new RadioGroup(this);
        String[] values = {Diagnosis.UNVERIFIED, Diagnosis.CONFIRMED, Diagnosis.DISPUTED};
        int[] labels = {R.string.verify_none, R.string.verify_yes, R.string.verify_no};
        for (int i = 0; i < values.length; i++) {
            RadioButton b = new RadioButton(this);
            b.setId(View.generateViewId());
            b.setText(labels[i]);
            b.setTag(values[i]);
            group.addView(b);
            if (values[i].equals(d.verification)) group.check(b.getId());
        }
        group.setOnCheckedChangeListener((g, id) -> {
            d.verification = (String) g.findViewById(id).getTag();
            Db.get(this).update(d);
        });
        mine.addView(group);

        Ui.outlined(page, getString(R.string.ask_expert), v -> new AlertDialog.Builder(this)
                .setTitle(R.string.ask_expert)
                .setMessage(R.string.share_consent)
                .setPositiveButton(R.string.share, (x, y) -> share())
                .setNegativeButton(android.R.string.cancel, null)
                .show());
        Ui.outlined(page, getString(R.string.scan_again), v -> {
            startActivity(new Intent(this, ScanActivity.class));
            finish();
        });
        Ui.outlined(page, getString(R.string.delete), v -> new AlertDialog.Builder(this)
                .setMessage(R.string.delete_one)
                .setPositiveButton(R.string.delete, (x, y) -> {
                    Db.get(this).delete(d);
                    notes = null;
                    finish();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show());
        Ui.soft(page, getString(R.string.model_label, d.modelVersion));
    }

    private void possibility(LinearLayout card, String key, float confidence) {
        Library.Entry e = Library.byKey(this, key);
        if (e == null) return;
        Ui.outlined(card, e.title() + "  (" + percent(confidence) + ")",
                v -> startActivity(new Intent(this, DiseaseActivity.class).putExtra("key", key)));
    }

    /** The user picks who receives it; nothing leaves the phone otherwise. */
    private void share() {
        keepNotes();
        try {
            File dir = new File(getCacheDir(), "share");
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
            File copy = new File(dir, "leaf.jpg");
            try (InputStream in = new FileInputStream(photoFile(this, d.image));
                 OutputStream out = new FileOutputStream(copy)) {
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            }
            Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".files", copy);
            String message = getString(R.string.share_text, heading(this, d), percent(d.confidence),
                    date(d.createdAt), d.notes.isEmpty() ? "-" : d.notes);
            Intent send = new Intent(Intent.ACTION_SEND)
                    .setType("image/jpeg")
                    .putExtra(Intent.EXTRA_STREAM, uri)
                    .putExtra(Intent.EXTRA_TEXT, message)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            send.setClipData(ClipData.newRawUri("leaf", uri));
            startActivity(Intent.createChooser(send, getString(R.string.ask_expert)));
        } catch (IOException e) {
            Toast.makeText(this, R.string.share_failed, Toast.LENGTH_LONG).show();
        }
    }
}
