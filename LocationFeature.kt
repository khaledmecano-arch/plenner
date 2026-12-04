package com.example.runnerble

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Bundle

/*
 * La valise RUNNER n'a pas de GPS. Comme l'app d'origine, on enregistre la
 * position du TELEPHONE pendant la connexion BLE ; la derniere position
 * avant la deconnexion = "vue pour la derniere fois ici".
 */

data class LastSeen(val lat: Double, val lon: Double, val accuracyM: Float, val timeMs: Long)

class LastSeenStore(ctx: Context) {
    private val p = ctx.getSharedPreferences("last_seen", Context.MODE_PRIVATE)

    fun save(mac: String, l: Location) = p.edit()
        .putString("$mac.lat", l.latitude.toString())
        .putString("$mac.lon", l.longitude.toString())
        .putFloat("$mac.acc", l.accuracy)
        .putLong("$mac.t", System.currentTimeMillis())
        .apply()

    fun load(mac: String): LastSeen? {
        val lat = p.getString("$mac.lat", null)?.toDoubleOrNull() ?: return null
        val lon = p.getString("$mac.lon", null)?.toDoubleOrNull() ?: return null
        return LastSeen(lat, lon, p.getFloat("$mac.acc", 0f), p.getLong("$mac.t", 0L))
    }
}

class PhoneLocationTracker(private val ctx: Context) : LocationListener {
    private val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    @Volatile var latest: Location? = null
        private set

    @SuppressLint("MissingPermission") // l'appelant doit verifier ACCESS_FINE_LOCATION avant start()
    fun start() {
        listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER).forEach { prov ->
            if (lm.isProviderEnabled(prov)) {
                lm.getLastKnownLocation(prov)?.let { keepIfBetter(it) }
                lm.requestLocationUpdates(prov, 10_000L, 5f, this)
            }
        }
    }

    fun stop() = lm.removeUpdates(this)

    private fun keepIfBetter(l: Location) {
        val cur = latest
        if (cur == null || l.time > cur.time) latest = l
    }

    override fun onLocationChanged(l: Location) = keepIfBetter(l)
    @Deprecated("API < 29") override fun onStatusChanged(p: String?, s: Int, e: Bundle?) {}
    override fun onProviderEnabled(p: String) {}
    override fun onProviderDisabled(p: String) {}
}

fun openLastSeenInMaps(ctx: Context, s: LastSeen, label: String = "Valise RUNNER") {
    val uri = Uri.parse("geo:${s.lat},${s.lon}?q=${s.lat},${s.lon}(${Uri.encode(label)})")
    ctx.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
