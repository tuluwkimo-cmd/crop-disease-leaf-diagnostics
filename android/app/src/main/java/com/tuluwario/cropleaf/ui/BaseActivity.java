package com.tuluwario.cropleaf.ui;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.view.MenuItem;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AppCompatActivity;

import com.tuluwario.cropleaf.data.Db;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.text.DateFormat;
import java.util.Date;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public abstract class BaseActivity extends AppCompatActivity {
    /** One background thread for decoding, inference and backup. */
    protected static final ExecutorService WORK = Executors.newSingleThreadExecutor();

    @Override
    protected void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        ActionBar bar = getSupportActionBar();
        if (bar != null) bar.setDisplayHomeAsUpEnabled(!(this instanceof MainActivity));
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    /** A scrolling page; returns the column to add views to. */
    protected LinearLayout page() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 12);
        column.setPadding(p, p, p, p);
        scroll.addView(column);
        setContentView(scroll);
        return column;
    }

    protected SharedPreferences prefs() {
        return getSharedPreferences("app", MODE_PRIVATE);
    }

    static String date(long millis) {
        return DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(new Date(millis));
    }

    static File photoFile(Context c, String name) {
        return new File(Db.photoDir(c), name);
    }

    static Bitmap thumbnail(File file, int target) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file.getPath(), o);
        o.inSampleSize = 1;
        while (Math.max(o.outWidth, o.outHeight) / (o.inSampleSize * 2) >= target) o.inSampleSize *= 2;
        o.inJustDecodeBounds = false;
        return BitmapFactory.decodeFile(file.getPath(), o);
    }

    Bitmap assetImage(String path, int target) {
        try (InputStream in = getAssets().open(path)) {
            BitmapFactory.Options o = new BitmapFactory.Options();
            Bitmap b = BitmapFactory.decodeStream(in, null, o);
            if (b == null || b.getWidth() <= target) return b;
            return Bitmap.createScaledBitmap(b, target, b.getHeight() * target / b.getWidth(), true);
        } catch (IOException e) {
            return null;
        }
    }
}
