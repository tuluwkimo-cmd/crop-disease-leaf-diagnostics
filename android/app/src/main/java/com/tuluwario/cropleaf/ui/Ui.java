package com.tuluwario.cropleaf.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.view.ContextThemeWrapper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.ColorRes;
import androidx.annotation.DrawableRes;
import androidx.annotation.StyleRes;
import androidx.core.content.ContextCompat;
import androidx.core.widget.TextViewCompat;

import com.google.android.material.button.MaterialButton;
import com.tuluwario.cropleaf.R;

import java.util.List;

/** The few building blocks every screen is made from, so they all look alike. */
final class Ui {
    static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    private static LinearLayout.LayoutParams wide(Context c, int bottomDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.bottomMargin = dp(c, bottomDp);
        return p;
    }

    static LinearLayout card(ViewGroup parent) {
        Context c = parent.getContext();
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackgroundResource(R.drawable.card);
        l.setElevation(dp(c, 2));
        int p = dp(c, 14);
        l.setPadding(p, p, p, p);
        parent.addView(l, wide(c, 10));
        return l;
    }

    static TextView text(ViewGroup parent, CharSequence value, @StyleRes int style) {
        Context c = parent.getContext();
        TextView t = new TextView(c);
        TextViewCompat.setTextAppearance(t, style);
        t.setText(value);
        t.setLineSpacing(0, 1.15f);
        parent.addView(t, wide(c, 4));
        return t;
    }

    static TextView h1(ViewGroup p, CharSequence s) {
        return text(p, s, R.style.Text_Title);
    }

    static TextView h2(ViewGroup p, CharSequence s) {
        return text(p, s, R.style.Text_Heading);
    }

    static TextView body(ViewGroup p, CharSequence s) {
        return text(p, s, R.style.Text_Body);
    }

    static TextView soft(ViewGroup p, CharSequence s) {
        return text(p, s, R.style.Text_Soft);
    }

    /** A card with a heading and a bulleted list. Nothing is added for an empty list. */
    static void section(ViewGroup parent, CharSequence title, List<String> lines) {
        if (lines == null || lines.isEmpty()) return;
        LinearLayout card = card(parent);
        h2(card, title);
        for (String line : lines) body(card, "\u2022  " + line);
    }

    static void section(ViewGroup parent, CharSequence title, CharSequence text) {
        LinearLayout card = card(parent);
        h2(card, title);
        body(card, text);
    }

    static TextView banner(ViewGroup parent, CharSequence value, @ColorRes int background, @ColorRes int color) {
        Context c = parent.getContext();
        TextView t = body(parent, value);
        t.setBackgroundColor(ContextCompat.getColor(c, background));
        t.setTextColor(ContextCompat.getColor(c, color));
        int p = dp(c, 12);
        t.setPadding(p, p, p, p);
        ((LinearLayout.LayoutParams) t.getLayoutParams()).bottomMargin = dp(c, 10);
        return t;
    }

    static MaterialButton button(ViewGroup parent, CharSequence label, View.OnClickListener onClick) {
        Context c = parent.getContext();
        MaterialButton b = new MaterialButton(c);
        b.setText(label);
        b.setMinHeight(dp(c, 52));
        b.setOnClickListener(onClick);
        parent.addView(b, wide(c, 4));
        return b;
    }

    static MaterialButton outlined(ViewGroup parent, CharSequence label, View.OnClickListener onClick) {
        Context c = parent.getContext();
        MaterialButton b = new MaterialButton(new ContextThemeWrapper(c, R.style.AppTheme), null,
                com.google.android.material.R.attr.materialButtonOutlinedStyle);
        b.setText(label);
        b.setMinHeight(dp(c, 48));
        b.setOnClickListener(onClick);
        parent.addView(b, wide(c, 4));
        return b;
    }

    static ImageView image(ViewGroup parent, Bitmap bitmap, int maxHeightDp) {
        Context c = parent.getContext();
        ImageView v = new ImageView(c);
        v.setImageBitmap(bitmap);
        v.setAdjustViewBounds(true);
        v.setMaxHeight(dp(c, maxHeightDp));
        v.setScaleType(ImageView.ScaleType.FIT_CENTER);
        parent.addView(v, wide(c, 8));
        return v;
    }

    static ImageView image(ViewGroup parent, @DrawableRes int res, int maxHeightDp) {
        ImageView v = image(parent, (Bitmap) null, maxHeightDp);
        v.setImageResource(res);
        return v;
    }

    /** A row with a picture on the left and two lines of text, used by lists. */
    static LinearLayout row(ViewGroup parent, Bitmap picture, CharSequence title, CharSequence detail,
                            View.OnClickListener onClick) {
        Context c = parent.getContext();
        LinearLayout l = card(parent);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        if (picture != null) {
            ImageView v = new ImageView(c);
            v.setImageBitmap(picture);
            v.setScaleType(ImageView.ScaleType.CENTER_CROP);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(c, 68), dp(c, 68));
            p.rightMargin = dp(c, 12);
            l.addView(v, p);
        }
        LinearLayout column = new LinearLayout(c);
        column.setOrientation(LinearLayout.VERTICAL);
        l.addView(column, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        h2(column, title);
        if (detail != null) soft(column, detail);
        l.setOnClickListener(onClick);
        l.setFocusable(true);
        return l;
    }
}
