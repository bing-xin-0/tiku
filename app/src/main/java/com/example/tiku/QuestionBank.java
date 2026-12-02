package com.example.tiku;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 题库管理：枚举 assets 下的 .json 题库、记录当前题库、按题库名加载题目。
 * 题库文件名即题库名（不含 .json），如 "chaoxing_with_explain.json" -> "chaoxing_with_explain"。
 */
public final class QuestionBank {

    private static final String PREFS = "bank_prefs";
    private static final String KEY_CURRENT = "current_bank";

    private QuestionBank() {
    }

    /** 列出 assets 下所有 .json 题库名（去掉 .json 后缀，排序后返回） */
    public static List<String> listBanks(Context context) {
        List<String> names = new ArrayList<>();
        try {
            String[] files = context.getAssets().list("");
            if (files != null) {
                for (String f : files) {
                    if (f.endsWith(".json")) {
                        names.add(f.substring(0, f.length() - ".json".length()));
                    }
                }
            }
        } catch (Exception e) {
            // 忽略
        }
        Collections.sort(names);
        return names;
    }

    /** 获取当前题库名；若未设置或已不存在，则取第一个题库，仍无则返回空串 */
    public static String getCurrentBank(Context context) {
        SharedPreferences sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String saved = sp.getString(KEY_CURRENT, "");
        List<String> banks = listBanks(context);
        if (banks.isEmpty()) return "";
        if (banks.contains(saved)) return saved;
        String first = banks.get(0);
        setCurrentBank(context, first);
        return first;
    }

    /** 设置当前题库名 */
    public static void setCurrentBank(Context context, String bankName) {
        SharedPreferences sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        sp.edit().putString(KEY_CURRENT, bankName).apply();
    }

    /** 按题库名加载题目；题库名不存在的文件时返回空列表 */
    public static List<Question> loadQuestions(Context context, String bankName) {
        if (bankName == null || bankName.isEmpty()) return new ArrayList<>();
        String fileName = bankName.endsWith(".json") ? bankName : bankName + ".json";
        String jsonRaw = JsonUtil.loadAssetText(context, fileName);
        return JsonUtil.parseQuestionList(jsonRaw);
    }

    /** 加载当前题库题目 */
    public static List<Question> loadCurrentQuestions(Context context) {
        return loadQuestions(context, getCurrentBank(context));
    }
}