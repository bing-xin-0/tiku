package com.example.tiku;

import android.graphics.Typeface;
import android.text.SpannableStringBuilder;
import android.text.style.StyleSpan;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 解析文本的轻量渲染。
 * 题库里的 explain 混着 Markdown（**粗体**、"- " 列表）和行内 LaTeX（\( ... \)、\frac{}{}）。
 * 直接丢给 TextView 会显示成一堆星号和反斜杠，这里做最小必要的清洗：
 *  1. 去掉 \( \) \[ \] 定界符，常见符号/命令换成 Unicode
 *  2. \frac{a}{b} 换成 a/b
 *  3. **粗体** 转成 StyleSpan(BOLD)，"- " 列表转成 "· "
 *  4. 压缩多余空行
 * 不引入第三方库，也不追求完整的 Markdown/LaTeX 支持。
 */
public final class RichText {

    /** \frac{a}{b} -> a/b */
    private static final Pattern FRAC = Pattern.compile("\\\\frac\\s*\\{([^{}]*)\\}\\s*\\{([^{}]*)\\}");

    /** 常见命令替换，按字符串长度从长到短排，避免 \le 抢先匹配掉 \leq */
    private static final String[][] SYMBOLS = {
            {"\\leqslant", "≤"}, {"\\geqslant", "≥"},
            {"\\approx", "≈"}, {"\\times", "×"}, {"\\cdot", "·"},
            {"\\infty", "∞"}, {"\\sqrt", "√"}, {"\\pm", "±"},
            {"\\leq", "≤"}, {"\\le", "≤"}, {"\\geq", "≥"}, {"\\ge", "≥"},
            {"\\ne", "≠"}, {"\\neq", "≠"},
            {"\\alpha", "α"}, {"\\beta", "β"}, {"\\gamma", "γ"}, {"\\delta", "δ"},
            {"\\Delta", "Δ"}, {"\\theta", "θ"}, {"\\lambda", "λ"}, {"\\mu", "μ"},
            {"\\sigma", "σ"}, {"\\varphi", "φ"}, {"\\phi", "φ"}, {"\\omega", "ω"},
            {"\\pi", "π"}, {"\\sum", "Σ"}, {"\\prod", "Π"},
            {"\\min", "min"}, {"\\max", "max"}, {"\\log", "log"}, {"\\ln", "ln"},
    };

    private static final Pattern LINE_BULLET = Pattern.compile("(?m)^[ \\t]*[-*+][ \\t]+");

    private RichText() {
    }

    /** 把题库里的原始解析渲染成可显示的富文本 */
    public static CharSequence render(String src) {
        if (src == null || src.isEmpty()) return "";
        String s = stripLatex(src);
        s = markdown(s);
        return applyBold(s);
    }

    // ---------- LaTeX ----------

    private static String stripLatex(String s) {
        // 定界符
        s = s.replace("\\(", "").replace("\\)", "");
        s = s.replace("\\[", "").replace("\\]", "");
        s = s.replace("$$", "");

        // 分数：跑两遍，处理 \frac{\frac{a}{b}}{c} 这种一层嵌套
        for (int i = 0; i < 2; i++) {
            Matcher m = FRAC.matcher(s);
            if (!m.find()) break;
            s = m.replaceAll("$1/$2");
        }

        for (String[] pair : SYMBOLS) {
            s = s.replace(pair[0], pair[1]);
        }

        // 剩下的未知命令：去掉反斜杠保留名字（如 \text -> text）
        s = s.replaceAll("\\\\([A-Za-z]+)", "$1");
        // 残留的转义反斜杠
        s = s.replace("\\\\", " ");

        return s;
    }

    // ---------- Markdown ----------

    private static String markdown(String s) {
        s = s.replace("\r\n", "\n").replace("\r", "\n");
        // "- 项目" -> "· 项目"
        s = LINE_BULLET.matcher(s).replaceAll("· ");
        // 行尾多余空格
        s = s.replaceAll("(?m)[ \t]+$", "");
        // 去掉 \( \) 后常留下连续空格，压缩掉
        s = s.replaceAll("[ \t]{2,}", " ");
        // 三个以上连续空行压成两个
        s = s.replaceAll("\n{3,}", "\n\n");
        return s.trim();
    }

    /** 把成对的 ** 转成粗体（奇数个时最后一个按普通文本处理） */
    private static CharSequence applyBold(String s) {
        SpannableStringBuilder out = new SpannableStringBuilder();
        int from = 0;
        int boldStart = -1;
        while (true) {
            int idx = s.indexOf("**", from);
            if (idx < 0) {
                out.append(s, from, s.length());
                break;
            }
            out.append(s, from, idx);
            if (boldStart < 0) {
                boldStart = out.length();
            } else if (out.length() > boldStart) {
                out.setSpan(new StyleSpan(Typeface.BOLD), boldStart, out.length(),
                        SpannableStringBuilder.SPAN_EXCLUSIVE_EXCLUSIVE);
                boldStart = -1;
            }
            from = idx + 2;
        }
        return out;
    }
}
