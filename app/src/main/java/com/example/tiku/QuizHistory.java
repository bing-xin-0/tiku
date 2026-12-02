package com.example.tiku;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONObject;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * 答题历史持久化：按题库 + 题号保存每次作答结果（答案 + 对错 + 题型）。
 * 每个题库一个独立的 SharedPreferences 文件，互不干扰；
 * 卸载 App 才会清除。
 */
public class QuizHistory {

    private static final String PREFS_PREFIX = "quiz_history";
    /** 旧版本所有题库共用的那一份历史，首次启动时迁移给当前题库 */
    private static final String LEGACY_PREFS = "quiz_history";
    private static final String KEY = "history";
    private static final String KEY_MIGRATED = "migrated_per_bank";

    private final SharedPreferences sp;
    private final Map<String, Record> records = new HashMap<>();

    /** 单题作答记录 */
    public static class Record {
        public boolean answered;      // 是否答过
        public boolean correct;       // 客观题是否判对（填空/简答恒为 false）
        public String answer = "";    // 用户答案
        public String category = "";  // 题型
        public String explain = "";   // 解析（用于目录里快速查看）

        public Record() {
        }

        public Record(boolean answered, boolean correct, String answer, String category, String explain) {
            this.answered = answered;
            this.correct = correct;
            this.answer = answer == null ? "" : answer;
            this.category = category == null ? "" : category;
            this.explain = explain == null ? "" : explain;
        }
    }

    public QuizHistory(Context context, String bankName) {
        String suffix = sanitize(bankName);
        sp = context.getSharedPreferences(PREFS_PREFIX + "_" + suffix, Context.MODE_PRIVATE);
        migrateLegacy(context);
        load();
    }

    /** 题库名可能含中文，换成可用作文件名后缀的安全串 */
    private static String sanitize(String bankName) {
        if (bankName == null || bankName.trim().isEmpty()) return "default";
        return bankName.trim().replaceAll("[^A-Za-z0-9_\\-]", "_");
    }

    /**
     * 旧版本只有一个 quiz_history 文件，所有题库混在一起。
     * 升级后首次构造时把它整份迁移给当前题库，之后的题库各自独立。
     */
    private void migrateLegacy(Context context) {
        if (sp.getBoolean(KEY_MIGRATED, false)) return;

        SharedPreferences legacy = context.getSharedPreferences(LEGACY_PREFS, Context.MODE_PRIVATE);
        boolean alreadyDone = legacy.getBoolean(KEY_MIGRATED, false);

        String legacyJson = legacy.getString(KEY, "");
        boolean hasLegacy = legacyJson != null && !legacyJson.isEmpty();

        if (!alreadyDone && hasLegacy && !sp.contains(KEY)) {
            sp.edit().putString(KEY, legacyJson).putBoolean(KEY_MIGRATED, true).commit();
        } else {
            sp.edit().putBoolean(KEY_MIGRATED, true).commit();
        }

        // 打标记，避免后面的题库再抢这份旧数据
        if (!alreadyDone) {
            legacy.edit().putBoolean(KEY_MIGRATED, true).apply();
        }
    }

    private void load() {
        records.clear();
        String json = sp.getString(KEY, "");
        if (json == null || json.isEmpty()) return;
        try {
            JSONObject root = new JSONObject(json);
            Iterator<String> it = root.keys();
            while (it.hasNext()) {
                String num = it.next();
                JSONObject o = root.getJSONObject(num);
                Record r = new Record(
                        o.optBoolean("answered", false),
                        o.optBoolean("correct", false),
                        o.optString("answer", ""),
                        o.optString("category", ""),
                        o.optString("explain", ""));
                records.put(num, r);
            }
        } catch (Exception e) {
            // 数据损坏时忽略，重新开始记录
        }
    }

    private void save() {
        try {
            JSONObject root = new JSONObject();
            for (Map.Entry<String, Record> e : records.entrySet()) {
                Record r = e.getValue();
                JSONObject o = new JSONObject();
                o.put("answered", r.answered);
                o.put("correct", r.correct);
                o.put("answer", r.answer);
                o.put("category", r.category);
                o.put("explain", r.explain);
                root.put(e.getKey(), o);
            }
            sp.edit().putString(KEY, root.toString()).apply();
        } catch (Exception e) {
            // 忽略写入异常
        }
    }

    /** 记录一次作答结果并持久化 */
    public void record(Question q, boolean correct, String answer) {
        if (q == null) return;
        Record r = new Record(true, correct, answer, q.getCategory(), q.getExplain());
        records.put(q.getNumber(), r);
        save();
    }

    /** 某题是否答过 */
    public boolean hasAnswered(String number) {
        return records.containsKey(number) && records.get(number).answered;
    }

    /**
     * 是否算错题。
     * 填空/简答题不自动判分，correct 恒为 false，不能当成错题，
     * 否则错题本会把所有答过的主观题都收进去。
     */
    public boolean isWrong(String number) {
        Record r = records.get(number);
        if (r == null || !r.answered) return false;
        String c = r.category == null ? "" : r.category;
        if (c.equals("填空题") || c.equals("简答题")) return false;
        return !r.correct;
    }

    /** 错题数量 */
    public int wrongCount() {
        int n = 0;
        for (Map.Entry<String, Record> e : records.entrySet()) {
            if (isWrong(e.getKey())) n++;
        }
        return n;
    }

    /** 取某题记录（可能为 null） */
    public Record get(String number) {
        return records.get(number);
    }

    /** 已答题目数 */
    public int answeredCount() {
        int c = 0;
        for (Record r : records.values()) {
            if (r.answered) c++;
        }
        return c;
    }

    /** 清空全部历史 */
    public void clear() {
        records.clear();
        save();
    }

    public Map<String, Record> all() {
        return records;
    }
}