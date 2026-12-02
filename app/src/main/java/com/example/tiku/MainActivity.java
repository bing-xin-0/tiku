package com.example.tiku;

import android.content.Intent;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioGroup;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends AppCompatActivity {

    /** 搜索结果最多渲染这么多条，避免一次灌进上千个 View */
    private static final int MAX_RESULTS = 50;

    private TextView tvBankName;
    private Button btnBank;
    private Button btnSettings;
    private EditText etKey;
    private Button btnSearch;
    private Button btnQuiz;
    private Button btnWrong;
    private Button btnExam;
    private TextView tvResult;
    private LinearLayout llResults;
    private RadioGroup rgSearchType;
    private List<Question> allList = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        tvBankName = findViewById(R.id.tv_bank_name);
        btnBank = findViewById(R.id.btn_bank);
        btnSettings = findViewById(R.id.btn_settings);
        etKey = findViewById(R.id.et_key);
        btnSearch = findViewById(R.id.btn_search);
        btnQuiz = findViewById(R.id.btn_quiz);
        btnWrong = findViewById(R.id.btn_wrong);
        btnExam = findViewById(R.id.btn_exam);
        tvResult = findViewById(R.id.tv_result);
        llResults = findViewById(R.id.ll_results);
        rgSearchType = findViewById(R.id.rg_search_type);

        loadBank();

        btnBank.setOnClickListener(v -> {
            Intent intent = new Intent(this, BankSelectActivity.class);
            startActivityForResult(intent, 100);
        });

        btnSettings.setOnClickListener(v -> showSettingsDialog());

        btnSearch.setOnClickListener(v -> {
            String kw = etKey.getText().toString().trim();
            if (kw.isEmpty()) {
                showMessage("请输入搜索内容");
                return;
            }
            List<Question> out;
            if (rgSearchType.getCheckedRadioButtonId() == R.id.rb_number) {
                out = searchByNumberExact(kw);
            } else {
                out = searchByTitleContains(kw);
            }
            render(out);
        });

        btnQuiz.setOnClickListener(v -> startActivity(new Intent(this, QuizActivity.class)));
        btnWrong.setOnClickListener(v -> openWrongBook());
        btnExam.setOnClickListener(v -> startActivity(new Intent(this, ExamActivity.class)));
    }

    private void loadBank() {
        String bank = QuestionBank.getCurrentBank(this);
        if (bank.isEmpty()) {
            // assets 下没有任何 .json 题库
            tvBankName.setText("题库：未找到");
            allList = new ArrayList<>();
            showMessage("assets 目录下还没有题库。\n\n"
                    + "把 UTF-8 编码的 JSON 题库放到 app/src/main/assets/ 下，\n"
                    + "文件名就是题库名（例如 my_bank.json），重新构建后即可使用。\n\n"
                    + "格式参考 README.md 或 templates/question-bank.example.json。");
            return;
        }
        tvBankName.setText("题库：" + bank);
        allList = QuestionBank.loadQuestions(this, bank);
        showMessage("共 " + allList.size() + " 道题。\n输入题号或关键词搜索，也可以直接进入顺序答题。");
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == 100) {
            loadBank();
        }
    }

    // ---------------- 搜索 ----------------

    //题号精确完全匹配
    private List<Question> searchByNumberExact(String target) {
        List<Question> out = new ArrayList<>();
        for (Question q : allList) {
            if (q.getNumber().equals(target)) {
                out.add(q);
            }
        }
        return out;
    }

    //题干模糊搜索忽略大小写
    private List<Question> searchByTitleContains(String keyword) {
        List<Question> out = new ArrayList<>();
        String lowerKw = keyword.toLowerCase();
        for (Question q : allList) {
            if (q.getTitle().toLowerCase().contains(lowerKw)) {
                out.add(q);
            }
        }
        return out;
    }

    // ---------------- 结果渲染 ----------------

    private void showMessage(String msg) {
        llResults.removeAllViews();
        tvResult.setVisibility(View.VISIBLE);
        tvResult.setText(msg);
    }

    /** 每条结果一张卡片，点击直接进入答题并定位到该题 */
    private void render(List<Question> data) {
        llResults.removeAllViews();
        if (data.isEmpty()) {
            showMessage("未找到题目");
            return;
        }
        tvResult.setVisibility(View.GONE);

        float fs = Settings.fontScale(this);
        int limit = Math.min(data.size(), MAX_RESULTS);
        for (int i = 0; i < limit; i++) {
            llResults.addView(buildCard(data.get(i), fs));
            if (i < limit - 1) llResults.addView(divider());
        }

        if (data.size() > limit) {
            TextView more = new TextView(this);
            more.setText("仅显示前 " + limit + " 条，共 " + data.size() + " 条。加长关键词可以缩小范围。");
            more.setTextSize(13 * fs);
            more.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
            more.setPadding(0, dp(12), 0, 0);
            llResults.addView(more);
        }
    }

    private View buildCard(Question q, float fs) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(12), dp(10), dp(12), dp(10));
        card.setClickable(true);
        card.setFocusable(true);

        TypedValue out = new TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackground, out, true);
        card.setBackgroundResource(out.resourceId);

        TextView head = new TextView(this);
        head.setText("第 " + q.getNumber() + " 题 · " + q.getTypeHeader());
        head.setTextSize(12 * fs);
        head.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
        card.addView(head);

        TextView title = new TextView(this);
        title.setText(q.getTitle());
        title.setTextSize(15 * fs);
        title.setPadding(0, dp(4), 0, dp(4));
        card.addView(title);

        for (String opt : q.getOptions()) {
            TextView o = new TextView(this);
            o.setText(Question.formatOption(opt));
            o.setTextSize(14 * fs);
            o.setPadding(0, dp(1), 0, dp(1));
            card.addView(o);
        }

        TextView ans = new TextView(this);
        ans.setText("✅ 正确答案：" + q.getRightAnswer());
        ans.setTextSize(14 * fs);
        ans.setTextColor(ContextCompat.getColor(this, R.color.grade_correct));
        ans.setPadding(0, dp(6), 0, 0);
        card.addView(ans);

        String ex = q.getExplain();
        if (ex != null && !ex.trim().isEmpty()) {
            TextView exp = new TextView(this);
            exp.setText(RichText.render("📖 解析：\n" + ex));
            exp.setTextSize(13 * fs);
            exp.setPadding(0, dp(6), 0, 0);
            card.addView(exp);
        }

        TextView go = new TextView(this);
        go.setText("点击进入答题 ›");
        go.setTextSize(12 * fs);
        go.setTextColor(ContextCompat.getColor(this, R.color.accent));
        go.setPadding(0, dp(8), 0, 0);
        card.addView(go);

        card.setOnClickListener(v -> openQuizAt(q.getNumber()));
        return card;
    }

    private View divider() {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Math.max(1, dp(1))));
        v.setBackgroundColor(ContextCompat.getColor(this, R.color.divider));
        return v;
    }

    private void openQuizAt(String number) {
        Intent it = new Intent(this, QuizActivity.class);
        it.putExtra(QuizActivity.EXTRA_START_NUMBER, number);
        startActivity(it);
    }

    private void openWrongBook() {
        Intent it = new Intent(this, QuizActivity.class);
        it.putExtra(QuizActivity.EXTRA_ONLY_WRONG, true);
        startActivity(it);
    }

    // ---------------- 设置 ----------------

    private void showSettingsDialog() {
        View content = getLayoutInflater().inflate(R.layout.dialog_settings, null);
        RadioGroup rgNight = content.findViewById(R.id.rg_night);
        RadioGroup rgFont = content.findViewById(R.id.rg_font);

        switch (Settings.nightMode(this)) {
            case Settings.NIGHT_LIGHT:
                rgNight.check(R.id.rb_night_light);
                break;
            case Settings.NIGHT_DARK:
                rgNight.check(R.id.rb_night_dark);
                break;
            default:
                rgNight.check(R.id.rb_night_system);
        }
        switch (Settings.fontLevel(this)) {
            case Settings.FONT_SMALL:
                rgFont.check(R.id.rb_font_small);
                break;
            case Settings.FONT_LARGE:
                rgFont.check(R.id.rb_font_large);
                break;
            default:
                rgFont.check(R.id.rb_font_normal);
        }

        new AlertDialog.Builder(this)
                .setTitle("显示设置")
                .setView(content)
                .setPositiveButton("确定", (d, w) -> {
                    int night = Settings.NIGHT_SYSTEM;
                    int nightId = rgNight.getCheckedRadioButtonId();
                    if (nightId == R.id.rb_night_light) night = Settings.NIGHT_LIGHT;
                    else if (nightId == R.id.rb_night_dark) night = Settings.NIGHT_DARK;

                    int font = Settings.FONT_NORMAL;
                    int fontId = rgFont.getCheckedRadioButtonId();
                    if (fontId == R.id.rb_font_small) font = Settings.FONT_SMALL;
                    else if (fontId == R.id.rb_font_large) font = Settings.FONT_LARGE;

                    boolean nightChanged = night != Settings.nightMode(this);
                    boolean fontChanged = font != Settings.fontLevel(this);
                    if (!nightChanged && !fontChanged) return;

                    // 先存字号再切夜间：AppCompat 重建时会读到新的字号
                    Settings.setFontLevel(this, font);
                    Settings.setNightMode(this, night);

                    // 夜间模式变化由 AppCompatDelegate 负责重建；
                    // 只改字号时它不会动，需要手动重建一次
                    if (!nightChanged) recreate();
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private int dp(int v) {
        return Math.round(getResources().getDisplayMetrics().density * v);
    }
}
