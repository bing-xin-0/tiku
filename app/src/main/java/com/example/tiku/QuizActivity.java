package com.example.tiku;

import android.content.DialogInterface;
import android.content.Intent;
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
import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 顺序答题模式。
 * 支持筛选：只看错题、按题型过滤，筛完的列表才是实际作答范围。
 * 附带题目目录、答题历史（按题库隔离）、进度记忆。
 */
public class QuizActivity extends AppCompatActivity {

    /** 从搜索页跳转过来时，指定要定位到的题号 */
    public static final String EXTRA_START_NUMBER = "start_number";
    /** 首页「错题本」入口：直接以「只看错题」启动 */
    public static final String EXTRA_ONLY_WRONG = "only_wrong";

    private static final String PROGRESS_PREFS = "quiz_progress";
    private static final String[] ALL_TYPES = {"单选题", "多选题", "判断题", "填空题", "简答题"};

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
    private Button btnFilter;
    private ScrollView svQuiz;

    private List<Question> allList = new ArrayList<>();   // 整个题库
    private List<Question> viewList = new ArrayList<>();  // 当前筛选后实际作答的范围
    private QuizHistory history;
    private String bankName = "";

    private boolean onlyWrong = false;
    private final Set<String> typeFilter = new LinkedHashSet<>();

    private int index = 0;
    private boolean answered = false;
    private float fontScale = 1f;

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
        btnFilter = findViewById(R.id.btn_filter);
        svQuiz = findViewById(R.id.sv_quiz);

        fontScale = Settings.fontScale(this);

        // 历史按题库隔离：不同题库的题号会重复，混在一起会串味
        bankName = QuestionBank.getCurrentBank(this);
        allList = QuestionBank.loadQuestions(this, bankName);
        history = new QuizHistory(this, bankName);

        if (allList.isEmpty()) {
            tvProgress.setText("题库为空");
            tvQuestion.setText("当前题库没有题目，请先在首页选择题库或添加题库文件。");
            hideQuizControls();
            return;
        }

        btnSubmit.setOnClickListener(v -> submit());
        btnNext.setOnClickListener(v -> next());
        btnPrev.setOnClickListener(v -> prev());
        btnCatalog.setOnClickListener(v -> showCatalog());
        btnFilter.setOnClickListener(v -> showFilterDialog());

        // 从搜索结果跳进来：清掉筛选，定位到指定题号
        Intent it = getIntent();
        String startNumber = it == null ? null : it.getStringExtra(EXTRA_START_NUMBER);
        boolean jump = startNumber != null && !startNumber.isEmpty();

        // 首页「错题本」入口
        if (!jump && it != null && it.getBooleanExtra(EXTRA_ONLY_WRONG, false)) {
            onlyWrong = true;
        }

        rebuildViewList();
        updateFilterButton();

        if (jump) {
            int pos = indexOfNumber(startNumber);
            index = pos >= 0 ? pos : 0;
        } else {
            int saved = getSharedPreferences(PROGRESS_PREFS, MODE_PRIVATE).getInt(keyOfPos(), 0);
            index = (saved >= 0 && saved < viewList.size()) ? saved : 0;
        }

