package com.example.tiku;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;

/**
 * 题目配图加载：图片以 assets 内相对路径存放（如 "images/dm_183_0.png"）。
 * 解码时按目标宽度降采样，避免大图撑爆内存。
 */
public final class ImageUtil {

    /** 解码后允许的最大宽度（像素），超出则降采样 */
    private static final int MAX_WIDTH = 1080;

    private ImageUtil() {
    }

    /**
     * 把题目配图填进容器；无图时隐藏容器。
     * 每次调用会先清空并回收旧图，避免切题时内存堆积。
     */
    public static void fill(Context context, LinearLayout container, List<String> paths) {
        recycleChildren(container);
        container.removeAllViews();

        if (paths == null || paths.isEmpty()) {
            container.setVisibility(View.GONE);
            return;
        }

        boolean hasAny = false;
        for (String path : paths) {
            Bitmap bmp = load(context, path);
            if (bmp == null) continue;
            hasAny = true;

            ImageView iv = new ImageView(context);
            iv.setImageBitmap(bmp);
            iv.setAdjustViewBounds(true);
            iv.setScaleType(ImageView.ScaleType.FIT_START);

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(context, 8);
            container.addView(iv, lp);
        }
        container.setVisibility(hasAny ? View.VISIBLE : View.GONE);
    }

    /** 释放容器内 ImageView 持有的 Bitmap */
    public static void recycleChildren(LinearLayout container) {
        if (container == null) return;
        for (int i = 0; i < container.getChildCount(); i++) {
            View v = container.getChildAt(i);
            if (v instanceof ImageView) {
                ((ImageView) v).setImageDrawable(null);
            }
        }
    }

    private static Bitmap load(Context context, String assetPath) {
        // 先只读尺寸
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream is = context.getAssets().open(assetPath)) {
            BitmapFactory.decodeStream(is, null, bounds);
        } catch (IOException e) {
            return null;
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;

        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight);

        try (InputStream is = context.getAssets().open(assetPath)) {
            return BitmapFactory.decodeStream(is, null, opts);
        } catch (IOException e) {
            return null;
        }
    }

    private static int sampleSize(int w, int h) {
        int sample = 1;
        while (w / sample > MAX_WIDTH * 2 && h / sample > MAX_WIDTH * 2) {
            sample *= 2;
        }
        return sample;
    }

    private static int dp(Context context, int v) {
        return Math.round(context.getResources().getDisplayMetrics().density * v);
    }
}
