package com.willow.app.assistant

import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.service.voice.VoiceInteractionService

/**
 * Registers Willow as a system Digital Assistant so pressing and holding the power
 * button opens Willow's frosted recording overlay with the current screen's screenshot.
 */
class WillowAssistantService : VoiceInteractionService() {

    companion object {
        fun isAssistantEnabled(context: Context): Boolean {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val roleManager = context.getSystemService(RoleManager::class.java)
                if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_ASSISTANT)) {
                    if (roleManager.isRoleHeld(RoleManager.ROLE_ASSISTANT)) return true
                }
            }
            val current = Settings.Secure.getString(context.contentResolver, "assistant") ?: return false
            val component = ComponentName.unflattenFromString(current)
            return component?.packageName == context.packageName ||
                current.startsWith("${context.packageName}/")
        }

        fun createAssistantSettingsIntent(context: Context): Intent {
            val voiceSettings = Intent(Settings.ACTION_VOICE_INPUT_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (voiceSettings.resolveActivity(context.packageManager) != null) {
                return voiceSettings
            }
            return Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
}
