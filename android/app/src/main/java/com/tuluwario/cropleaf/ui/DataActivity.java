package com.tuluwario.cropleaf.ui;

import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;

import com.tuluwario.cropleaf.R;
import com.tuluwario.cropleaf.data.Backup;
import com.tuluwario.cropleaf.data.Db;

import java.io.InputStream;
import java.io.OutputStream;

/** The user's name, backup and restore, and deleting everything. */
public class DataActivity extends BaseActivity {
    private EditText name;
    private char[] password;
    private ActivityResultLauncher<String> create;
    private ActivityResultLauncher<String[]> open;

    @Override
    protected void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        create = registerForActivityResult(
                new ActivityResultContracts.CreateDocument("application/octet-stream"), this::backup);
        open = registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
            if (uri != null) askPassword(R.string.restore_password, p -> restore(uri, p));
        });

        LinearLayout page = page();
        LinearLayout you = Ui.card(page);
        Ui.h2(you, getString(R.string.name_title));
        name = new EditText(this);
        name.setSingleLine();
        name.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        name.setHint(R.string.name_hint);
        name.setText(prefs().getString("name", ""));
        you.addView(name);

        LinearLayout safe = Ui.card(page);
        Ui.h2(safe, getString(R.string.backup_title));
        Ui.body(safe, getString(R.string.backup_hint));
        Ui.button(safe, getString(R.string.backup), v -> askPassword(R.string.backup_password, p -> {
            password = p;
            create.launch("leaf-records.cldbackup");
        }));
        Ui.outlined(safe, getString(R.string.restore), v -> open.launch(new String[]{"*/*"}));

        Ui.section(page, getString(R.string.privacy_title), getString(R.string.privacy));
        Ui.outlined(page, getString(R.string.delete_all), v -> new AlertDialog.Builder(this)
                .setMessage(getString(R.string.delete_all_confirm, Db.get(this).count(false)))
                .setPositiveButton(R.string.delete, (a, b) -> {
                    Db.get(this).deleteAll();
                    prefs().edit().clear().apply();
                    name.setText("");
                    toast(getString(R.string.deleted));
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show());
    }

    @Override
    protected void onPause() {
        prefs().edit().putString("name", name.getText().toString().trim()).apply();
        super.onPause();
    }

    private interface PasswordUse {
        void use(char[] password);
    }

    private void askPassword(int message, PasswordUse next) {
        EditText field = new EditText(this);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        new AlertDialog.Builder(this)
                .setMessage(message)
                .setView(field)
                .setPositiveButton(android.R.string.ok, (a, b) -> {
                    if (field.length() < 6) toast(getString(R.string.password_short));
                    else next.use(field.getText().toString().toCharArray());
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void backup(Uri uri) {
        char[] p = password;
        password = null;
        if (uri == null) return;
        if (p == null) {
            toast(getString(R.string.backup_failed));
            return;
        }
        WORK.execute(() -> {
            try (OutputStream out = getContentResolver().openOutputStream(uri, "wt")) {
                int n = Backup.write(getApplicationContext(), out, p);
                toastLater(getString(R.string.backup_done, n));
            } catch (Exception e) {
                toastLater(getString(R.string.backup_failed));
            }
        });
    }

    private void restore(Uri uri, char[] p) {
        WORK.execute(() -> {
            try (InputStream in = getContentResolver().openInputStream(uri)) {
                int n = Backup.restore(getApplicationContext(), in, p);
                toastLater(getString(R.string.restore_done, n));
            } catch (Exception e) {
                toastLater(getString(R.string.restore_failed));
            }
        });
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_LONG).show();
    }

    private void toastLater(String s) {
        runOnUiThread(() -> toast(s));
    }
}
