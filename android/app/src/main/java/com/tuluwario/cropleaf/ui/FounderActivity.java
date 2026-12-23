package com.tuluwario.cropleaf.ui;

import android.os.Bundle;
import android.widget.LinearLayout;

import androidx.annotation.Nullable;

import com.tuluwario.cropleaf.R;

public class FounderActivity extends BaseActivity {
    @Override
    protected void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        LinearLayout page = page();
        Ui.image(page, R.drawable.founder, 480).setContentDescription(getString(R.string.founder_name));
        Ui.h1(page, getString(R.string.founder_name));
        Ui.soft(page, getString(R.string.founder_role));
        Ui.section(page, getString(R.string.bio_title), getString(R.string.founder_bio));
        Ui.section(page, getString(R.string.interests_title), getString(R.string.founder_interests));
        Ui.section(page, getString(R.string.message_title), getString(R.string.founder_message));
        Ui.section(page, getString(R.string.earlier_title), getString(R.string.earlier_work));
        Ui.outlined(page, getString(R.string.telegram), v -> AboutActivity.openTelegram(this));
    }
}
