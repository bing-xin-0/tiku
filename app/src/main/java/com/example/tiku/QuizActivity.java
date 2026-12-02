package com.example.tiku;

import android.content.DialogInterface;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import java.util.List;

/**
 * 顺序答题模式：从题库第 1 题开始逐题作答，
 * 每答完一题立即展示正确答案与解析，再进入下一题。
 * 附带：
 *  - 目录：查看全部题目的答题状态，点击任意题跳转；
 *  - 历史持久化：答过的题（答案+对错）保存在本地，卸载 App 才清除。
 */
public class QuizActivity extends AppCompatActivity {

    private TextView tvProgress;
    private TextView tvQuestion;
    private LinearLayout llImages;
    private RadioGroup rgOptions;
    private EditText etAnswer;
    private Button btnSubmit;
    private TextView tvFeedback;
    private Button btnNext;
    private Button btnPrev;
    private Button btnCatalog;
    private ScrollView svQuiz;

    private List<Question> allList;
    private QuizHistory history;
    private String bankName = "";
    private int index = 0;
    private boolean answered = false;
    private boolean showingHistoryAnswer = false; // 当前题是否在展示"已答过的历史反馈"

    /** 顺序答题的进度记忆：每个题库记一个上次停留的位置 */
    private static final String PROGRESS_PREFS = "quiz_progress";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_quiz);

        tvProgress = findViewById(R.id.tv_progress);
        tvQuestion = findViewById(R.id.tv_question);
        llImages = findViewById(R.id.ll_images);
        rgOptions = findViewById(R.id.rg_options);
        etAnswer = findViewById(R.id.et_answer);
        btnSubmit = findViewById(R.id.btn_submit);
        tvFeedback = findViewById(R.id.tv_feedback);
        btnNext = findViewById(R.id.btn_next);
        btnPrev = findViewById(R.id.btn_prev);
        btnCatalog = findViewById(R.id.btn_catalog);
        svQuiz = findViewById(R.id.sv_quiz);

        // 历史按题库隔离：不同题库的题号会重复，混在一起会串味
        bankName = QuestionBank.getCurrentBank(this);
        allList = QuestionBank.loadQuestions(this, bankName);
        history = new QuizHistory(this, bankName);
        if (allList.isEmpty()) {
            tvProgress.setText("题库为空");
            return;
        }

        // 恢复上次停留的位置（答完全部后从头开始）
        int saved = getSharedPreferences(PROGRESS_PREFS, MODE_PRIVATE).getInt(keyOfPos(), 0);
        index = (saved >= 0 && saved < allList.size()) ? saved : 0;

        btnSubmit.setOnClickListener(v -> submit());
        btnNext.setOnClickListener(v -> next());
        btnPrev.setOnClickListener(v -> prev());
        btnCatalog.setOnClickListener(v -> showCatalog());

        showQuestion();
    }

    private String keyOfPos() {
        return "pos_" + bankName;
    }

    private void savePos() {
        getSharedPreferences(PROGRESS_PREFS, MODE_PRIVATE)
                .edit().putInt(keyOfPos(), index).apply();
    }

    @Override
    protected void onPause() {
        super.onPause();
        savePos();
    }

    private void showQuestion() {
        if (index >= allList.size()) {
            tvProgress.setText("答题完成！");
            tvQuestion.setText("恭喜，已完成全部 " + allList.size() + " 道题的顺序作答。\n点「上一题」可以回看。");
            ImageUtil.fill(this, llImages, null);
            rgOptions.removeAllViews();
            etAnswer.setVisibility(View.GONE);
            btnSubmit.setVisibility(View.GONE);
            tvFeedback.setText("");
            btnNext.setEnabled(false);
            btnPrev.setEnabled(true);
            return;
        }
        answered = false;
        showingHistoryAnswer = false;
        tvFeedback.setText("");

        Question q = allList.get(index);
        tvProgress.setText("第 " + (index + 1) + " / " + allList.size() + " 题（已答 " + history.answeredCount() + " 题）");
        tvQuestion.setText(q.getTypeHeader() + "\n" + q.getTitle());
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
                    cb.setTextSize(16);
                    rgOptions.addView(cb);
                } else {
                    RadioButton rb = new RadioButton(this);
                    rb.setText(text);
                    rb.setTextSize(16);
                    rgOptions.addView(rb);
                }
            }
            if (cat.equals("判断题") && rgOptions.getChildCount() == 0) {
                addRadio("对");
                addRadio("错");
            }
        } else {
            rgOptions.setVisibility(View.GONE);
            rgOptions.removeAllViews();
            etAnswer.setVisibility(View.VISIBLE);
            etAnswer.setText("");
        }

        btnSubmit.setText("提交答案");
        btnSubmit.setVisibility(View.VISIBLE);
        btnNext.setEnabled(false);
        btnPrev.setEnabled(index > 0);
        tvFeedback.setText("");

        // 回填历史：若该题答过，显示上次答案与判分，可重新作答覆盖
        QuizHistory.Record rec = history.get(q.getNumber());
        if (rec != null && rec.answered) {
            if (cat.equals("填空题") || cat.equals("简答题")) {
                etAnswer.setText(rec.answer);
            } else {
                restoreSelection(rec.answer);
            }
            showingHistoryAnswer = true;
            tvFeedback.setText(buildHistoryFeedback(q, rec));
            // 保留提交按钮以便重新作答；既然答过，也允许直接翻页
            btnNext.setEnabled(true);
        }
    }

    private String buildHistoryFeedback(Question q, QuizHistory.Record rec) {
        String cat = q.getCategory();
        StringBuilder fb = new StringBuilder();
        fb.append("📌 上次作答：").append(rec.answer.isEmpty() ? "（未填）" : rec.answer).append("\n");
        if (cat.equals("填空题") || cat.equals("简答题")) {
            fb.append("📝 请人工对照解析（本类题不自动判分）\n");
        } else if (q.getRightAnswer() == null || q.getRightAnswer().isEmpty()) {
            fb.append("⚠ 该题暂无标准答案\n");
        } else {
            fb.append(rec.correct ? "✅ 上次答对" : "❌ 上次答错，正确答案：" + q.getRightAnswer()).append("\n");
        }
        return fb.toString();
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

    private String labelOf(View v) {
        String t;
        if (v instanceof RadioButton) t = ((RadioButton) v).getText().toString().trim();
        else if (v instanceof CheckBox) t = ((CheckBox) v).getText().toString().trim();
        else return null;
        if (t.equals("对") || t.equals("错")) return t;
        if (!t.isEmpty() && t.charAt(0) >= 'A' && t.charAt(0) <= 'H') return String.valueOf(t.charAt(0));
        return null;
    }

    private void addRadio(String text) {
        RadioButton rb = new RadioButton(this);
        rb.setText(text);
        rb.setTextSize(16);
        rgOptions.addView(rb);
    }

    private void submit() {
        if (answered) return;
        if (index >= allList.size()) return;
        Question q = allList.get(index);
        String user = getUserAnswer(q);

        String cat = q.getCategory();
        String right = q.getRightAnswer() == null ? "" : q.getRightAnswer();

        StringBuilder fb = new StringBuilder();
        boolean autoCorrect = false;
        if (cat.equals("填空题") || cat.equals("简答题")) {
            fb.append("📝 你答：").append(user.isEmpty() ? "（未作答）" : user).append("\n");
            fb.append("✅ 参考答案：").append(right).append("\n");
            fb.append("（填空/简答请人工对照以下解析判断对错）\n");
        } else if (right.isEmpty()) {
            fb.append("📝 你答：").append(user.isEmpty() ? "（未作答）" : user).append("\n");
            fb.append("（该题暂无标准答案，请对照解析）\n");
        } else {
            autoCorrect = QuizUtil.isCorrect(q, user);
            fb.append("📝 你答：").append(user.isEmpty() ? "（未作答）" : user).append("\n");
            fb.append(autoCorrect ? "✅ 回答正确！" : "❌ 回答错误，正确答案：" + right).append("\n");
        }
        fb.append("\n\n📖 解析：\n").append(q.getExplain() == null ? "" : q.getExplain());
        tvFeedback.setText(RichText.render(fb.toString()));

        // 保存历史（填空题/简答题 correct 恒 false，仅记录已答与答案）
        history.record(q, autoCorrect, user);
        tvProgress.setText("第 " + (index + 1) + " / " + allList.size() + " 题（已答 " + history.answeredCount() + " 题）");

        answered = true;
        showingHistoryAnswer = false;
        btnSubmit.setVisibility(View.GONE);
        btnNext.setEnabled(true);
        scrollToFeedback();
    }

    /** 提交后把反馈滚进视野，否则对错和解析都在屏幕外 */
    private void scrollToFeedback() {
        svQuiz.postDelayed(() -> {
            int y = Math.max(0, tvFeedback.getTop() - dp(8));
            svQuiz.smoothScrollTo(0, y);
        }, 60);
    }

    private String getUserAnswer(Question q) {
        String cat = q.getCategory();
        if (cat.equals("填空题") || cat.equals("简答题")) {
            return etAnswer.getText().toString().trim();
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < rgOptions.getChildCount(); i++) {
            View v = rgOptions.getChildAt(i);
            boolean checked;
            if (v instanceof RadioButton) {
                checked = ((RadioButton) v).isChecked();
            } else if (v instanceof CheckBox) {
                checked = ((CheckBox) v).isChecked();
            } else {
                continue;
            }
            if (checked) {
                String t = v instanceof RadioButton ? ((RadioButton) v).getText().toString().trim()
                        : ((CheckBox) v).getText().toString().trim();
                if (cat.equals("判断题")) {
                    sb.append(t);
                } else if (!t.isEmpty() && t.charAt(0) >= 'A' && t.charAt(0) <= 'H') {
                    sb.append(t.charAt(0));
                }
            }
        }
        return sb.toString();
    }

    private void next() {
        if (index >= allList.size()) return;
        index++;
        savePos();
        showQuestion();
        scrollToTop();
    }

    private void prev() {
        if (index <= 0) return;
        index--;
        savePos();
        showQuestion();
        scrollToTop();
    }

    private void scrollToTop() {
        svQuiz.post(() -> svQuiz.smoothScrollTo(0, 0));
    }

    /** 目录：小方框网格展示全部题目答题状态，点击编号自动关窗并跳转；附「清除历史」 */
    private void showCatalog() {
        int cols = 6;
        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(cols);
        grid.setPadding(dp(8), dp(4), dp(8), dp(4));

        ScrollView scroll = new ScrollView(this);
        scroll.addView(grid);

        final AlertDialog[] holder = new AlertDialog[1];

        for (int i = 0; i < allList.size(); i++) {
            Question q = allList.get(i);
            QuizHistory.Record rec = history.get(q.getNumber());
            TextView box = new TextView(this);
            box.setText(String.valueOf(i + 1));
            box.setTextSize(13);
            box.setTextColor(0xFFFFFFFF);
            box.setGravity(android.view.Gravity.CENTER);
            box.setPadding(dp(2), dp(2), dp(2), dp(2));

            int bg = 0xFFB0BEC5; // 未答：蓝灰
            if (rec != null && rec.answered) {
                String cat = q.getCategory();
                boolean hasRight = q.getRightAnswer() != null && !q.getRightAnswer().isEmpty();
                if (cat.equals("填空题") || cat.equals("简答题") || !hasRight) {
                    bg = 0xFF9E9E9E; // 已答但未判：灰
                } else {
                    bg = rec.correct ? 0xFF4CAF50 : 0xFFF44336; // 绿 / 红
                }
            }
            if (i == index) {
                bg = 0xFF000000; // 当前题：黑底
                box.setTextColor(0xFFFFFF00);
            }
            box.setBackgroundColor(bg);

            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = dp(44);
            lp.height = dp(44);
            lp.setMargins(dp(2), dp(2), dp(2), dp(2));
            grid.addView(box, lp);

            final int target = i;
            box.setOnClickListener(v -> {
                index = target;
                savePos();
                if (holder[0] != null) holder[0].dismiss();
                showQuestion();
                scrollToTop();
            });
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("题目目录（已答 " + history.answeredCount() + "/" + allList.size() + "）");
        builder.setView(scroll);
        builder.setNeutralButton("清除历史", (DialogInterface d, int w) -> {
            new AlertDialog.Builder(this)
                    .setTitle("确认清除")
                    .setMessage("将清空全部答题历史，且无法恢复。确定？")
                    .setPositiveButton("清除", (DialogInterface d2, int w2) -> {
                        history.clear();
                        showQuestion();
                    })
                    .setNegativeButton("取消", null)
                    .show();
        });
        builder.setPositiveButton("关闭", null);
        holder[0] = builder.show();
    }

    private int dp(int v) {
        return Math.round(getResources().getDisplayMetrics().density * v);
    }
}