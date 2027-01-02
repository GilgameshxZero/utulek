package com.gilgamesh.vibepakt

import java.io.ByteArrayInputStream
import java.io.File
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.util.Base64
import org.json.JSONObject

data class IntegrityState(
    val lastRun: String? = null,
    val result: String? = null,
    val reason: String? = null,
    val keyboxExpiresAt: Long? = null,
    val keyboxError: String? = null,
    val deviceVerdict: String? = null,
    val deviceError: String? = null,
    val mounts: Map<String, Boolean> = emptyMap(),
    val dozeLight: String? = null,
    val dozeDeep: String? = null,
    val offRate: String? = null,
    val onRate: String? = null,
)

object Integrity {
    private const val STATUS = "/data/adb/integrity_autorefresh/status.txt"
    private const val KEYBOX = "/data/adb/tricky_store/keybox.xml"
    private const val BUSYBOX = "/data/adb/magisk/busybox"
    private val MOUNT_NAMES = listOf("prototype", "origin", "snowfall")
    private val lastRunRegex = Regex("""last_run=(.*?)\s+result=""")
    private val resultRegex = Regex("""result=(\S+)""")
    private val reasonRegex = Regex("""reason=(.*)$""")
    private val certRegex = Regex(
        """-----BEGIN CERTIFICATE-----(.*?)-----END CERTIFICATE-----""",
        RegexOption.DOT_MATCHES_ALL,
    )
    private const val BATT_STATS_AWK = """function todigits(c) { return (c >= "0" && c <= "9") }
function toms(str,  total, num, c) {
  total = 0
  while (length(str) > 0) {
    c = substr(str,1,1)
    if (!todigits(c)) break
    num = 0
    while (length(str) > 0) {
      c = substr(str,1,1)
      if (!todigits(c)) break
      num = num * 10 + (c + 0)
      str = substr(str,2)
    }
    if (substr(str,1,2) == "ms") { total += num; str = substr(str,3) }
    else if (substr(str,1,1) == "d") { total += num*86400000; str = substr(str,2) }
    else if (substr(str,1,1) == "h") { total += num*3600000; str = substr(str,2) }
    else if (substr(str,1,1) == "m") { total += num*60000; str = substr(str,2) }
    else if (substr(str,1,1) == "s") { total += num*1000; str = substr(str,2) }
    else break
  }
  return total
}
function parse_dur_spaces(s) { gsub(/ /,"",s); return toms(s) }
function flush(endt) {
  if (start >= 0 && endt > start) {
    n++
    it_s[n]=start; it_e[n]=endt; it_scr[n]=scr; it_idl[n]=idl; it_plg[n]=plg
  }
}
BEGIN { inhist=0; scr=0; idl="off"; plg=0; start=0; n=0; win=86400000 }
/Battery History/ { inhist=1; next }
inhist && /^[^ ]/ { inhist=0; next }
!inhist {
  if ($0 ~ /Time on battery screen off:/) {
    t=$0; sub(/.*off: /,"",t); sub(/ \(.*/,"",t); offms=parse_dur_spaces(t)
  } else if ($0 ~ /^  Screen on: /) {
    t=$0; sub(/^  Screen on: /,"",t); sub(/ \(.*/,"",t); onms=parse_dur_spaces(t)
  } else if ($0 ~ /Screen off discharge:/) {
    t=$0; sub(/.*: /,"",t); sub(/ .*/,"",t); offdis=t+0
  } else if ($0 ~ /Screen on discharge:/) {
    t=$0; sub(/.*: /,"",t); sub(/ .*/,"",t); ondis=t+0
  } else if ($0 ~ /Estimated battery capacity:/) {
    t=$0; sub(/.*: /,"",t); sub(/ .*/,"",t); cap=t+0
  }
  next
}
{
  line=$0
  sub(/^ +/,"",line)
  if (line ~ /^RESET:TIME:/) { start=0; next }
  if (line ~ /^0 /) { start=0; next }
  split(line, f, " ")
  if (f[1] !~ /^\+/) next
  lasttok=f[1]
  if (line ~ /device_idle=/ || line ~ /[-+]screen / || line ~ /[-+]screen$/ || line ~ /(^| )[-+]plugged( |$)/ || line ~ /status=charging/ || line ~ /status=discharging/) {
    cur = toms(substr(f[1],2))
    if (cur <= 0) next
    ns=scr; ni=idl; np=plg
    if (line ~ /(^| )-screen( |$)/) ns=0
    if (line ~ /(^| )\+screen( |$)/) ns=1
    if (line ~ /device_idle=off/) ni="off"
    if (line ~ /device_idle=light/) ni="light"
    if (line ~ /device_idle=full/) ni="full"
    if (line ~ /(^| )\+plugged( |$)/) np=1
    if (line ~ /(^| )-plugged( |$)/) np=0
    if (line ~ /status=charging/) np=1
    if (line ~ /status=discharging/) np=0
    if (ns != scr || ni != idl || np != plg) {
      flush(cur)
      start=cur; scr=ns; idl=ni; plg=np
    }
  }
}
END {
  Tlast=toms(substr(lasttok,2))
  flush(Tlast)
  ws = Tlast - win; if (ws < 0) ws = 0
  total=on=off=light=full=0
  for (i=1; i<=n; i++) {
    if (it_plg[i] != 0) continue
    a=it_s[i]; if (a<ws) a=ws
    b=it_e[i]; if (b>Tlast) b=Tlast
    if (b>a) {
      dt=b-a
      total+=dt
      if (it_scr[i]) on+=dt; else off+=dt
      if (it_idl[i]=="light") light+=dt
      else if (it_idl[i]=="full") full+=dt
    }
  }
  offstr="NA"; onstr="NA"
  if (cap>0 && offms>0) offstr=sprintf("%.1f%%/hr", (offdis/cap*100)/(offms/3600000))
  if (cap>0 && onms>0) onstr=sprintf("%.1f%%/hr", (ondis/cap*100)/(onms/3600000))
  if (total>0) {
    printf "doze_light=%.0f%% doze_deep=%.0f%% off_rate=%s on_rate=%s\n", light*100/total, full*100/total, offstr, onstr
  } else {
    printf "doze_light=NA doze_deep=NA off_rate=%s on_rate=%s\n", offstr, onstr
  }
}"""
    private const val BATT_CACHE_MAX_AGE_MS = 3600_000L

