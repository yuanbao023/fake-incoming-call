package com.example.customizedincomingcall.core

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import com.example.customizedincomingcall.data.AppRepository

/**
 * 透明中转 Activity，供桌面快捷方式与快捷设置磁贴调用，实现"一键立即来电"。
 */
class TriggerActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        FakeCallController.init(this)
        val repo = AppRepository(this)
        val profile = repo.profiles.firstOrNull { it.id == repo.settings.defaultProfileId }
            ?: repo.profiles.firstOrNull()
        if (profile != null) {
            val started = FakeCallController.startIncoming(profile)
            if (started) {
                // 一键触发是用户主动操作，前台启动来电界面是合规的
                startActivity(
                    Intent(this, IncomingCallActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
        finish()
    }
}
