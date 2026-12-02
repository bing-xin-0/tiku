package com.example.tiku;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import java.util.ArrayList;
import java.util.List;

/**
 * 考试抽考模式：从各题型中随机抽取若干题组成"卷子"，
 * 逐题作答，可回看修改，交卷后自动评分（客观题）并展示每题结果。
 */
public class ExamActivity extends AppCompatActivity {

    private EditText etSingle, etMulti, etJudge, etFill, etEssay, etScore;
    private Button btnStart;
    private Button btnSetupToggle;
    private LinearLayout llSetup;
    private LinearLayout llQuiz;
    private ScrollView svExam;
    private TextView tvCatalogTitle;
    private HorizontalScrollView hsCatalog;
    private LinearLayout llCatalog;
    private TextView tvQuestion;
    private LinearLayout llImages;
    private RadioGroup rgOptions;
    private EditText etAnswer;
    private Button btnPrev, btnNext, btnFinish;
    private TextView tvSummary;
    private TextView tvResult;

    private List<Question> allList;
    private List<Question> paper = new ArrayList<>();
    private List<String> userAnswers = new ArrayList<>();
    private boolean[] resultCorrect;   // 每题是否答对（交卷后有效；填空/简答=未判）
    private boolean submitted = false;
    private int cur = 0;
    private double scorePer = 2.0;

