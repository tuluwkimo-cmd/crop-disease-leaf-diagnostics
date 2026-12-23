package com.tuluwario.cropleaf.ui;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.annotation.Nullable;

import com.tuluwario.cropleaf.R;
import com.tuluwario.cropleaf.data.Db;
import com.tuluwario.cropleaf.data.Diagnosis;

import java.util.ArrayList;
import java.util.List;

/** All records, or only saved ones. Two records can be picked to compare. */
public class HistoryActivity extends BaseActivity {
    private static final int PAGE = 30;
    private boolean savedOnly, comparing;
    private final List<Long> picked = new ArrayList<>();
    private int shown = PAGE;

    @Override
    protected void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        savedOnly = getIntent().getBooleanExtra("saved", false);
        if (savedOnly) setTitle(R.string.saved_title);
    }

    @Override
    protected void onResume() {
        super.onResume();
        build();
    }

    static LinearLayout addRow(LinearLayout page, Diagnosis d) {
        Context c = page.getContext();
        return Ui.row(page, thumbnail(photoFile(c, d.image), 140), ResultActivity.heading(c, d), detail(c, d),
                v -> c.startActivity(new Intent(c, ResultActivity.class).putExtra("id", d.id)));
    }

    private static String detail(Context c, Diagnosis d) {
        StringBuilder b = new StringBuilder(date(d.createdAt));
        if (d.status.equals(Diagnosis.OK)) b.append("  -  ").append(ResultActivity.percent(d.confidence));
        if (d.saved) b.append("  \u2605");
        if (!d.notes.isEmpty()) b.append('\n').append(d.notes);
        return b.toString();
    }

    private void build() {
        LinearLayout page = page();
        List<Diagnosis> all = Db.get(this).all(savedOnly);
        if (all.isEmpty()) {
            Ui.body(page, getString(savedOnly ? R.string.no_saved : R.string.no_history));
            return;
        }
        if (comparing) {
            Ui.banner(page, getString(R.string.compare_pick), R.color.green_pale, R.color.green_dark);
        }
        if (all.size() > 1) {
            Ui.outlined(page, getString(comparing ? android.R.string.cancel : R.string.compare_title), v -> {
                comparing = !comparing;
                picked.clear();
                build();
            });
        }
        for (int i = 0; i < Math.min(shown, all.size()); i++) {
            Diagnosis d = all.get(i);
            LinearLayout row = addRow(page, d);
            if (!comparing) continue;
            if (picked.contains(d.id)) row.setAlpha(0.5f);
            row.setOnClickListener(v -> {
                if (picked.contains(d.id)) {
                    picked.remove(d.id);
                    v.setAlpha(1f);
                    return;
                }
                picked.add(d.id);
                v.setAlpha(0.5f);
                if (picked.size() == 2) {
                    startActivity(new Intent(this, CompareActivity.class)
                            .putExtra("a", picked.get(0)).putExtra("b", picked.get(1)));
                    comparing = false;
                    picked.clear();
                } else {
                    Toast.makeText(this, R.string.compare_one_more, Toast.LENGTH_SHORT).show();
                }
            });
        }
        if (all.size() > shown) {
            Ui.outlined(page, getString(R.string.show_more), v -> {
                shown += PAGE;
                build();
            });
        }
    }
}
