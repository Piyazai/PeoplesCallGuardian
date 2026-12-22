package com.example.callguard.service

import android.telecom.Call
import android.telecom.CallScreeningService
import com.example.callguard.Engine
import com.example.callguard.data.BlockLog
import com.example.callguard.data.ContactsLookup
import com.example.callguard.data.Diagnostics
import com.example.callguard.data.SettingsStore
import com.example.callguard.engine.Action
import com.example.callguard.engine.Decision
import com.example.callguard.engine.NumberInfo
import com.example.callguard.engine.NumberKind
import com.example.callguard.engine.Reason

/**
 * 来电筛选服务。
 *
 * 系统在响铃前回调 onScreenCall，这里同步完成：归一化 -> 分类 -> 查号段库 -> 规则决策 -> 响应。
 * 任何异常都兜底放行，宁可漏拦也不能漏接。
 */
class ScreeningService : CallScreeningService() {

    override fun onScreenCall(details: Call.Details) {
        val startedAt = System.nanoTime()
        var info = NumberInfo("", "", NumberKind.HIDDEN, false, null)
        var isContact = false

        val decision = runCatching {
            if (details.callDirection == Call.Details.DIRECTION_INCOMING) {
                val raw = details.handle?.schemeSpecificPart
                val classified = Engine.classifier(applicationContext).classify(raw)
                info = classified
                val config = SettingsStore(applicationContext).load()
                isContact = config.allowContacts &&
                    ContactsLookup.isContact(applicationContext, classified.matchForms)
                Engine.ruleEngine(applicationContext, config).decide(classified, isContact)
            } else {
                Decision(Action.ALLOW, Reason.UNCLASSIFIED, "not-incoming")
            }
        }.getOrElse { t ->
            Decision(Action.ALLOW, Reason.UNCLASSIFIED, "exception:" + t.javaClass.simpleName)
        }

        // 先响应系统，再做记录，避免日志写入拖慢响应。
        respondToCall(details, buildResponse(decision.action))

        val elapsedMs = (System.nanoTime() - startedAt) / 1_000_000L
        Diagnostics.record(applicationContext, info.raw, decision.action, decision.reason, elapsedMs)
        BlockLog(applicationContext).appendAsync(
            timeMillis = System.currentTimeMillis(),
            rawNumber = info.raw,
            normalized = info.normalized,
            kind = info.kind.name,
            action = decision.action.name,
            reason = decision.reason.name,
            detail = decision.detail,
            isContact = isContact,
            elapsedMs = elapsedMs
        )
    }

    private fun buildResponse(action: Action): CallResponse = CallResponse.Builder()
        .setDisallowCall(action == Action.BLOCK)
        .setRejectCall(action == Action.BLOCK)
        .setSilenceCall(action == Action.SILENCE)
        .setSkipCallLog(false)
        .setSkipNotification(false)
        .build()
}