        showQuestion();
    }

    // ---------------- 筛选 ----------------

    /** 按当前筛选条件重建实际作答列表 */
    private void rebuildViewList() {
        viewList.clear();
        for (Question q : allList) {
            if (onlyWrong && !history.isWrong(q.getNumber())) continue;
            if (!typeFilter.isEmpty() && !typeFilter.contains(q.getCategory())) continue;
            viewList.add(q);
        }
    }

    private int indexOfNumber(String number) {
        for (int i = 0; i < viewList.size(); i++) {
            if (viewList.get(i).getNumber().equals(number)) return i;
        }
        return -1;
    }

    private String filterKey() {
        if (!onlyWrong && typeFilter.isEmpty()) return "all";
        StringBuilder sb = new StringBuilder(onlyWrong ? "wrong" : "all");
        if (!typeFilter.isEmpty()) {
            sb.append('_');
            for (String t : ALL_TYPES) {
                if (typeFilter.contains(t)) sb.append(t.charAt(0));
            }
        }
        return sb.toString();
    }

    private String keyOfPos() {
        return "pos_" + bankName + "_" + filterKey();
    }

    private void savePos() {
        getSharedPreferences(PROGRESS_PREFS, MODE_PRIVATE)
                .edit().putInt(keyOfPos(), index).apply();
    }

    private void updateFilterButton() {
        if (!onlyWrong && typeFilter.isEmpty()) {
            btnFilter.setText("筛选");
        } else if (onlyWrong && typeFilter.isEmpty()) {
            btnFilter.setText("错题");
        } else if (!onlyWrong && typeFilter.size() == 1) {
            btnFilter.setText(typeFilter.iterator().next());
        } else if (onlyWrong) {
            btnFilter.setText("错题·" + typeFilter.size() + "类");
        } else {
            btnFilter.setText(typeFilter.size() + "类题型");
        }
    }

    private void showFilterDialog() {
        View content = getLayoutInflater().inflate(R.layout.dialog_filter, null);
        RadioGroup rgScope = content.findViewById(R.id.rg_scope);
        RadioButton rbAll = content.findViewById(R.id.rb_all);
        RadioButton rbWrong = content.findViewById(R.id.rb_wrong);
        CheckBox cbSingle = content.findViewById(R.id.cb_single);
        CheckBox cbMulti = content.findViewById(R.id.cb_multi);
        CheckBox cbJudge = content.findViewById(R.id.cb_judge);
        CheckBox cbFill = content.findViewById(R.id.cb_fill);
        CheckBox cbEssay = content.findViewById(R.id.cb_essay);

        rbAll.setText("全部题目（" + allList.size() + "）");
        rbWrong.setText("只看错题（" + history.wrongCount() + "）");
        (onlyWrong ? rbWrong : rbAll).setChecked(true);

        cbSingle.setText("单选题（" + countOfType("单选题") + "）");
        cbMulti.setText("多选题（" + countOfType("多选题") + "）");
        cbJudge.setText("判断题（" + countOfType("判断题") + "）");
        cbFill.setText("填空题（" + countOfType("填空题") + "）");
        cbEssay.setText("简答题（" + countOfType("简答题") + "）");

        cbSingle.setChecked(typeFilter.contains("单选题"));
        cbMulti.setChecked(typeFilter.contains("多选题"));
        cbJudge.setChecked(typeFilter.contains("判断题"));
        cbFill.setChecked(typeFilter.contains("填空题"));
        cbEssay.setChecked(typeFilter.contains("简答题"));

        new AlertDialog.Builder(this)
                .setTitle("筛选")
                .setView(content)
                .setPositiveButton("应用", (DialogInterface d, int w) -> {
                    onlyWrong = rbWrong.isChecked();
                    typeFilter.clear();
                    if (cbSingle.isChecked()) typeFilter.add("单选题");
                    if (cbMulti.isChecked()) typeFilter.add("多选题");
                    if (cbJudge.isChecked()) typeFilter.add("判断题");
                    if (cbFill.isChecked()) typeFilter.add("填空题");
                    if (cbEssay.isChecked()) typeFilter.add("简答题");

                    rebuildViewList();
                    updateFilterButton();
                    index = 0;
                    savePos();
                    showQuestion();
                    scrollToTop();
                })
                .setNegativeButton("取消", null)
                .setNeutralButton("重置", (DialogInterface d, int w) -> {
                    onlyWrong = false;
                    typeFilter.clear();
                    rebuildViewList();
                    updateFilterButton();
                    index = 0;
                    savePos();
                    showQuestion();
                    scrollToTop();
                })
                .show();
    }

    private int countOfType(String type) {
        int n = 0;
        for (Question q : allList) {
            if (type.equals(q.getCategory())) n++;
        }
        return n;
    }

    // ---------------- 生命周期 ----------------

    @Override
    protected void onPause() {
        super.onPause();
        savePos();
    }

    // ---------------- 答题 ----------------

    private void showQuestion() {
        tvFeedback.setText("");
        ImageUtil.fill(this, llImages, null);

        if (viewList.isEmpty()) {
            if (onlyWrong && typeFilter.isEmpty()) {
                showPlaceholder("错题本是空的",
                        "做错的单选/多选/判断题会自动收进这里。\n（填空、简答题不自动判分，不计入错题）\n\n点「筛选」可以切回全部题目。");
            } else {
                showPlaceholder("没有符合条件的题目",
                        allList.isEmpty()
                                ? "当前题库没有题目。"
                                : "当前筛选条件下没有题目。\n点「筛选」放宽条件，或换成「全部题目」。");
            }
            return;
        }
        if (index >= viewList.size()) {
            showPlaceholder("答题完成！",
                    "这一轮共 " + viewList.size() + " 道题已看完。\n点「上一题」可以回看。");
            btnPrev.setEnabled(true);
            return;
        }

        answered = false;
        Question q = viewList.get(index);

        String ctx = (onlyWrong || !typeFilter.isEmpty()) ? " · " + filterKeyLabel() : "";
        tvProgress.setText("第 " + (index + 1) + " / " + viewList.size() + " 题" + ctx
                + "（已答 " + history.answeredCount() + " 题）");
        tvQuestion.setText(q.getTypeHeader() + "\n" + q.getTitle());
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
                    rgOptions.addView(cb);
                } else {
                    RadioButton rb = new RadioButton(this);
                    rb.setText(text);
                    rb.setTextSize(16 * fontScale);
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
            etAnswer.setTextSize(16 * fontScale);
            etAnswer.setText("");
        }

        tvFeedback.setTextSize(15 * fontScale);
        btnSubmit.setText("提交答案");
        btnSubmit.setVisibility(View.VISIBLE);
        btnNext.setEnabled(false);
        btnPrev.setEnabled(index > 0);

        // 回填历史：若该题答过，显示上次答案与判分，可重新作答覆盖
        QuizHistory.Record rec = history.get(q.getNumber());
        if (rec != null && rec.answered) {
            if (cat.equals("填空题") || cat.equals("简答题")) {
                etAnswer.setText(rec.answer);
            } else {
                restoreSelection(rec.answer);
            }
            tvFeedback.setText(buildHistoryFeedback(q, rec));
            // 保留提交按钮以便重新作答；既然答过，也允许直接翻页
            btnNext.setEnabled(true);
        }
    }

    private String filterKeyLabel() {
        StringBuilder sb = new StringBuilder();
        if (onlyWrong) sb.append("错题");
        if (!typeFilter.isEmpty()) {
            if (sb.length() > 0) sb.append("·");
            int i = 0;
            for (String t : typeFilter) {
                if (i++ > 0) sb.append("/");
                sb.append(t);
            }
        }
        return sb.toString();
    }

    /** 列表为空或已答完时的占位显示 */
    private void showPlaceholder(String title, String body) {
        tvProgress.setText(title);
        tvQuestion.setText(body);
        tvQuestion.setTextSize(17 * fontScale);
        rgOptions.setVisibility(View.GONE);
        rgOptions.removeAllViews();
        etAnswer.setVisibility(View.GONE);
        btnSubmit.setVisibility(View.GONE);
        btnNext.setEnabled(false);
        btnPrev.setEnabled(index > 0);
    }

    private void hideQuizControls() {
        ImageUtil.fill(this, llImages, null);
        rgOptions.setVisibility(View.GONE);
        etAnswer.setVisibility(View.GONE);
        btnSubmit.setVisibility(View.GONE);
        btnNext.setEnabled(false);
        btnPrev.setEnabled(false);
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
        rb.setTextSize(16 * fontScale);
        rgOptions.addView(rb);
    }

    private void submit() {
        if (answered) return;
        if (index >= viewList.size()) return;
        Question q = viewList.get(index);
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
        tvProgress.setText("第 " + (index + 1) + " / " + viewList.size() + " 题"
                + ((onlyWrong || !typeFilter.isEmpty()) ? " · " + filterKeyLabel() : "")
                + "（已答 " + history.answeredCount() + " 题）");

        answered = true;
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
        if (index >= viewList.size()) return;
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

    /** 目录：小方框网格展示当前范围内题目的答题状态，点击跳转；附「清除历史」 */
    private void showCatalog() {
        if (viewList.isEmpty()) return;

        int cols = 6;
        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(cols);
        grid.setPadding(dp(8), dp(4), dp(8), dp(4));

        ScrollView scroll = new ScrollView(this);
        scroll.addView(grid);

        final AlertDialog[] holder = new AlertDialog[1];

        int cText = ContextCompat.getColor(this, R.color.chip_text);
        int cUnanswered = ContextCompat.getColor(this, R.color.chip_unanswered);
        int cCorrect = ContextCompat.getColor(this, R.color.chip_correct);
        int cWrong = ContextCompat.getColor(this, R.color.chip_wrong);
        int cManual = ContextCompat.getColor(this, R.color.chip_manual);
        int cCurBg = ContextCompat.getColor(this, R.color.chip_current_bg);
        int cCurText = ContextCompat.getColor(this, R.color.chip_current_text);

        for (int i = 0; i < viewList.size(); i++) {
            Question q = viewList.get(i);
            QuizHistory.Record rec = history.get(q.getNumber());
            TextView box = new TextView(this);
            box.setText(String.valueOf(i + 1));
            box.setTextSize(13);
            box.setTextColor(cText);
            box.setGravity(android.view.Gravity.CENTER);
            box.setPadding(dp(2), dp(2), dp(2), dp(2));

            int bg = cUnanswered;
            if (rec != null && rec.answered) {
                String cat = q.getCategory();
                boolean hasRight = q.getRightAnswer() != null && !q.getRightAnswer().isEmpty();
                if (cat.equals("填空题") || cat.equals("简答题") || !hasRight) {
                    bg = cManual;
                } else {
                    bg = rec.correct ? cCorrect : cWrong;
                }
            }
            if (i == index) {
                bg = cCurBg;
                box.setTextColor(cCurText);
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
        builder.setTitle("题目目录（已答 " + history.answeredCount() + "/" + viewList.size() + "）");
        builder.setView(scroll);
        builder.setNeutralButton("清除历史", (DialogInterface d, int w) -> {
            new AlertDialog.Builder(this)
                    .setTitle("确认清除")
                    .setMessage("将清空本题库的全部答题历史，且无法恢复。确定？")
                    .setPositiveButton("清除", (DialogInterface d2, int w2) -> {
                        history.clear();
                        rebuildViewList();
                        updateFilterButton();
                        index = 0;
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
