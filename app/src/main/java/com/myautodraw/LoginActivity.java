package com.myautodraw;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.TextView;

public class LoginActivity extends Activity {
    private static final String PREFS = "autodraw_prefs";
    private static final String PREF_KEY = "saved_key";

    private EditText edtKey;
    private TextView txtStatus;
    private TextView btnLogin;
    private boolean isBusy = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);
        Anim.stagger((android.view.ViewGroup) findViewById(R.id.loginContent));
        Anim.pressAll((android.view.ViewGroup) findViewById(R.id.loginContent));
        ((SnowView) findViewById(R.id.snow)).setCount(50);

        edtKey = (EditText) findViewById(R.id.edtKey);
        txtStatus = (TextView) findViewById(R.id.txtLoginStatus);
        btnLogin = (TextView) findViewById(R.id.btnLogin);
        TextView btnGetKey = (TextView) findViewById(R.id.btnGetKey);

        String saved = "";
        try {
            saved = getSharedPreferences(PREFS, MODE_PRIVATE).getString(PREF_KEY, "");
            edtKey.setText(saved);
            edtKey.setSelection(edtKey.getText().length());
        } catch (Exception e) {
        }

        btnGetKey.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    startActivity(new Intent(LoginActivity.this, GetKeyActivity.class));
                    overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
                } catch (Exception e) {
                    KeyAuth.openGetKey(LoginActivity.this);
                }
            }
        });
        btnLogin.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                doLogin();
            }
        });
        edtKey.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_DONE) {
                    doLogin();
                    return true;
                }
                return false;
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        // vua lay key o man GETKEY -> dien san + dang nhap luon
        try {
            SharedPreferences sp = getSharedPreferences(PREFS, MODE_PRIVATE);
            if (sp.getBoolean("pending_apply", false)) {
                final String k = sp.getString(PREF_KEY, "");
                sp.edit().putBoolean("pending_apply", false).apply();
                if (k != null && k.length() > 0) {
                    edtKey.setText(k);
                    edtKey.setSelection(edtKey.getText().length());
                    if (!isBusy) doLogin();
                }
            }
        } catch (Exception e) {
        }
    }

    private void goMain() {
        startActivity(new Intent(LoginActivity.this, MainActivity.class));
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        finish();
    }

    private void doLogin() {
        final String key = edtKey.getText().toString().trim();
        try {
            InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            imm.hideSoftInputFromWindow(edtKey.getWindowToken(), 0);
        } catch (Exception e) {
        }
        txtStatus.setTextColor(0xFFFFD166);
        txtStatus.setText("Đang kiểm tra key...");
        if (isBusy) return;
        isBusy = true;
        btnLogin.setEnabled(false);
        btnLogin.setText("❄  ĐANG KIỂM TRA...");

        KeyAuth.verify(getApplicationContext(), key, new KeyAuth.Callback() {
            @Override
            public void onResult(final boolean ok, final String message) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        isBusy = false;
                        btnLogin.setEnabled(true);
                        btnLogin.setText("🎄  ĐĂNG NHẬP");
                        if (ok) {
                            try {
                                getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString(PREF_KEY, key).apply();
                            } catch (Exception e) {
                            }
                            txtStatus.setTextColor(0xFF4ADE95);
                            txtStatus.setText(message);
                            goMain();
                        } else {
                            txtStatus.setTextColor(0xFFFF8A80);
                            txtStatus.setText(message);
                        }
                    }
                });
            }
        });
    }
}
