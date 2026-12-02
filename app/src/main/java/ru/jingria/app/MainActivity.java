package ru.jingria.app;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.ViewGroup;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import org.json.JSONObject;

public class MainActivity extends AppCompatActivity {

    private static final String TARGET_URL = "https://jingria.ru";
    private static final int REQ_POST_NOTIFICATIONS = 1001;

    private WebView webView;
    private SwipeRefreshLayout swipeRefresh;
    private NotificationHelper notificationHelper;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        notificationHelper = new NotificationHelper(this);
        requestNotificationPermissionIfNeeded();

        swipeRefresh = new SwipeRefreshLayout(this);
        webView = new WebView(this);
        swipeRefresh.addView(webView, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));
        setContentView(swipeRefresh);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);

        webView.addJavascriptInterface(new AndroidBridge(), "AndroidBridge");

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                swipeRefresh.setRefreshing(false);
            }
        });
        webView.setWebChromeClient(new WebChromeClient());

        swipeRefresh.setOnRefreshListener(() -> webView.reload());

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (webView.canGoBack()) {
                    webView.goBack();
                } else {
                    finish();
                }
            }
        });

        webView.loadUrl(TARGET_URL);
    }

    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(
                        this,
                        new String[]{Manifest.permission.POST_NOTIFICATIONS},
                        REQ_POST_NOTIFICATIONS
                );
            }
        }
    }

    public void openNativeNotificationDialog() {
        runOnUiThread(() -> {
            try {
                JSONObject current = new JSONObject(notificationHelper.getSettingsJson());

                LinearLayout layout = new LinearLayout(this);
                layout.setOrientation(LinearLayout.VERTICAL);
                int pad = (int) (20 * getResources().getDisplayMetrics().density);
                layout.setPadding(pad, pad / 2, pad, pad / 2);

                CheckBox cbEnabled = new CheckBox(this);
                cbEnabled.setText("Включить уведомления");
                cbEnabled.setChecked(current.optBoolean("enabled", true));

                CheckBox cbNew = new CheckBox(this);
                cbNew.setText("Новые заявки");
                cbNew.setChecked(current.optBoolean("newTickets", true));

                CheckBox cbStatus = new CheckBox(this);
                cbStatus.setText("Изменение статуса заявок");
                cbStatus.setChecked(current.optBoolean("statusChange", true));

                CheckBox cbUrgent = new CheckBox(this);
                cbUrgent.setText("Только срочные заявки");
                cbUrgent.setChecked(current.optBoolean("urgentOnly", false));

                RadioGroup modeGroup = new RadioGroup(this);
                RadioButton rbSoundVibe = new RadioButton(this);
                rbSoundVibe.setText("Звук и вибрация");
                rbSoundVibe.setId(101);

                RadioButton rbVibeOnly = new RadioButton(this);
                rbVibeOnly.setText("Только вибрация");
                rbVibeOnly.setId(102);

                RadioButton rbSilent = new RadioButton(this);
                rbSilent.setText("Тихий режим (только шторка)");
                rbSilent.setId(103);

                modeGroup.addView(rbSoundVibe);
                modeGroup.addView(rbVibeOnly);
                modeGroup.addView(rbSilent);

                String mode = current.optString("mode", "sound_vibe");
                if ("vibe_only".equals(mode)) {
                    modeGroup.check(102);
                } else if ("silent".equals(mode)) {
                    modeGroup.check(103);
                } else {
                    modeGroup.check(101);
                }

                layout.addView(cbEnabled);
                layout.addView(cbNew);
                layout.addView(cbStatus);
                layout.addView(cbUrgent);
                layout.addView(modeGroup);

                new AlertDialog.Builder(this)
                        .setTitle("Настройка уведомлений")
                        .setView(layout)
                        .setPositiveButton("Сохранить", (dialog, which) -> {
                            String selectedMode = "sound_vibe";
                            int checkedId = modeGroup.getCheckedRadioButtonId();
                            if (checkedId == 102) selectedMode = "vibe_only";
                            else if (checkedId == 103) selectedMode = "silent";

                            notificationHelper.saveSettings(
                                    cbEnabled.isChecked(),
                                    cbNew.isChecked(),
                                    cbStatus.isChecked(),
                                    cbUrgent.isChecked(),
                                    selectedMode
                            );
                            Toast.makeText(this, "Настройки уведомлений сохранены", Toast.LENGTH_SHORT).show();
                        })
                        .setNeutralButton("Системные", (dialog, which) ->
                                notificationHelper.openSystemNotificationSettings()
                        )
                        .setNegativeButton("Тест", (dialog, which) ->
                                notificationHelper.showNotification(
                                        "Тестовое уведомление",
                                        "Проверка выбранного режима оповещений «Ингрия»",
                                        "new",
                                        true
                                )
                        )
                        .show();
            } catch (Exception e) {
                Toast.makeText(this, "Ошибка настроек: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    public class AndroidBridge {

        @JavascriptInterface
        public void notifyTicket(String title, String body, String category, boolean isUrgent) {
            notificationHelper.showNotification(title, body, category, isUrgent);
        }

        @JavascriptInterface
        public void openNotificationSettings() {
            openNativeNotificationDialog();
        }

        @JavascriptInterface
        public String getNotificationSettings() {
            return notificationHelper.getSettingsJson();
        }

        @JavascriptInterface
        public void saveNotificationSettings(boolean enabled, boolean newTickets, boolean statusChange, boolean urgentOnly, String mode) {
            notificationHelper.saveSettings(enabled, newTickets, statusChange, urgentOnly, mode);
        }
    }
}
