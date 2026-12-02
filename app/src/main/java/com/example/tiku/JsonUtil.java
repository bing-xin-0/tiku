package com.example.tiku;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public class JsonUtil {
    public static String loadAssetText(Context context, String fileName) {
        try {
            InputStream is = context.getAssets().open(fileName);
            ByteArrayOutputStream bos = new ByteArrayOutputStream(Math.max(is.available(), 8192));
            byte[] buf = new byte[8192];
            int n;
            while ((n = is.read(buf)) != -1) {
                bos.write(buf, 0, n);
            }
            is.close();
            // 题库统一为 UTF-8，不能依赖平台默认字符集
            return new String(bos.toByteArray(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            e.printStackTrace();
            return "";
        }
    }

    public static List<Question> parseQuestionList(String jsonStr) {
        List<Question> list = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(jsonStr);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.getJSONObject(i);
                Question q = new Question();
                q.setNumber(obj.optString("number", ""));
                q.setType(obj.optString("type", ""));
                q.setTitle(obj.optString("title", ""));
                q.setRightAnswer(obj.optString("right_answer", ""));
                q.setExplain(obj.optString("explain", ""));

                // 修复：构建List<String>，不要String[]数组
                JSONArray optArr = obj.optJSONArray("options");
                List<String> optList = new ArrayList<>();
                if(optArr != null){
                    for(int j=0;j<optArr.length();j++){
                        optList.add(optArr.optString(j,""));
                    }
                }
                q.setOptions(optList);

                // 题目配图（assets 内相对路径，如 "images/dm_183_0.png"）
                JSONArray imgArr = obj.optJSONArray("imgs");
                List<String> imgList = new ArrayList<>();
                if (imgArr != null) {
                    for (int j = 0; j < imgArr.length(); j++) {
                        String path = imgArr.optString(j, "");
                        if (!path.isEmpty()) imgList.add(path);
                    }
                }
                q.setImgs(imgList);

                list.add(q);
            }
        } catch (JSONException e) {
            e.printStackTrace();
        }
        return list;
    }
}
