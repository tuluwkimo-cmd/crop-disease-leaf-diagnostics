package com.tuluwario.cropleaf.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.tuluwario.cropleaf.R;
import com.tuluwario.cropleaf.data.Db;
import com.tuluwario.cropleaf.data.Diagnosis;

import java.util.List;

/** Dashboard. Rebuilt on every return so names and history are current. */
public class MainActivity extends BaseActivity {

    @Override
    protected void onResume() {
        super.onResume();
        build();
    }

    private void build() {
        LinearLayout page = page();

        LinearLayout hello = Ui.card(page);
        hello.setOrientation(LinearLayout.HORIZONTAL);
        hello.setGravity(Gravity.CENTER_VERTICAL);
        ImageView mark = new ImageView(this);
        mark.setImageResource(R.drawable.emblem);
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(Ui.dp(this, 64), Ui.dp(this, 64));
        mp.rightMargin = Ui.dp(this, 12);
        hello.addView(mark, mp);
        LinearLayout words = new LinearLayout(this);
        words.setOrientation(LinearLayout.VERTICAL);
        hello.addView(words, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        String name = prefs().getString("name", "");
        Ui.h1(words, name.isEmpty() ? getString(R.string.welcome) : getString(R.string.welcome_name, name));
        Ui.soft(words, getString(R.string.tagline));

        Ui.button(page, getString(R.string.scan_leaf), v -> open(ScanActivity.class))
                .setIconResource(R.drawable.ic_camera);

        LinearLayout first = tileRow(page);
        tile(first, R.drawable.ic_search, R.string.identify_title, () -> open(IdentifyActivity.class));
        tile(first, R.drawable.ic_book, R.string.library_title, () -> open(LibraryActivity.class));
        LinearLayout second = tileRow(page);
        tile(second, R.drawable.ic_history, R.string.history_title, () -> open(HistoryActivity.class));
        tile(second, R.drawable.ic_star, R.string.saved_title,
                () -> startActivity(new Intent(this, HistoryActivity.class).putExtra("saved", true)));
        LinearLayout third = tileRow(page);
        tile(third, R.drawable.ic_info, R.string.info_title, () -> open(InfoActivity.class));
        tile(third, R.drawable.ic_person, R.string.about_title, () -> open(AboutActivity.class));

        Ui.outlined(page, getString(R.string.data_title), v -> open(DataActivity.class));

        List<Diagnosis> recent = Db.get(this).all(false);
        Ui.h2(page, getString(R.string.recent));
        if (recent.isEmpty()) Ui.soft(page, getString(R.string.no_history));
        for (int i = 0; i < Math.min(3, recent.size()); i++) HistoryActivity.addRow(page, recent.get(i));
    }

    private void open(Class<?> screen) {
        startActivity(new Intent(this, screen));
    }

    private LinearLayout tileRow(LinearLayout page) {
        LinearLayout row = new LinearLayout(this);
        page.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        return row;
    }

    private void tile(LinearLayout row, int icon, int label, Runnable action) {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER);
        tile.setBackgroundResource(R.drawable.card);
        tile.setElevation(Ui.dp(this, 2));
        tile.setMinimumHeight(Ui.dp(this, 96));
        int p = Ui.dp(this, 10);
        tile.setPadding(p, p, p, p);
        ImageView image = new ImageView(this);
        image.setImageResource(icon);
        tile.addView(image, new LinearLayout.LayoutParams(Ui.dp(this, 36), Ui.dp(this, 36)));
        TextView text = Ui.body(tile, getString(label));
        text.setGravity(Gravity.CENTER);
        tile.setOnClickListener(v -> action.run());
        tile.setFocusable(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1);
        lp.setMargins(Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3));
        row.addView(tile, lp);
    }
}
