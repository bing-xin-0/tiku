package com.example.tiku;

import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import java.util.List;

/**
 * 选择题库：列出 assets 下所有 .json 题库，点击设为当前题库并返回。
 */
public class BankSelectActivity extends AppCompatActivity {

    private ListView lvBanks;
    private List<String> banks;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_bank_select);

        lvBanks = findViewById(R.id.lv_banks);

        banks = QuestionBank.listBanks(this);
        String current = QuestionBank.getCurrentBank(this);

        ArrayAdapter<String> adapter = new ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, banks) {
            @Override
            public View getView(int position, View convertView, android.view.ViewGroup parent) {
                TextView tv = (TextView) super.getView(position, convertView, parent);
                String name = banks.get(position);
                if (name.equals(current)) {
                    tv.setText("✔ " + name + "（当前）");
                }
                return tv;
            }
        };
        lvBanks.setAdapter(adapter);

        // 一个题库都没有时给个明确指引，而不是一片空白
        TextView tvEmpty = findViewById(R.id.tv_empty);
        tvEmpty.setText("还没有任何题库。\n\n"
                + "把 UTF-8 编码的 JSON 文件放到\n"
                + "app/src/main/assets/ 下，\n"
                + "文件名就是题库名，重新构建后即可看到。");
        lvBanks.setEmptyView(tvEmpty);

        lvBanks.setOnItemClickListener((AdapterView<?> parent, View view, int position, long id) -> {
            String selected = banks.get(position);
            QuestionBank.setCurrentBank(this, selected);
            setResult(RESULT_OK);
            finish();
        });
    }
}