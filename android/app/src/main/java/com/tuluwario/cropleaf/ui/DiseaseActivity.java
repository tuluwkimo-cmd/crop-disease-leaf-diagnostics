package com.tuluwario.cropleaf.ui;

import android.os.Bundle;
import android.widget.LinearLayout;

import androidx.annotation.Nullable;

import com.tuluwario.cropleaf.R;
import com.tuluwario.cropleaf.data.Library;

public class DiseaseActivity extends BaseActivity {
    @Override
    protected void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        Library.Entry e = Library.byKey(this, getIntent().getStringExtra("key"));
        if (e == null) {
            finish();
            return;
        }
        setTitle(e.cropName);
        LinearLayout page = page();
        Ui.h1(page, e.name);
        if (!e.scientific.isEmpty()) Ui.soft(page, e.scientific);
        Ui.soft(page, e.kind);
        for (String photo : e.photos) Ui.image(page, assetImage(photo, 900), 220);
        if (!e.photos.isEmpty()) Ui.soft(page, getString(R.string.photo_credit));
        Ui.section(page, getString(R.string.about_condition), e.description);
        Ui.section(page, getString(R.string.symptoms), e.symptoms);
        if (!e.confusedWith.isEmpty()) Ui.section(page, getString(R.string.confused_with), e.confusedWith);
        Ui.section(page, getString(R.string.conditions), e.conditions);
        Ui.section(page, getString(R.string.prevention), e.prevention);
        Ui.section(page, getString(R.string.practices), e.practices);
        Ui.section(page, getString(R.string.next_steps), e.nextSteps);
        Ui.banner(page, getString(R.string.no_dosage), R.color.warn_bg, R.color.warn_text);
        Ui.section(page, getString(R.string.sources), e.sources);
    }
}