    private data class BatteryStats(
        val dozeLight: String? = null,
        val dozeDeep: String? = null,
        val offRate: String? = null,
        val onRate: String? = null,
    )

    private fun parseBatteryStats(text: String): BatteryStats {
        fun tag(key: String): String? {
            val raw = Regex("(?:^|\\s)" + Regex.escape(key) + "=(\\S+)")
                .find(text)?.groupValues?.get(1) ?: return null
            return raw.takeIf { it != "NA" && it.isNotBlank() }
        }
        return BatteryStats(
            dozeLight = tag("doze_light"),
            dozeDeep = tag("doze_deep"),
            offRate = tag("off_rate"),
            onRate = tag("on_rate"),
        )
    }

    private fun loadBatteryStats(filesDir: File): BatteryStats {
        val cache = File(filesDir, "batt_stats.cache")
        val now = System.currentTimeMillis()
        val cached = try {
            val age = now - cache.lastModified()
            if (cache.exists() && age in 0 until BATT_CACHE_MAX_AGE_MS) {
                parseBatteryStats(cache.readText())
            } else {
                null
            }
        } catch (_: Throwable) {
            null
        }
        if (cached != null && cached.dozeLight != null && cached.dozeDeep != null &&
            cached.offRate != null && cached.onRate != null) {
            return cached
        }
        val awk = File(filesDir, "battstats.awk")
        val out = try {
            if (!awk.exists() || awk.readText() != BATT_STATS_AWK) {
                awk.writeText(BATT_STATS_AWK)
            }
            RootShell.run(
                "(dumpsys batterystats --charged 2>/dev/null; " +
                    "dumpsys batterystats --charged --history 2>/dev/null) | awk -f " +
                    RootShell.quote(awk.absolutePath),
                timeoutSeconds = 30,
            )
        } catch (_: Throwable) {
            ""
        }
        val fresh = parseBatteryStats(out)
        if (fresh.dozeLight != null && fresh.dozeDeep != null &&
            fresh.offRate != null && fresh.onRate != null) {
            try {
                val tmp = File(filesDir, "batt_stats.cache.tmp")
                tmp.writeText(out.trim())
                if (!tmp.renameTo(cache)) {
                    cache.writeText(out.trim())
                    tmp.delete()
                }
            } catch (_: Throwable) {
            }
            return fresh
        }
        return cached ?: fresh
    }

