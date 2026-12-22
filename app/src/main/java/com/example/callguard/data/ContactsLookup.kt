package com.example.callguard.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.content.ContextCompat

object ContactsLookup {

    fun hasPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED

    /** 号码是否在通讯录中；没有权限或号码为空时返回 false。 */
    fun isContact(context: Context, number: String): Boolean {
        if (number.isEmpty() || !hasPermission(context)) return false
        val uri = Uri.withAppendedPath(
            ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
            Uri.encode(number)
        )
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(ContactsContract.PhoneLookup._ID),
                null,
                null,
                null
            )?.use { it.count > 0 } ?: false
        }.getOrDefault(false)
    }

    /**
     * 依次尝试多种号码形式，任一命中即为联系人。
     *
     * 美国号码要同时查 E.164 与 10 位国内形式：通讯录里存的可能是 "(415) 555-2671"，
     * 不带国家码，只查 "+14155552671" 匹配不上。
     */
    fun isContact(context: Context, numbers: List<String>): Boolean {
        if (!hasPermission(context)) return false
        return numbers.any { isContact(context, it) }
    }
}
