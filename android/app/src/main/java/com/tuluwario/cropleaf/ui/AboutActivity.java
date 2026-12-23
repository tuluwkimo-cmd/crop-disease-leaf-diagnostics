package com.tuluwario.cropleaf.ui;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.annotation.Nullable;

import com.tuluwario.cropleaf.R;
import com.tuluwario.cropleaf.data.Library;
import com.tuluwario.cropleaf.ml.ModelInfo;

public class AboutActivity extends BaseActivity {

    static void openTelegram(Context c) {
        try {
            c.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/T_warkim")));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(c, "@T_warkim", Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        LinearLayout page = page();
        Ui.image(page, R.drawable.logo, 240).setContentDescription(getString(R.string.app_name));
        Ui.body(page, getString(R.string.statement));

        Ui.section(page, getString(R.string.mission_title), getString(R.string.mission));
        Ui.section(page, getString(R.string.project_title), getString(R.string.project));

        LinearLayout founder = Ui.card(page);
        Ui.h2(founder, getString(R.string.founder_name));
        Ui.soft(founder, getString(R.string.founder_role));
        Ui.button(founder, getString(R.string.founder_title),
                v -> startActivity(new Intent(this, FounderActivity.class)));
        Ui.outlined(founder, getString(R.string.telegram), v -> openTelegram(this));

        LinearLayout crops = Ui.card(page);
        Ui.h2(crops, getString(R.string.supported_title));
        for (Library.Entry e : Library.all(this)) Ui.body(crops, "\u2022  " + e.title());

        Ui.section(page, getString(R.string.limits_title), ModelInfo.get(this).summary
                + "\n\n" + getString(R.string.limits));
        Ui.section(page, getString(R.string.privacy_title), getString(R.string.privacy));
        Ui.section(page, getString(R.string.credits_title), getString(R.string.credits));

        String version = "";
        try {
            version = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException ignored) {
            // Our own package is always found.
        }
        Ui.soft(page, getString(R.string.version_label, version, ModelInfo.get(this).version));
    }
}
