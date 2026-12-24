package dz.spygame.aljassous;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Offline persistence via SharedPreferences (custom words, saved player names, settings).
 */
public final class GameStore {
    private static final String PREFS = "aljassous_dz_prefs";
    private static final String KEY_MUTED = "muted";
    private static final String KEY_CATEGORY = "selected_category";
    private static final String KEY_TIMER_SECONDS = "timer_seconds";
    private static final String KEY_PLAYERS = "players_json";
    private static final String KEY_CUSTOM_WORDS = "custom_words_json";

    private final SharedPreferences prefs;

    public GameStore(Context context) {
        this.prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public boolean isMuted() {
        return prefs.getBoolean(KEY_MUTED, false);
    }

    public void setMuted(boolean muted) {
        prefs.edit().putBoolean(KEY_MUTED, muted).apply();
    }

    public Category getSelectedCategory() {
        return Category.fromId(prefs.getString(KEY_CATEGORY, Category.FOOD.id));
    }

    public void setSelectedCategory(Category category) {
        prefs.edit().putString(KEY_CATEGORY, category.id).apply();
    }

    public int getTimerSeconds() {
        return prefs.getInt(KEY_TIMER_SECONDS, 180); // Default 3 minutes
    }

    public void setTimerSeconds(int seconds) {
        prefs.edit().putInt(KEY_TIMER_SECONDS, seconds).apply();
    }

    public List<String> getSavedPlayerNames() {
        String raw = prefs.getString(KEY_PLAYERS, null);
        if (raw == null || raw.isEmpty()) {
            return new ArrayList<>(Arrays.asList("أمين", "سارة", "ياسين", "مريم"));
        }
        List<String> out = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                String name = arr.optString(i, "").trim();
                if (!name.isEmpty()) out.add(name);
            }
        } catch (Exception ignored) {}
        if (out.size() < 3) {
            return new ArrayList<>(Arrays.asList("أمين", "سارة", "ياسين", "مريم"));
        }
        return out;
    }

    public void savePlayerNames(List<String> names) {
        JSONArray arr = new JSONArray();
        for (String n : names) arr.put(n);
        prefs.edit().putString(KEY_PLAYERS, arr.toString()).apply();
    }

    public List<String> getCustomWords() {
        String raw = prefs.getString(KEY_CUSTOM_WORDS, null);
        List<String> out = new ArrayList<>();
        if (raw == null || raw.isEmpty()) return out;
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                String w = arr.optString(i, "").trim();
                if (!w.isEmpty() && !out.contains(w)) out.add(w);
            }
        } catch (Exception ignored) {}
        return out;
    }

    public void saveCustomWords(List<String> words) {
        JSONArray arr = new JSONArray();
        for (String w : words) {
            String trimmed = w.trim();
            if (!trimmed.isEmpty()) arr.put(trimmed);
        }
        prefs.edit().putString(KEY_CUSTOM_WORDS, arr.toString()).apply();
    }
}
