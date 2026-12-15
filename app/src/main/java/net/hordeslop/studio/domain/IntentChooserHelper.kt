package net.hordeslop.studio.domain

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.os.Build

object IntentChooserHelper {
    fun queryActivities(context: Context, intent: Intent): List<ResolveInfo> {
        val pm = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PackageManager.MATCH_ALL.toLong()
        } else {
            PackageManager.MATCH_DEFAULT_ONLY.toLong()
        }
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(flags))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, flags.toInt())
            }
        }.getOrDefault(emptyList())
    }

    fun buildExternalChooser(
        context: Context,
        targetIntent: Intent,
        title: CharSequence,
        extraChooserFlags: Int = 0,
    ): Intent? {
        val resolveList = queryActivities(context, targetIntent)
        val externalHandlers = resolveList.filter { info ->
            val pkg = info.activityInfo?.packageName
            !pkg.isNullOrBlank() && pkg != context.packageName
        }
        if (externalHandlers.isEmpty()) return null

        val ownComponents = resolveList
            .mapNotNull { info ->
                val activityInfo = info.activityInfo ?: return@mapNotNull null
                if (activityInfo.packageName == context.packageName) {
                    ComponentName(activityInfo.packageName, activityInfo.name)
                } else {
                    null
                }
            }
            .toTypedArray()

        return Intent.createChooser(targetIntent, title).apply {
            if (extraChooserFlags != 0) {
                addFlags(extraChooserFlags)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && ownComponents.isNotEmpty()) {
                putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, ownComponents)
            }
        }
    }

    fun launchExternalChooser(
        context: Context,
        targetIntent: Intent,
        title: CharSequence,
        extraChooserFlags: Int = Intent.FLAG_ACTIVITY_NEW_TASK,
    ): Boolean {
        val chooser = buildExternalChooser(
            context = context,
            targetIntent = targetIntent,
            title = title,
            extraChooserFlags = extraChooserFlags,
        ) ?: return false
        return runCatching {
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }
}
