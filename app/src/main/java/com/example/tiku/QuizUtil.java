package com.example.tiku;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 答题与判分共用工具。
 * 支持题型：单选题 / 多选题 / 判断题 / 填空题 / 简答题。
 * 判分规则：
 *  - 单选题/判断题：与正确答案忽略首尾空白后相等即得分。
 *  - 多选题：用户选择需与正确答案的字母集合完全一致（顺序无关）。
 *  - 填空题/简答题：不自动判分，交给人工对照解析；得分由人工判定。
 */
public final class QuizUtil {

    /** 标准化：去空白、转小写，用于宽松比较 */
    public static String normalize(String s) {
        if (s == null) return "";
        return s.replaceAll("\\s+", "").toLowerCase();
    }

    /** 提取答案中的大写字母集合（用于多选题，如 "ABD" -> {A,B,D}） */
    public static Set<Character> answerLetters(String answer) {
        Set<Character> set = new HashSet<>();
        if (answer == null) return set;
        for (char c : answer.toCharArray()) {
            if (c >= 'A' && c <= 'H') set.add(c);
        }
        return set;
    }

    /**
     * 单选题 / 判断题 判分
     */
    public static boolean checkSingle(String right, String user) {
        return normalize(right).equals(normalize(user));
    }

    /**
     * 多选题判分：字母集合完全一致（用户答案如 "ABD" 或 "A,B,D" 均可）
     */
    public static boolean checkMulti(String right, String user) {
        return answerLetters(right).equals(answerLetters(user));
    }

    /**
     * 判断题判分。
     * 题库里"对/错"的写法很杂：可能是 对/错、正确/错误、√/×、A/B、
     * 甚至是 "A. 对" 这种带选项前缀的整段文本。这里统一归一成布尔值再比较，
     * 避免"选项文本 vs 选项字母"直接比字符串导致永远判错。
     */
    public static boolean checkJudge(Question q, String right, String user) {
        Boolean r = judgeValue(q, right);
        Boolean u = judgeValue(q, user);
        if (r != null && u != null) return r.equals(u);
        // 归一失败时退回宽松字符串比较
        return checkSingle(right, user);
    }

    /** 把各种"对/错"写法归一为 Boolean；无法判断返回 null */
    private static Boolean judgeValue(Question q, String raw) {
        if (raw == null) return null;
        String s = raw.trim();
        if (s.isEmpty()) return null;

        // 1) 先看去掉选项前缀后的正文，如 "A. 对" -> "对"
        Boolean v = textValue(stripOptionPrefix(s));
        if (v != null) return v;

        // 2) 若本身是选项字母（A/B…），用该选项的文本判断
        if (q != null && q.getOptions() != null) {
            char c = Character.toUpperCase(s.charAt(0));
            if (c >= 'A' && c <= 'H') {
                for (String opt : q.getOptions()) {
                    if (opt == null) continue;
                    String o = opt.trim();
                    if (!o.isEmpty() && Character.toUpperCase(o.charAt(0)) == c) {
                        v = textValue(stripOptionPrefix(o));
                        if (v != null) return v;
                    }
                }
            }
        }
        return null;
    }

    /** 去掉 "A. " / "A、" / "A:" 这类选项前缀 */
    private static String stripOptionPrefix(String s) {
        if (s == null) return "";
        String t = s.trim();
        if (t.length() >= 2) {
            char c = Character.toUpperCase(t.charAt(0));
            char sep = t.charAt(1);
            if (c >= 'A' && c <= 'H'
                    && (sep == '.' || sep == '、' || sep == '．' || sep == ':' || sep == '：' || sep == ' ')) {
                return t.substring(2).trim();
            }
        }
        return t;
    }

    /** 文本本身表示对/错时返回布尔值 */
    private static Boolean textValue(String s) {
        if (s == null) return null;
        String t = s.replaceAll("\\s+", "");
        if (t.isEmpty()) return null;
        String u = t.toUpperCase();
        if (t.equals("对") || t.equals("正确") || t.equals("√") || t.equals("✓") || t.equals("是")
                || u.equals("T") || u.equals("TRUE") || u.equals("Y") || t.equals("1")) {
            return Boolean.TRUE;
        }
        if (t.equals("错") || t.equals("错误") || t.equals("×") || t.equals("✗") || t.equals("否")
                || u.equals("F") || u.equals("FALSE") || u.equals("N") || t.equals("0")) {
            return Boolean.FALSE;
        }
        return null;
    }

    /**
     * 整体判分。返回 true 表示自动判分通过。
     * 填空题/简答题返回 false（需要人工对照）。
     */
    public static boolean isCorrect(Question q, String userAnswer) {
        if (q == null || userAnswer == null) return false;
        String cat = q.getCategory();
        String right = q.getRightAnswer() == null ? "" : q.getRightAnswer();
        if (right.isEmpty()) return false; // 无标准答案，无法自动判分
        switch (cat) {
            case "多选题":
                return checkMulti(right, userAnswer);
            case "判断题":
                return checkJudge(q, right, userAnswer);
            case "单选题":
                return checkSingle(right, userAnswer);
            case "填空题":
            case "简答题":
            default:
                return false; // 交给人工对照
        }
    }

    /** 从题库中按题型抽取随机题目，每类抽取 count 道；count<=0 表示不抽取 */
    public static List<Question> pickRandom(List<Question> pool, String category, int count) {
        List<Question> out = new ArrayList<>();
        if (count <= 0) return out;
        List<Question> candidates = new ArrayList<>();
        for (Question q : pool) {
            if (category.equals(q.getCategory())) candidates.add(q);
        }
        Collections.shuffle(candidates);
        int take = Math.min(count, candidates.size());
        for (int i = 0; i < take; i++) out.add(candidates.get(i));
        return out;
    }

    /** 判断题正确答案 "对" -> "对"，"错" -> "错"；单选答案字母如 "A" */
    public static String displayAnswer(Question q) {
        return q.getRightAnswer() == null ? "" : q.getRightAnswer();
    }
}