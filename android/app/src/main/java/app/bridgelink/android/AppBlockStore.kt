package app.bridgelink.android

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import app.bridgelink.android.ui.AppChoice
import app.bridgelink.android.ui.PhoneModel

/** Pure helpers for the comma-separated notifyOff preference and app checklist. */
object NotifyBlockList {
    fun parse(raw: String?): Set<String> {
        if (raw.isNullOrBlank()) return emptySet()
        return raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    }

    fun format(packages: Set<String>): String =
        packages.map { it.trim() }.filter { it.isNotEmpty() }.sorted().joinToString(",")

    fun toggle(raw: String?, pkg: String): String {
        val clean = pkg.trim()
        if (clean.isEmpty()) return format(parse(raw))
        val next = parse(raw).toMutableSet()
        if (!next.add(clean)) next.remove(clean)
        return format(next)
    }

    /** Installed apps plus any already-blocked package, sorted alphabetically by label. */
    fun merge(installed: List<AppChoice>, blocked: Set<String>): List<AppChoice> {
        val byPkg = LinkedHashMap<String, AppChoice>()
        for (app in installed) {
            val p = app.pkg.trim()
            if (p.isNotEmpty() && !byPkg.containsKey(p)) {
                byPkg[p] = AppChoice(app.label.trim().ifEmpty { p }, p)
            }
        }
        for (pkg in blocked) {
            val p = pkg.trim()
            if (p.isNotEmpty() && !byPkg.containsKey(p)) {
                byPkg[p] = AppChoice(p, p)
            }
        }
        return byPkg.values.sortedBy { it.label.lowercase() }
    }

    fun filter(apps: List<AppChoice>, query: String): List<AppChoice> {
        val q = query.trim()
        if (q.isEmpty()) return apps
        return apps.filter {
            it.label.contains(q, ignoreCase = true) || it.pkg.contains(q, ignoreCase = true)
        }
    }
}

/** Reads installed launchable apps and toggles the existing notifyOff preference. */
object AppBlockStore {
    fun refresh(context: Context, model: PhoneModel) {
        val blocked = try {
            NotifyBlockList.parse(Prefs.open(context).getString("notifyOff", ""))
        } catch (_: Exception) {
            emptySet()
        }
        model.blockedApps = blocked
        model.installedApps = NotifyBlockList.merge(loadInstalled(context), blocked)
    }

    fun toggle(context: Context, model: PhoneModel, pkg: String) {
        val clean = pkg.trim()
        if (clean.isEmpty()) return
        val prefs = Prefs.open(context)
        val current = prefs.getString("notifyOff", "") ?: ""
        val next = NotifyBlockList.toggle(current, clean)
        prefs.edit().putString("notifyOff", next).apply()
        val blocked = NotifyBlockList.parse(next)
        model.blockedApps = blocked
        model.installedApps = NotifyBlockList.merge(model.installedApps, blocked)
        val label = model.installedApps.firstOrNull { it.pkg == clean }?.label ?: clean
        model.status = if (clean in blocked) {
            "$label alerts will stay off your Mac"
        } else {
            "$label alerts can show on your Mac"
        }
    }

    private fun loadInstalled(context: Context): List<AppChoice> {
        return try {
            val pm = context.packageManager ?: return emptyList()
            val self = context.packageName
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val resolved = pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
            val seen = LinkedHashSet<String>()
            val out = ArrayList<AppChoice>()
            for (info in resolved) {
                val pkg = info.activityInfo?.packageName ?: continue
                if (pkg == self || !seen.add(pkg)) continue
                val label = try {
                    info.loadLabel(pm)?.toString()?.trim().orEmpty()
                } catch (_: Exception) {
                    ""
                }
                out += AppChoice(label.ifEmpty { pkg }, pkg)
            }
            out
        } catch (_: Exception) {
            emptyList()
        }
    }
}