    fun load(filesDir: File): IntegrityState {
        val batt = loadBatteryStats(filesDir)
        val out = RootShell.run(
            "cat $STATUS 2>/dev/null; echo ---CERT---; " +
                "$BUSYBOX sed -n '/<Certificate /,/<\\/Certificate>/p' $KEYBOX 2>/dev/null; " +
                "echo ---MOUNTS---; grep -E ' /main\\.syncthing/(prototype|origin|snowfall) " +
                "/mnt/user/0/emulated/0/main\\.syncthing/' /proc/1/mountinfo 2>/dev/null",
            timeoutSeconds = 20,
        )
        val sections = out.split("---CERT---", limit = 2)
        val status = sections[0].trim()
        val rest = sections.getOrElse(1) { "" }.split("---MOUNTS---", limit = 2)
        val certXml = rest[0]
        val mountInfo = rest.getOrElse(1) { "" }

        val mounts = MOUNT_NAMES.associateWith { name ->
            mountInfo.lineSequence().any { it.contains(" /main.syncthing/$name ") }
        }

        var expires: Long? = null
        val factory = CertificateFactory.getInstance("X.509")
        for (match in certRegex.findAll(certXml)) {
            try {
                val der = Base64.getMimeDecoder().decode(match.groupValues[1])
                val cert = factory.generateCertificate(
                    ByteArrayInputStream(der),
                ) as X509Certificate
                val end = cert.notAfter.time
                if (expires == null || end < expires) expires = end
            } catch (_: Throwable) {
            }
        }

        val validate = readJson(File(filesDir, "validate.json"))
        val keyboxError = validate?.optString("error")?.takeIf { it.isNotBlank() }
        val verdict = deviceResult(File(filesDir, "verdict.json"))

        return IntegrityState(
            lastRun = lastRunRegex.find(status)?.groupValues?.get(1)?.trim(),
            result = resultRegex.find(status)?.groupValues?.get(1)?.trim(),
            reason = reasonRegex.find(status)?.groupValues?.get(1)?.trim()
                ?.takeIf { it.isNotBlank() },
            keyboxExpiresAt = expires,
            keyboxError = keyboxError,
            deviceVerdict = verdict.first,
            deviceError = verdict.second,
            mounts = mounts,
            dozeLight = batt.dozeLight,
            dozeDeep = batt.dozeDeep,
            offRate = batt.offRate,
            onRate = batt.onRate,
        )
    }

    private fun readJson(file: File): JSONObject? {
        return try {
            if (!file.exists()) null else JSONObject(file.readText())
        } catch (_: Throwable) {
            null
        }
    }

    private fun deviceResult(file: File): Pair<String?, String?> {
        val json = readJson(file) ?: return null to null
        val error = json.optString("error")
        if (error.isNotBlank()) return "Failed" to error
        val verdicts = json.optJSONObject("deviceIntegrity")
            ?.optJSONArray("deviceRecognitionVerdict")
            ?: return "Failed" to null
        val list = (0 until verdicts.length()).map { verdicts.optString(it) }
        val verdict = when {
            "MEETS_STRONG_INTEGRITY" in list -> "Strong"
            "MEETS_DEVICE_INTEGRITY" in list -> "Device"
            "MEETS_BASIC_INTEGRITY" in list -> "Basic"
            else -> "Failed"
        }
        return verdict to null
    }
}
