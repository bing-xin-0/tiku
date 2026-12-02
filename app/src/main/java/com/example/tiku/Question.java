package com.example.tiku;

import java.util.ArrayList;
import java.util.List;

public class Question {
    private String number;
    private String type;
    private String title;
    private List<String> options;
    private String right_answer;
    private String explain;
    private List<String> imgs = new ArrayList<>();

    public String getNumber() {
        return number;
    }
    public void setNumber(String number) {
        this.number = number;
    }
    public String getType() {
        return type;
    }
    public void setType(String type) {
        this.type = type;
    }
    public String getTitle() {
        return title;
    }
    public void setTitle(String title) {
        this.title = title;
    }
    public List<String> getOptions() {
        return options;
    }
    public void setOptions(List<String> options) {
        this.options = options;
    }
    public String getRightAnswer() {
        return right_answer;
    }
    public void setRightAnswer(String right_answer) {
        this.right_answer = right_answer;
    }
    public String getExplain() {
        return explain;
    }
    public void setExplain(String explain) {
        this.explain = explain;
    }

    /** 题目配图（assets 下的相对路径，如 "images/dm_183_0.png"） */
    public List<String> getImgs() {
        return imgs;
    }

    public void setImgs(List<String> imgs) {
        this.imgs = imgs == null ? new ArrayList<String>() : imgs;
    }

    /**
     * 题型分类：单选题 / 多选题 / 判断题 / 填空题 / 简答题
     * type 字段形如 "(单选题, 0.2 分)\n题干内容"
     */
    public String getCategory() {
        if (type == null) return "";
        String s = type.trim();
        if (s.startsWith("(") || s.startsWith("（")) s = s.substring(1);
        if (s.startsWith("单选题")) return "单选题";
        if (s.startsWith("多选题")) return "多选题";
        if (s.startsWith("判断题")) return "判断题";
        if (s.startsWith("填空题")) return "填空题";
        if (s.startsWith("简答题")) return "简答题";
        return "未知";
    }

    /** 题型头信息，如 "(单选题, 0.2 分)"（不含题干） */
    public String getTypeHeader() {
        if (type == null) return "";
        int nl = type.indexOf('\n');
        if (nl > 0) return type.substring(0, nl);
        return type;
    }

    /** 格式化选项："A.\n内容" -> "A. 内容" */
    public static String formatOption(String opt) {
        if (opt == null) return "";
        return opt.replaceFirst("\r?\n", " ");
    }
}
