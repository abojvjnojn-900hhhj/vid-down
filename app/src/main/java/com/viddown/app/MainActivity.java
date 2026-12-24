package com.viddown.app;

import android.app.Activity;
import android.app.DownloadManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MainActivity extends Activity {

    private EditText input;
    private TextView status;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(48, 96, 48, 48);

        TextView title = new TextView(this);
        title.setText("VidDown");
        title.setTextSize(32);
        root.addView(title);

        input = new EditText(this);
        input.setHint("الصق رابط الفيديو هنا");
        root.addView(input);

        Button button = new Button(this);
        button.setText("تنزيل");
        root.addView(button);

        status = new TextView(this);
        status.setTextSize(16);
        root.addView(status);

        setContentView(root);

        button.setOnClickListener(v -> startDownload(input.getText().toString()));

        handleIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        handleIntent(intent);
    }

    private void handleIntent(Intent intent) {
        if (intent != null && Intent.ACTION_SEND.equals(intent.getAction())) {
            String shared = intent.getStringExtra(Intent.EXTRA_TEXT);
            if (shared != null) {
                String link = extractLink(shared);
                if (link != null) {
                    input.setText(link);
                    startDownload(link);
                }
            }
        }
    }

    private String extractLink(String text) {
        Matcher m = Pattern.compile("https?://[^\\s]+").matcher(text);
        return m.find() ? m.group() : null;
    }

    private void startDownload(String raw) {
        String link = extractLink(raw == null ? "" : raw);
        if (link == null) {
            status.setText("حط رابط صحيح الأول");
            return;
        }
        status.setText("جاري جلب الفيديو...");
        new Thread(() -> {
            try {
                String api = "https://www.tikwm.com/api/?url=" + URLEncoder.encode(link, "UTF-8");
                HttpURLConnection conn = (HttpURLConnection) new URL(api).openConnection();
                conn.setRequestProperty("User-Agent", "Mozilla/5.0");
                BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) sb.append(line);
                reader.close();

                JSONObject data = new JSONObject(sb.toString()).getJSONObject("data");
                String video = data.optString("hdplay", "");
                if (video.isEmpty()) video = data.optString("play", "");
                if (video.startsWith("/")) video = "https://www.tikwm.com" + video;
                if (video.isEmpty()) throw new Exception("no video");

                String name = "viddown_" + System.currentTimeMillis() + ".mp4";
                DownloadManager.Request request = new DownloadManager.Request(Uri.parse(video));
                request.setTitle(name);
                request.setMimeType("video/mp4");
                request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
                request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name);
                DownloadManager manager = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
                manager.enqueue(request);

                runOnUiThread(() -> status.setText("بدأ التنزيل، هتلاقيه في مجلد التنزيلات"));
            } catch (Exception e) {
                runOnUiThread(() -> status.setText("معرفتش أنزله، اتأكد إن الرابط من تيك توك وجرب تاني"));
            }
        }).start();
    }
}
