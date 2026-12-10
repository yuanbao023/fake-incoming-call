package com.example.customizedincomingcall.core

import android.annotation.TargetApi
import android.content.Intent
import android.os.Build
import android.service.quicksettings.TileService

@TargetApi(Build.VERSION_CODES.N)
class FakeCallTileService : TileService() {
    override fun onClick() {
        super.onClick()
        FakeCallController.init(this)
        val repo = com.example.customizedincomingcall.data.AppRepository(this)
        val profile = repo.profiles.firstOrNull { it.id == repo.settings.defaultProfileId }
            ?: repo.profiles.firstOrNull()
        if (profile != null && FakeCallController.startIncoming(profile)) {
            // 用户主动点击磁贴，前台启动来电界面是合规的
            val intent = Intent(this, IncomingCallActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (isLocked) {
                unlockAndRun { startActivity(intent) }
            } else {
                startActivity(intent)
            }
        }
    }
}
