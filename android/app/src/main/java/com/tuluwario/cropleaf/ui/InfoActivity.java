package com.tuluwario.cropleaf.ui;

import android.os.Bundle;
import android.widget.LinearLayout;

import androidx.annotation.Nullable;

import com.tuluwario.cropleaf.R;

import java.util.Arrays;

public class InfoActivity extends BaseActivity {
    @Override
    protected void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        LinearLayout page = page();
        section(page, R.string.tips_title, R.array.photo_tips);
        section(page, R.string.info_scout_title, R.array.info_scout);
        section(page, R.string.info_hygiene_title, R.array.info_hygiene);
        section(page, R.string.info_expert_title, R.array.info_expert);
        section(page, R.string.info_safety_title, R.array.info_safety);
    }

    private void section(LinearLayout page, int title, int lines) {
        Ui.section(page, getString(title), Arrays.asList(getResources().getStringArray(lines)));
    }
}
