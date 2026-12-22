package com.example.callguard

import android.app.Application
import android.content.Context
import com.example.callguard.data.LanguageStore

class CallGuardApp : Application() {

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(LanguageStore.wrap(base))
    }

    override fun onCreate() {
        super.onCreate()
        // 预热号段库（约 4.5 MB）与美国归属数据（约 0.5 MB），避免第一通来电时现场加载。
        // 放到后台线程：即使预热未完成，来电路径上的 Engine 也会同步等待。
        Thread({ Engine.warmUp(this) }, "callguard-warmup").apply { isDaemon = true }.start()
    }
}
