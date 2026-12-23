package com.tuluwario.cropleaf.ui;

import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import androidx.annotation.Nullable;

import com.tuluwario.cropleaf.R;
import com.tuluwario.cropleaf.data.Db;
import com.tuluwario.cropleaf.data.Diagnosis;

/** Two photos side by side, older on the left, to see how a leaf or plant has changed. */
public class CompareActivity extends BaseActivity {
    @Override
    protected void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        Diagnosis a = Db.get(this).byId(getIntent().getLongExtra("a", -1));
        Diagnosis b = Db.get(this).byId(getIntent().getLongExtra("b", -1));
        if (a == null || b == null) {
            finish();
            return;
        }
        if (a.createdAt > b.createdAt) {
            Diagnosis t = a;
            a = b;
            b = t;
        }
        LinearLayout page = page();
        Ui.soft(page, getString(R.string.compare_hint));
        LinearLayout row = new LinearLayout(this);
        page.addView(row);
        column(row, a);
        column(row, b);
    }

    private void column(LinearLayout row, Diagnosis d) {
        LinearLayout holder = new LinearLayout(this);
        holder.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        p.setMargins(Ui.dp(this, 3), 0, Ui.dp(this, 3), 0);
        row.addView(holder, p);
        LinearLayout card = Ui.card(holder);
        Ui.image(card, thumbnail(photoFile(this, d.image), 500), 220);
        Ui.soft(card, date(d.createdAt));
        Ui.h2(card, ResultActivity.heading(this, d));
        if (d.status.equals(Diagnosis.OK)) Ui.body(card, ResultActivity.percent(d.confidence));
        Ui.soft(card, d.notes.isEmpty() ? getString(R.string.no_notes) : d.notes);
    }
}
