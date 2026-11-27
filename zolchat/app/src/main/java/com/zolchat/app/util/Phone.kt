package com.zolchat.app.util

import android.content.Context
import android.telephony.TelephonyManager
import com.google.i18n.phonenumbers.PhoneNumberUtil
import java.util.Locale

object Phone {
    private val util: PhoneNumberUtil by lazy { PhoneNumberUtil.getInstance() }

    /** Code pays à 2 lettres (ex. "BF", "CI", "FR") déduit de la carte SIM ou de la langue du téléphone. */
    fun defaultRegion(context: Context): String {
        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        val sim = tm?.simCountryIso?.uppercase(Locale.ROOT)
        val net = tm?.networkCountryIso?.uppercase(Locale.ROOT)
        return when {
            !sim.isNullOrBlank() -> sim
            !net.isNullOrBlank() -> net
            else -> Locale.getDefault().country.ifBlank { "FR" }
        }
    }

    fun dialCode(region: String): Int = util.getCountryCodeForRegion(region)

    fun regionForDialCode(code: Int): String = util.getRegionCodeForCountryCode(code)

    /** Région du numéro de l'utilisateur, par ex. "+22670000000" -> "BF". */
    fun regionOf(e164: String): String? = try {
        util.getRegionCodeForNumber(util.parse(e164, null))
    } catch (e: Exception) {
        null
    }

    /** Convertit un numéro saisi ou issu du répertoire au format international E.164 (+226…). */
    fun toE164(raw: String, defaultRegion: String): String? {
        val cleaned = raw.trim().replace(Regex("[^0-9+]"), "").let {
            if (it.startsWith("00")) "+" + it.drop(2) else it
        }
        if (cleaned.length < 6) return null
        return try {
            val number = util.parse(cleaned, defaultRegion)
            if (!util.isPossibleNumber(number)) return null
            util.format(number, PhoneNumberUtil.PhoneNumberFormat.E164)
        } catch (e: Exception) {
            null
        }
    }

    fun pretty(e164: String): String = try {
        util.format(util.parse(e164, null), PhoneNumberUtil.PhoneNumberFormat.INTERNATIONAL)
    } catch (e: Exception) {
        e164
    }
}
