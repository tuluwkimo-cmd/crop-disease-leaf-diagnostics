package com.tuluwario.cropleaf.ui;

import android.content.Intent;
import android.os.Bundle;
import android.widget.CheckBox;
import android.widget.LinearLayout;

import androidx.annotation.Nullable;

import com.tuluwario.cropleaf.R;
import com.tuluwario.cropleaf.data.Library;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Narrowing down by what the farmer can see, without a photo. */
public class IdentifyActivity extends BaseActivity {
    private final Set<String> ticked = new LinkedHashSet<>();
    private String crop;
    private LinearLayout matches;

    @Override
    protected void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        start();
    }

    private void start() {
        ticked.clear();
        LinearLayout page = page();
        Ui.h1(page, getString(R.string.which_crop));
        Ui.button(page, getString(R.string.crop_coffee), v -> signs("coffee"));
        Ui.button(page, getString(R.string.crop_bean), v -> signs("bean"));
        Ui.soft(page, getString(R.string.identify_hint));
    }

    private void signs(String chosen) {
        crop = chosen;
        LinearLayout page = page();
        Ui.h2(page, getString(R.string.tick_signs));
        Set<String> all = new LinkedHashSet<>();
        for (Library.Entry e : Library.all(this)) if (e.crop.equals(crop)) all.addAll(e.signs);
        LinearLayout card = Ui.card(page);
        for (String sign : all) {
            CheckBox box = new CheckBox(this);
            box.setText(sign);
            box.setMinHeight(Ui.dp(this, 48));
            box.setOnCheckedChangeListener((b, on) -> {
                if (on) ticked.add(sign);
                else ticked.remove(sign);
                showMatches();
            });
            card.addView(box);
        }
        matches = new LinearLayout(this);
        matches.setOrientation(LinearLayout.VERTICAL);
        page.addView(matches);
        Ui.outlined(page, getString(R.string.change_crop), v -> start());
    }

    private int score(Library.Entry e) {
        int n = 0;
        for (String s : e.signs) if (ticked.contains(s)) n++;
        return n;
    }

    private void showMatches() {
        matches.removeAllViews();
        if (ticked.isEmpty()) return;
        List<Library.Entry> found = new ArrayList<>();
        for (Library.Entry e : Library.all(this)) if (e.crop.equals(crop) && score(e) > 0) found.add(e);
        Collections.sort(found, (a, b) -> score(b) - score(a));
        Ui.h2(matches, getString(R.string.possible_title));
        for (Library.Entry e : found) {
            Ui.row(matches, e.photos.isEmpty() ? null : assetImage(e.photos.get(0), 160), e.name,
                    getString(R.string.signs_match, score(e), ticked.size()),
                    v -> startActivity(new Intent(this, DiseaseActivity.class).putExtra("key", e.key)));
        }
        Ui.banner(matches, getString(R.string.identify_warning), R.color.warn_bg, R.color.warn_text);
    }
}