    // 从资源取色，夜间模式下自动切换
    private int colorUnanswered;
    private int colorCorrect;
    private int colorWrong;
    private int colorTextCorrect;
    private int colorTextWrong;
    private int colorManual;
    private int colorChipText;
    private float fontScale = 1f;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_exam);

        etSingle = findViewById(R.id.et_single);
        etMulti = findViewById(R.id.et_multi);
        etJudge = findViewById(R.id.et_judge);
        etFill = findViewById(R.id.et_fill);
        etEssay = findViewById(R.id.et_essay);
        etScore = findViewById(R.id.et_score);
        btnStart = findViewById(R.id.btn_start);
        btnSetupToggle = findViewById(R.id.btn_setup_toggle);
        llSetup = findViewById(R.id.ll_setup);
        llQuiz = findViewById(R.id.ll_quiz);
        svExam = findViewById(R.id.sv_exam);
        tvCatalogTitle = findViewById(R.id.tv_catalog_title);
        hsCatalog = findViewById(R.id.hs_catalog);
        llCatalog = findViewById(R.id.ll_catalog);
        tvQuestion = findViewById(R.id.tv_exam_question);
        llImages = findViewById(R.id.ll_exam_images);
        rgOptions = findViewById(R.id.rg_exam_options);
        etAnswer = findViewById(R.id.et_exam_answer);
        btnPrev = findViewById(R.id.btn_prev);
        btnNext = findViewById(R.id.btn_exam_next);
        btnFinish = findViewById(R.id.btn_finish);
        tvSummary = findViewById(R.id.tv_exam_summary);
        tvResult = findViewById(R.id.tv_exam_result);

        colorUnanswered = ContextCompat.getColor(this, R.color.chip_unanswered);
        colorCorrect = ContextCompat.getColor(this, R.color.chip_correct);
        colorWrong = ContextCompat.getColor(this, R.color.chip_wrong);
        colorManual = ContextCompat.getColor(this, R.color.chip_manual);
        colorChipText = ContextCompat.getColor(this, R.color.chip_text);
        colorTextCorrect = ContextCompat.getColor(this, R.color.grade_correct);
        colorTextWrong = ContextCompat.getColor(this, R.color.grade_wrong);
        fontScale = Settings.fontScale(this);
        etAnswer.setTextSize(16 * fontScale);
        tvResult.setTextSize(15 * fontScale);
        tvSummary.setTextSize(15 * fontScale);

        allList = QuestionBank.loadCurrentQuestions(this);

        btnStart.setOnClickListener(v -> startExam());
        btnSetupToggle.setOnClickListener(v -> {
            // 回到抽题设置，收起当前卷子
            llQuiz.setVisibility(View.GONE);
            btnSetupToggle.setVisibility(View.GONE);
            llSetup.setVisibility(View.VISIBLE);
            svExam.post(() -> svExam.smoothScrollTo(0, 0));
        });
        btnPrev.setOnClickListener(v -> { if (cur > 0) { saveCurrent(); cur--; showQuestion(); } });
        btnNext.setOnClickListener(v -> { if (cur < paper.size() - 1) { saveCurrent(); cur++; showQuestion(); } });
        btnFinish.setOnClickListener(v -> finishExam());
    }

    private void startExam() {
        int single = parseInt(etSingle);
        int multi = parseInt(etMulti);
        int judge = parseInt(etJudge);
        int fill = parseInt(etFill);
        int essay = parseInt(etEssay);
        scorePer = parseDouble(etScore, 2.0);

        paper = new ArrayList<>();
        paper.addAll(QuizUtil.pickRandom(allList, "单选题", single));
        paper.addAll(QuizUtil.pickRandom(allList, "多选题", multi));
        paper.addAll(QuizUtil.pickRandom(allList, "判断题", judge));
        paper.addAll(QuizUtil.pickRandom(allList, "填空题", fill));
        paper.addAll(QuizUtil.pickRandom(allList, "简答题", essay));

        if (paper.isEmpty()) {
            // 答题区此时是隐藏的，用 Toast 提示才看得见
            Toast.makeText(this, "请至少设置一种题型数量", Toast.LENGTH_SHORT).show();
            return;
        }

        // 进入答题态：收起设置面板，露出卷子
        llSetup.setVisibility(View.GONE);
        llQuiz.setVisibility(View.VISIBLE);
        btnSetupToggle.setVisibility(View.VISIBLE);
        svExam.post(() -> svExam.smoothScrollTo(0, 0));

        userAnswers = new ArrayList<>();
        for (int i = 0; i < paper.size(); i++) userAnswers.add("");
        resultCorrect = new boolean[paper.size()];
        submitted = false;
        btnFinish.setEnabled(true);
        cur = 0;
        tvResult.setText("");
        tvSummary.setText("");
        showCatalogTitle();
        rebuildCatalog();
        showQuestion();
    }

    /** 显示目录标题 + 目录容器 */
    private void showCatalogTitle() {
        tvCatalogTitle.setVisibility(View.VISIBLE);
        hsCatalog.setVisibility(View.VISIBLE);
    }

    /** 重建题目编号小方框目录（交卷前灰，交卷后按对错绿/红） */
    private void rebuildCatalog() {
        llCatalog.removeAllViews();
        for (int i = 0; i < paper.size(); i++) {
            final int target = i;
            TextView box = new TextView(this);
            box.setText(String.valueOf(i + 1));
            box.setTextSize(14);
            box.setTextColor(colorChipText);
            box.setGravity(android.view.Gravity.CENTER);
            box.setPadding(dp(4), dp(2), dp(4), dp(2));
            int color = colorUnanswered;
            if (submitted) {
                Question q = paper.get(i);
                String cat = q.getCategory();
                boolean auto = cat.equals("单选题") || cat.equals("多选题") || cat.equals("判断题");
                boolean hasRight = q.getRightAnswer() != null && !q.getRightAnswer().isEmpty();
                if (auto && hasRight) {
                    color = resultCorrect[i] ? colorCorrect : colorWrong;
                } else {
                    color = colorManual; // 填空/简答/无答案：灰
                }
            }
            box.setBackgroundColor(color);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(34), dp(34));
            lp.setMargins(dp(2), 0, dp(2), 0);
            llCatalog.addView(box, lp);
            box.setOnClickListener(v -> {
                if (cur != target) {
                    saveCurrent();
                    cur = target;
                    showQuestion();
                }
            });
        }
    }

    private int dp(int v) {
        return Math.round(getResources().getDisplayMetrics().density * v);
    }

    private void showQuestion() {
        Question q = paper.get(cur);
        tvQuestion.setText("第 " + (cur + 1) + " / " + paper.size() + " 题\n"
                + q.getTypeHeader() + "\n" + q.getTitle());
        tvQuestion.setTextSize(17 * fontScale);
        ImageUtil.fill(this, llImages, q.getImgs());

        String cat = q.getCategory();
        if (cat.equals("单选题") || cat.equals("多选题") || cat.equals("判断题")) {
            rgOptions.setVisibility(View.VISIBLE);
            etAnswer.setVisibility(View.GONE);
            rgOptions.removeAllViews();
            boolean isMulti = cat.equals("多选题");
            for (String opt : q.getOptions()) {
                String text = Question.formatOption(opt);
                if (isMulti) {
                    CheckBox cb = new CheckBox(this);
                    cb.setText(text);
                    cb.setTextSize(16 * fontScale);
                    cb.setEnabled(!submitted);
                    rgOptions.addView(cb);
                } else {
                    RadioButton rb = new RadioButton(this);
                    rb.setText(text);
                    rb.setTextSize(16 * fontScale);
                    rb.setEnabled(!submitted);
                    rgOptions.addView(rb);
                }
            }
            if (cat.equals("判断题") && rgOptions.getChildCount() == 0) {
                addRadio("对");
                addRadio("错");
            }
            restoreSelection(userAnswers.get(cur));
        } else {
            rgOptions.setVisibility(View.GONE);
            rgOptions.removeAllViews();
            etAnswer.setVisibility(View.VISIBLE);
            etAnswer.setEnabled(!submitted);
            etAnswer.setText(userAnswers.get(cur));
        }

        btnPrev.setEnabled(cur > 0);
        btnNext.setEnabled(cur < paper.size() - 1);

        if (submitted) {
            showGradeForCurrent(q);
        } else {
            tvResult.setText("");
        }
    }

    /** 交卷后：在题面上方显示本判分（绿/红）+ 你的答案 + 正确答案 */
    private void showGradeForCurrent(Question q) {
        String cat = q.getCategory();
        String user = userAnswers.get(cur);
        String right = q.getRightAnswer() == null ? "" : q.getRightAnswer();
        boolean auto = cat.equals("单选题") || cat.equals("多选题") || cat.equals("判断题");
        boolean hasRight = !right.isEmpty();

        String line;
        int color;
        if (auto && hasRight) {
            boolean ok = resultCorrect[cur];
            color = ok ? colorTextCorrect : colorTextWrong;
            line = (ok ? "✅ 正确" : "❌ 错误")
                    + "　你答：" + (user.isEmpty() ? "（未答）" : user)
                    + "　正确答案：" + right;
        } else if (cat.equals("填空题") || cat.equals("简答题")) {
            color = colorManual;
            line = "📝 你答：" + (user.isEmpty() ? "（未答）" : user)
                    + "　参考答案：" + (hasRight ? right : "（无）")
                    + "（请人工对照）";
        } else {
            color = colorManual;
            line = "⚠ 你答：" + (user.isEmpty() ? "（未答）" : user) + "　（该题无标准答案）";
        }
        tvResult.setTextColor(color);
        tvResult.setText(line);
    }

    private void addRadio(String text) {
        RadioButton rb = new RadioButton(this);
        rb.setText(text);
        rb.setTextSize(16 * fontScale);
        rgOptions.addView(rb);
    }

    private void restoreSelection(String answer) {
        if (answer == null || answer.isEmpty()) return;
        for (int i = 0; i < rgOptions.getChildCount(); i++) {
            View v = rgOptions.getChildAt(i);
            String label = labelOf(v);
            if (label == null) continue;
            if (answer.contains(label)) {
                if (v instanceof RadioButton) ((RadioButton) v).setChecked(true);
                else if (v instanceof CheckBox) ((CheckBox) v).setChecked(true);
            }
        }
    }

    /** 提取选项标签：判断题返回 "对"/"错"，选择题返回 "A" */
    private String labelOf(View v) {
        String t;
        if (v instanceof RadioButton) t = ((RadioButton) v).getText().toString().trim();
        else if (v instanceof CheckBox) t = ((CheckBox) v).getText().toString().trim();
        else return null;
        if (t.equals("对") || t.equals("错")) return t;
        if (!t.isEmpty() && t.charAt(0) >= 'A' && t.charAt(0) <= 'H') return String.valueOf(t.charAt(0));
        return null;
    }

    private void saveCurrent() {
        if (cur >= paper.size()) return;
        Question q = paper.get(cur);
        String cat = q.getCategory();
        if (cat.equals("填空题") || cat.equals("简答题")) {
            userAnswers.set(cur, etAnswer.getText().toString().trim());
        } else {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < rgOptions.getChildCount(); i++) {
                View v = rgOptions.getChildAt(i);
                boolean checked = v instanceof RadioButton ? ((RadioButton) v).isChecked()
                        : v instanceof CheckBox && ((CheckBox) v).isChecked();
                if (checked) {
                    String label = labelOf(v);
                    if (label != null) sb.append(label);
                }
            }
            userAnswers.set(cur, sb.toString());
        }
    }

    private void finishExam() {
        saveCurrent();
        int total = paper.size();
        int correct = 0;
        int autoScored = 0; // 客观题数（可自动判分）

        // 判分所有题，填入 resultCorrect
        for (int i = 0; i < paper.size(); i++) {
            Question q = paper.get(i);
            String user = userAnswers.get(i);
            String cat = q.getCategory();
            boolean auto = cat.equals("单选题") || cat.equals("多选题") || cat.equals("判断题");
            boolean hasRight = q.getRightAnswer() != null && !q.getRightAnswer().isEmpty();
            resultCorrect[i] = false;
            if (auto && hasRight) {
                autoScored++;
                if (QuizUtil.isCorrect(q, user)) {
                    resultCorrect[i] = true;
                    correct++;
                }
            }
        }

        // 回到第 1 题，从头翻阅（每题显示判分）
        submitted = true;
        rebuildCatalog();
        cur = 0;
        btnFinish.setEnabled(false);
        showQuestion();

        // 底部显示汇总
        double score = scorePer * correct;
        StringBuilder sb = new StringBuilder();
        sb.append("📋 已交卷！共 ").append(total).append(" 题，每题 ").append(scorePer).append(" 分\n");
        sb.append("客观题正确 ").append(correct).append("/").append(autoScored)
                .append("，得分 ").append(score).append(" 分\n");
        sb.append("（目录中：绿=正确，红=错误，灰=填空/简答/未判）");
        tvSummary.setText(sb);
    }

    private int parseInt(EditText et) {
        try {
            return Integer.parseInt(et.getText().toString().trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private double parseDouble(EditText et, double def) {
        try {
            return Double.parseDouble(et.getText().toString().trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }
}