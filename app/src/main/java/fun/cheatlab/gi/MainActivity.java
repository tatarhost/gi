package fun.cheatlab.gi;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.content.Context;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.browser.customtabs.CustomTabsIntent;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final String PREFS = "gi_settings";
    private static final int SAVE_FILE = 41;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private LinearLayout root, messages;
    private EditText prompt, keyInput;
    private TextView status;
    private String latestOutput = "";
    private SharedPreferences prefs;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        showAgent();
    }

    private int dp(float v) { return (int)(v * getResources().getDisplayMetrics().density); }
    private TextView text(String value, int size, boolean bold) {
        TextView t = new TextView(this); t.setText(value); t.setTextColor(Color.WHITE);
        t.setTextSize(size); if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }
    private Button button(String label, Runnable action) {
        Button b = new Button(this); b.setText(label); b.setTextColor(Color.WHITE);
        b.setAllCaps(false); b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xff292929));
        b.setOnClickListener(v -> action.run()); return b;
    }
    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(16), dp(12), dp(16), dp(12)); return l;
    }
    private void base(String title) {
        root = column(); root.setBackgroundColor(0xff080808);
        setContentView(root);
        TextView heading = text("GI  /  " + title, 22, true);
        heading.setPadding(0, dp(8), 0, dp(14)); root.addView(heading);
    }
    private void nav() {
        LinearLayout bar = new LinearLayout(this); bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.addView(button("AI Agent", this::showAgent), new LinearLayout.LayoutParams(0, dp(48), 1));
        bar.addView(button("AI Studio", this::openStudio), new LinearLayout.LayoutParams(0, dp(48), 1));
        bar.addView(button("Настройки", this::showSettings), new LinearLayout.LayoutParams(0, dp(48), 1));
        root.addView(bar);
    }
    private void showAgent() {
        base("AGENT"); nav();
        status = text("Готов. Введи запрос.", 13, false); status.setTextColor(0xffaaaaaa);
        root.addView(status);
        ScrollView scroll = new ScrollView(this);
        messages = new LinearLayout(this); messages.setOrientation(LinearLayout.VERTICAL);
        messages.setPadding(0, dp(10), 0, dp(10)); scroll.addView(messages);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        addMessage("GI Agent", "Я могу отвечать, писать код и готовить содержимое файлов. После генерации нажми «Сохранить файл».");
        prompt = new EditText(this); prompt.setTextColor(Color.WHITE); prompt.setHintTextColor(0xff888888);
        prompt.setHint("Напиши, что нужно сделать…"); prompt.setMinLines(2); prompt.setMaxLines(5);
        prompt.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        prompt.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xff777777));
        root.addView(prompt);
        LinearLayout actions = new LinearLayout(this);
        actions.addView(button("Отправить", this::sendPrompt), new LinearLayout.LayoutParams(0, dp(52), 1));
        actions.addView(button("Сохранить файл", () -> saveOutput()), new LinearLayout.LayoutParams(0, dp(52), 1));
        root.addView(actions);
    }
    private void addMessage(String who, String body) {
        if (messages == null) return;
        TextView t = text(who + "\n" + body, 15, false);
        t.setBackgroundColor(0xff171717); t.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.bottomMargin = dp(8);
        messages.addView(t, lp);
    }
    private void sendPrompt() {
        String q = prompt.getText().toString().trim();
        if (q.isEmpty()) return;
        String key = prefs.getString("api_key", "");
        if (key.isEmpty()) { new AlertDialog.Builder(this).setTitle("Нужен Gemini API key")
            .setMessage("Добавь свой ключ в Настройки. Он хранится локально на устройстве.")
            .setPositiveButton("Настройки", (d,w) -> showSettings()).setNegativeButton("Отмена", null).show(); return; }
        addMessage("Ты", q); prompt.setText("");
        ((InputMethodManager)getSystemService(Context.INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(prompt.getWindowToken(), 0);
        status.setText("Модель думает…");
        worker.execute(() -> {
            try {
                String answer = callGemini(key, q);
                runOnUiThread(() -> { latestOutput = answer; addMessage("GI Agent", answer); status.setText("Готово. Файл можно сохранить через системный диалог."); });
            } catch (Exception e) {
                runOnUiThread(() -> { addMessage("Ошибка", e.getMessage() == null ? "Не удалось выполнить запрос." : e.getMessage()); status.setText("Ошибка запроса"); });
            }
        });
    }
    private String callGemini(String key, String question) throws Exception {
        URL url = new URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=" + Uri.encode(key));
        HttpURLConnection c = (HttpURLConnection) url.openConnection();
        c.setRequestMethod("POST"); c.setConnectTimeout(20000); c.setReadTimeout(60000);
        c.setDoOutput(true); c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        JSONObject part = new JSONObject().put("text", "Ты — мобильный AI-агент. Помогай создавать тексты, код и файлы. Если пользователь просит файл, верни полный текст файла и в первой строке укажи FILE: имя_файла. Не утверждай, что изменил телефон или файлы, пока пользователь сам не сохранил результат. Не выполняй опасные или скрытые действия.\n\nЗадача: " + question);
        JSONObject body = new JSONObject().put("contents", new JSONArray().put(new JSONObject().put("parts", new JSONArray().put(part))));
        byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
        try (OutputStream out = c.getOutputStream()) { out.write(bytes); }
        int code = c.getResponseCode();
        InputStream stream = code >= 200 && code < 300 ? c.getInputStream() : c.getErrorStream();
        StringBuilder response = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line; while ((line = reader.readLine()) != null) response.append(line);
        }
        c.disconnect();
        JSONObject json = new JSONObject(response.toString());
        if (code < 200 || code >= 300) throw new Exception(json.optJSONObject("error") != null ? json.getJSONObject("error").optString("message", "Gemini API error") : "Gemini API error " + code);
        JSONArray candidates = json.getJSONArray("candidates");
        return candidates.getJSONObject(0).getJSONObject("content").getJSONArray("parts").getJSONObject(0).optString("text", "Пустой ответ");
    }
    private void saveOutput() {
        if (latestOutput.isEmpty()) { Toast.makeText(this, "Сначала получи ответ от агента", Toast.LENGTH_SHORT).show(); return; }
        String name = "gi-output.txt";
        String content = latestOutput;
        if (content.startsWith("FILE:")) {
            int end = content.indexOf('\n');
            if (end > 5) { name = content.substring(5, end).trim().replaceAll("[^a-zA-Z0-9._-]", "_"); content = content.substring(end + 1); }
        }
        getPreferences(MODE_PRIVATE).edit().putString("pending_content", content).apply();
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE); intent.setType("text/plain");
        intent.putExtra(Intent.EXTRA_TITLE, name);
        startActivityForResult(intent, SAVE_FILE);
    }
    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == SAVE_FILE && resultCode == RESULT_OK && data != null) {
            try (OutputStream out = getContentResolver().openOutputStream(data.getData())) {
                String content = getPreferences(MODE_PRIVATE).getString("pending_content", "");
                out.write(content.getBytes(StandardCharsets.UTF_8));
                Toast.makeText(this, "Файл сохранён", Toast.LENGTH_LONG).show();
            } catch (Exception e) { Toast.makeText(this, "Не удалось сохранить файл", Toast.LENGTH_LONG).show(); }
        }
    }
    private void showSettings() {
        base("SETTINGS"); nav();
        root.addView(text("Gemini API key", 16, true));
        keyInput = new EditText(this); keyInput.setSingleLine(true); keyInput.setTextColor(Color.WHITE);
        keyInput.setHint("Вставь API key"); keyInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        keyInput.setText(prefs.getString("api_key", ""));
        root.addView(keyInput);
        root.addView(button("Сохранить ключ на устройстве", () -> {
            prefs.edit().putString("api_key", keyInput.getText().toString().trim()).apply();
            Toast.makeText(this, "Сохранено локально", Toast.LENGTH_SHORT).show(); showAgent();
        }));
        root.addView(text("Ключ используется только для запросов Gemini API из приложения. Не публикуй его и не добавляй в GitHub.", 13, false));
    }
    private void openStudio() {
        Uri uri = Uri.parse("https://aistudio.google.com/");
        try { new CustomTabsIntent.Builder().setShowTitle(true).build().launchUrl(this, uri); }
        catch (Exception e) { startActivity(new Intent(Intent.ACTION_VIEW, uri)); }
    }
    @Override protected void onDestroy() { super.onDestroy(); worker.shutdownNow(); }
}
