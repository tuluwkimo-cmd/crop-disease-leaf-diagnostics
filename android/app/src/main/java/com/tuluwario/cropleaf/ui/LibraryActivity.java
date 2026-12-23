package com.tuluwario.cropleaf.ui;

import android.content.Intent;
import android.os.Bundle;
import android.widget.LinearLayout;

import androidx.annotation.Nullable;

import com.tuluwario.cropleaf.R;
import com.tuluwario.cropleaf.data.Library;

public class LibraryActivity extends BaseActivity {
    @Override
    protected void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        LinearLayout page = page();
        Ui.soft(page, getString(R.string.library_hint));
        String crop = "";
        for (Library.Entry e : Library.all(this)) {
            if (!e.crop.equals(crop)) {
                crop = e.crop;
                Ui.h1(page, e.cropName);
            }
            Ui.row(page, e.photos.isEmpty() ? null : assetImage(e.photos.get(0), 160), e.name, e.kind,
                    v -> startActivity(new Intent(this, DiseaseActivity.class).putExtra("key", e.key)));
        }
    }
}
