package com.example.tiku;

import android.content.Intent;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.widget.Button;
import android.widget.EditText;
import android.widget.RadioGroup;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import java.util.ArrayList;
import java.util.List;

public class MainActivity extends AppCompatActivity {
    private TextView tvBankName;
    private Button btnBank;
    private EditText etKey;
    private Button btnSearch;
    private Button btnQuiz;
    private Button btnExam;
    private TextView tvResult;
    private RadioGroup rgSearchType;
    private List<Question> allList;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        tvBankName = findViewById(R.id.tv_bank_name);
        btnBank = findViewById(R.id.btn_bank);
        etKey = findViewById(R.id.et_key);
        btnSearch = findViewById(R.id.btn_search);
        btnQuiz = findViewById(R.id.btn_quiz);
        btnExam = findViewById(R.id.btn_exam);
        tvResult = findViewById(R.id.tv_result);
        rgSearchType = findViewById(R.id.rg_search_type);

        loadBank();

        btnBank.setOnClickListener(v -> {
            Intent intent = new Intent(this, BankSelectActivity.class);
            startActivityForResult(intent, 100);
        });

        btnSearch.setOnClickListener(v -> {
            String kw = etKey.getText().toString().trim();
            if (kw.isEmpty()) {
                tvResult.setText("请输入搜索内容");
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

        btnQuiz.setOnClickListener(v -> {
            Intent intent = new Intent(this, QuizActivity.class);
            startActivity(intent);
        });

        btnExam.setOnClickListener(v -> {
            Intent intent = new Intent(this, ExamActivity.class);
            startActivity(intent);
        });
    }

    private void loadBank() {
        String bank = QuestionBank.getCurrentBank(this);
        if (bank.isEmpty()) {
            // assets 下没有任何 .json 题库
            tvBankName.setText("题库：未找到");
            allList = new ArrayList<>();
            tvResult.setText("assets 目录下还没有题库。\n\n"
                    + "把 UTF-8 编码的 JSON 题库放到 app/src/main/assets/ 下，\n"
                    + "文件名就是题库名（例如 my_bank.json），重新构建后即可使用。\n\n"
                    + "格式参考 README.md 或 templates/question-bank.example.json。");
            return;
        }
        tvBankName.setText("题库：" + bank);
        allList = QuestionBank.loadQuestions(this, bank);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == 100) {
            loadBank();
        }
    }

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

    private void render(List<Question> data) {
        if (data.isEmpty()) {
            tvResult.setText("未找到题目");
            return;
        }
        // 用 SpannableStringBuilder 才能保留解析里的粗体等样式
        SpannableStringBuilder sb = new SpannableStringBuilder();
        for (Question q : data) {
            sb.append("【题号：").append(q.getNumber()).append("】\n");
            sb.append(q.getTypeHeader()).append("\n");
            sb.append(q.getTitle()).append("\n");
            for (String opt : q.getOptions()) {
                sb.append(Question.formatOption(opt)).append("\n");
            }
            sb.append("✅ 正确答案：").append(q.getRightAnswer()).append("\n");
            sb.append("📖 解析：\n").append(RichText.render(q.getExplain())).append("\n\n");
        }
        tvResult.setText(sb);
    }
}