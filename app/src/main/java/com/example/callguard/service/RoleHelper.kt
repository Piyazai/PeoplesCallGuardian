package com.example.callguard.service

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent

object RoleHelper {

    private fun roleManager(context: Context): RoleManager? =
        context.getSystemService(RoleManager::class.java)

    /** 系统是否提供通话筛选角色。 */
    fun isRoleAvailable(context: Context): Boolean {
        val manager = roleManager(context) ?: return false
        return runCatching { manager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING) }
            .getOrDefault(false)
    }

    /** 本应用是否已持有通话筛选角色。 */
    fun isRoleHeld(context: Context): Boolean {
        val manager = roleManager(context) ?: return false
        return runCatching { manager.isRoleHeld(RoleManager.ROLE_CALL_SCREENING) }
            .getOrDefault(false)
    }

    /** 申请角色的系统界面；角色不可用时返回 null。 */
    fun requestIntent(context: Context): Intent? {
        val manager = roleManager(context) ?: return null
        if (!isRoleAvailable(context)) return null
        return runCatching { manager.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING) }
            .getOrNull()
    }
}
