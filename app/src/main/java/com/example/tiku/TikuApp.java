package com.example.tiku;

import android.app.Application;

/**
 * 在任何界面创建之前先把夜间模式同步给 AppCompat，
 * 否则冷启动会先按系统模式画一帧再重建，出现闪白/闪黑。
 */
public class TikuApp extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        Settings.applyNightMode(this);
    }
}
