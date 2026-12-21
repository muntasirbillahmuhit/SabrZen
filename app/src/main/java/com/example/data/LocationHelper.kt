package com.example.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.GeomagneticField
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.media.AudioManager
import android.os.Build
import android.os.CancellationSignal
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.view.Surface
import androidx.core.content.ContextCompat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.CountDownLatch
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

data class GeoLocationResult(
    val latitude: Double,
    val longitude: Double,
    val altitudeMeters: Double,
    val accuracyMeters: Float,
    val label: String,
    val countryCode: String? = null
)

data class CompassOrientation(
    val azimuthDegrees: Float,
    val pitchDegrees: Float,
    val rollDegrees: Float,
    val tiltX: Float,
    val tiltY: Float,
    val isTiltedSteeply: Boolean
)

object LocationHelper {
    private const val PRIMARY_FIX_TIMEOUT_MS = 6_500L
    private const val FALLBACK_FIX_TIMEOUT_MS = 3_500L
    private const val GEOCODER_TIMEOUT_SECONDS = 5L
    private const val TWO_MINUTES_MS = 2 * 60 * 1000L

    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }
    private val ioExecutor by lazy {
        ThreadPoolExecutor(
            3,
            3,
            60L,
            TimeUnit.SECONDS,
            LinkedBlockingQueue()
        ) { runnable ->
            Thread(runnable, "sabrzen-location-io").apply { isDaemon = true }
        }.apply { allowCoreThreadTimeOut(true) }
    }

    fun hasFineLocationPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun hasLocationPermission(context: Context): Boolean {
        if (hasFineLocationPermission(context)) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    @SuppressLint("MissingPermission")
    fun fetchDeviceLocation(
        context: Context,
        onResult: (GeoLocationResult?) -> Unit
    ) {
        val appContext = context.applicationContext ?: context
        if (!hasLocationPermission(appContext)) {
            mainHandler.post { onResult(null) }
            return
        }
        val locationManager = appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        if (locationManager == null) {
            mainHandler.post { onResult(null) }
            return
        }

        val hasFine = hasFineLocationPermission(appContext)
        val lastKnown = getBestLastKnownLocation(locationManager, hasFine)
        val delivered = AtomicBoolean(false)
        val activeTimeout = AtomicReference<Runnable?>(null)

        fun deliver(location: Location?) {
            if (!delivered.compareAndSet(false, true)) return
            activeTimeout.getAndSet(null)?.let { mainHandler.removeCallbacks(it) }
            if (location == null) {
                mainHandler.post { onResult(null) }
                return
            }
            ioExecutor.execute {
                val resolved = location.toResult(appContext)
                mainHandler.post { onResult(resolved) }
            }
        }

        val providers = buildProviderPriority(locationManager, hasFine)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && providers.isNotEmpty()) {
            fun requestProvider(index: Int) {
                if (delivered.get()) return
                if (index >= providers.size) {
                    deliver(lastKnown)
                    return
                }
                val provider = providers[index]
                val cancellationSignal = CancellationSignal()
                val timeoutMs = if (index == 0) PRIMARY_FIX_TIMEOUT_MS else FALLBACK_FIX_TIMEOUT_MS
                val timeoutRunnable = Runnable {
                    runCatching { cancellationSignal.cancel() }
                    requestProvider(index + 1)
                }
                activeTimeout.getAndSet(timeoutRunnable)?.let { mainHandler.removeCallbacks(it) }
                mainHandler.postDelayed(timeoutRunnable, timeoutMs)

                try {
                    locationManager.getCurrentLocation(provider, cancellationSignal, ioExecutor) { loc ->
                        if (delivered.get()) return@getCurrentLocation
                        if (loc != null) {
                            val chosen = if (lastKnown != null && isBetterLocation(lastKnown, loc)) {
                                lastKnown
                            } else {
                                loc
                            }
                            deliver(chosen)
                        } else {
                            mainHandler.removeCallbacks(timeoutRunnable)
                            requestProvider(index + 1)
                        }
                    }
                } catch (_: Exception) {
                    mainHandler.removeCallbacks(timeoutRunnable)
                    requestProvider(index + 1)
                }
            }
            requestProvider(0)
            return
        }

        if (lastKnown != null && System.currentTimeMillis() - lastKnown.time <= TWO_MINUTES_MS) {
            deliver(lastKnown)
            return
        }

        val legacyProvider = providers.firstOrNull()
        if (legacyProvider != null) {
            val singleListenerRef = AtomicReference<LocationListener?>(null)
            val timeoutRunnable = Runnable {
                singleListenerRef.getAndSet(null)?.let { listener ->
                    runCatching { locationManager.removeUpdates(listener) }
                }
                deliver(lastKnown)
            }
            val singleListener = LocationListener { loc ->
                singleListenerRef.getAndSet(null)?.let { listener ->
                    runCatching { locationManager.removeUpdates(listener) }
                }
                val chosen = if (lastKnown != null && isBetterLocation(lastKnown, loc)) {
                    lastKnown
                } else {
                    loc
                }
                deliver(chosen)
            }
            singleListenerRef.set(singleListener)
            activeTimeout.getAndSet(timeoutRunnable)?.let { mainHandler.removeCallbacks(it) }
            mainHandler.postDelayed(timeoutRunnable, PRIMARY_FIX_TIMEOUT_MS)
            val started = runCatching {
                @Suppress("DEPRECATION")
                locationManager.requestSingleUpdate(legacyProvider, singleListener, Looper.getMainLooper())
                true
            }.getOrDefault(false)
            if (started) return
            mainHandler.removeCallbacks(timeoutRunnable)
            singleListenerRef.set(null)
        }

        deliver(lastKnown)
    }

    @SuppressLint("MissingPermission")
    fun registerLocationUpdates(
        context: Context,
        minTimeMs: Long = 5 * 60 * 1000L,
        minDistanceM: Float = 1000f,
        onLocationChanged: (GeoLocationResult) -> Unit
    ): LocationListener? {
        val appContext = context.applicationContext ?: context
        if (!hasLocationPermission(appContext)) return null
        val hasFine = hasFineLocationPermission(appContext)
        val locationManager = appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return null
        val provider = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                isProviderSafeEnabled(locationManager, LocationManager.FUSED_PROVIDER) ->
                LocationManager.FUSED_PROVIDER
            isProviderSafeEnabled(locationManager, LocationManager.NETWORK_PROVIDER) ->
                LocationManager.NETWORK_PROVIDER
            hasFine && isProviderSafeEnabled(locationManager, LocationManager.PASSIVE_PROVIDER) ->
                LocationManager.PASSIVE_PROVIDER
            hasFine && isProviderSafeEnabled(locationManager, LocationManager.GPS_PROVIDER) ->
                LocationManager.GPS_PROVIDER
            else -> return null
        }
        val listener = LocationListener { location ->
            ioExecutor.execute {
                val result = location.toResult(appContext)
                mainHandler.post { onLocationChanged(result) }
            }
        }
        return runCatching {
            locationManager.requestLocationUpdates(
                provider,
                minTimeMs,
                minDistanceM,
                listener,
                Looper.getMainLooper()
            )
            listener
        }.getOrNull()
    }

    fun unregisterLocationUpdates(context: Context, listener: LocationListener?) {
        if (listener == null) return
        val appContext = context.applicationContext ?: context
        val locationManager = appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return
        runCatching { locationManager.removeUpdates(listener) }
    }

    private fun buildProviderPriority(lm: LocationManager, hasFine: Boolean): List<String> {
        val result = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            isProviderSafeEnabled(lm, LocationManager.FUSED_PROVIDER)
        ) {
            result.add(LocationManager.FUSED_PROVIDER)
        }
        if (hasFine && isProviderSafeEnabled(lm, LocationManager.GPS_PROVIDER)) {
            result.add(LocationManager.GPS_PROVIDER)
        }
        if (isProviderSafeEnabled(lm, LocationManager.NETWORK_PROVIDER)) {
            result.add(LocationManager.NETWORK_PROVIDER)
        }
        return result
    }

    private fun isProviderSafeEnabled(lm: LocationManager, provider: String): Boolean {
        return runCatching { lm.isProviderEnabled(provider) }.getOrDefault(false)
    }

    @SuppressLint("MissingPermission")
    private fun getBestLastKnownLocation(lm: LocationManager, hasFine: Boolean): Location? {
        val providers = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(LocationManager.FUSED_PROVIDER)
            }
            if (hasFine) {
                add(LocationManager.GPS_PROVIDER)
            }
            add(LocationManager.NETWORK_PROVIDER)
            if (hasFine) {
                add(LocationManager.PASSIVE_PROVIDER)
            }
        }
        var best: Location? = null
        for (p in providers) {
            val loc = runCatching { lm.getLastKnownLocation(p) }.getOrNull() ?: continue
            if (best == null || isBetterLocation(loc, best)) {
                best = loc
            }
        }
        return best
    }

    private fun isBetterLocation(candidate: Location, currentBest: Location): Boolean {
        val timeDelta = candidate.time - currentBest.time
        val isSignificantlyNewer = timeDelta > TWO_MINUTES_MS
        val isSignificantlyOlder = timeDelta < -TWO_MINUTES_MS
        val isNewer = timeDelta > 0

        if (isSignificantlyNewer) return true
        if (isSignificantlyOlder) return false

        val accuracyDelta = (candidate.accuracy - currentBest.accuracy).roundToInt()
        val isLessAccurate = accuracyDelta > 0
        val isMoreAccurate = accuracyDelta < 0
        val isSignificantlyLessAccurate = accuracyDelta > 200
        val isFromSameProvider = candidate.provider == currentBest.provider

        return when {
            isMoreAccurate -> true
            isNewer && !isLessAccurate -> true
            isNewer && !isSignificantlyLessAccurate && isFromSameProvider -> true
            else -> false
        }
    }

    private fun Location.toResult(context: Context): GeoLocationResult {
        val (cityLabel, countryCode) = resolvePlaceInfo(context, latitude, longitude)
        val fallbackLabel = "GPS (${String.format(Locale.US, "%.2f, %.2f", latitude, longitude)})"
        return GeoLocationResult(
            latitude = latitude,
            longitude = longitude,
            altitudeMeters = if (hasAltitude()) altitude else 0.0,
            accuracyMeters = if (hasAccuracy()) accuracy else 0f,
            label = cityLabel ?: fallbackLabel,
            countryCode = countryCode
        )
    }

    fun resolveManualLocation(
        context: Context,
        placeQuery: String,
        onResult: (GeoLocationResult?) -> Unit
    ) {
        val trimmed = placeQuery.trim()
        if (trimmed.isEmpty()) {
            mainHandler.post { onResult(null) }
            return
        }
        val appContext = context.applicationContext ?: context
        ioExecutor.execute {
            val first = geocodeByName(appContext, trimmed)
            val resolved = first?.let { addr ->
                val label = formatAddressLabel(addr) ?: trimmed
                GeoLocationResult(
                    latitude = addr.latitude,
                    longitude = addr.longitude,
                    altitudeMeters = 0.0,
                    accuracyMeters = 0f,
                    label = label,
                    countryCode = addr.countryCode
                )
            }
            mainHandler.post { onResult(resolved) }
        }
    }

    private fun resolvePlaceInfo(context: Context, lat: Double, lng: Double): Pair<String?, String?> {
        val addr = geocodeByCoordinates(context, lat, lng) ?: return null to null
        return formatAddressLabel(addr) to addr.countryCode
    }

    private fun formatAddressLabel(addr: Address): String? {
        val city = addr.locality ?: addr.subAdminArea ?: addr.adminArea
        val country = addr.countryName
        return when {
            !city.isNullOrBlank() && !country.isNullOrBlank() -> "$city, $country"
            !city.isNullOrBlank() -> city
            !country.isNullOrBlank() -> country
            else -> null
        }
    }

    @Suppress("DEPRECATION")
    private inline fun geocodeFirst(
        context: Context,
        asyncCall: (Geocoder, Geocoder.GeocodeListener) -> Unit,
        legacyCall: (Geocoder) -> List<Address>?
    ): Address? {
        if (!runCatching { Geocoder.isPresent() }.getOrDefault(false)) return null
        return runCatching {
            val geocoder = Geocoder(context, Locale.US)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val ref = AtomicReference<Address?>(null)
                val latch = CountDownLatch(1)
                asyncCall(geocoder, object : Geocoder.GeocodeListener {
                    override fun onGeocode(addresses: MutableList<Address>) {
                        ref.set(addresses.firstOrNull())
                        latch.countDown()
                    }

                    override fun onError(errorMessage: String?) {
                        latch.countDown()
                    }
                })
                latch.await(GEOCODER_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                ref.get()
            } else {
                legacyCall(geocoder)?.firstOrNull()
            }
        }.getOrNull()
    }

    @Suppress("DEPRECATION")
    private fun geocodeByName(context: Context, query: String): Address? = geocodeFirst(
        context = context,
        asyncCall = { geocoder, listener ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                geocoder.getFromLocationName(query, 1, listener)
            }
        },
        legacyCall = { it.getFromLocationName(query, 1) }
    )

    @Suppress("DEPRECATION")
    private fun geocodeByCoordinates(context: Context, lat: Double, lng: Double): Address? = geocodeFirst(
        context = context,
        asyncCall = { geocoder, listener ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                geocoder.getFromLocation(lat, lng, 1, listener)
            }
        },
        legacyCall = { it.getFromLocation(lat, lng, 1) }
    )

    /**
     * Suggests the closest valid IANA timezone for a coordinate pair, preferring country-matched
     * zones via Android ICU when a country code is available.
     */
    fun suggestTimeZone(
        longitude: Double,
        countryCode: String? = null,
        preferredId: String = TimeZone.getDefault().id
    ): String {
        val targetOffsetHours = longitude.coerceIn(-180.0, 180.0) / 15.0
        val cleanCountry = countryCode?.trim()?.uppercase(Locale.US)?.takeIf { it.length == 2 }

        if (cleanCountry != null) {
            val countryZones = runCatching {
                android.icu.util.TimeZone.getAvailableIDs(cleanCountry)?.toList().orEmpty()
            }.getOrDefault(emptyList())
                .filter { isCanonicalZoneId(it) }
                .map { normalizeTimeZoneId(it) }
                .distinct()

            if (countryZones.size == 1) return countryZones.first()
            if (countryZones.isNotEmpty()) {
                return countryZones.minByOrNull { id ->
                    val hours = TimeZone.getTimeZone(id).rawOffset / 3_600_000.0
                    abs(hours - targetOffsetHours)
                } ?: countryZones.first()
            }
        }

        if (preferredId.isNotBlank()) {
            val prefHours = TimeZone.getTimeZone(preferredId).rawOffset / 3_600_000.0
            if (abs(prefHours - targetOffsetHours) <= 1.25) {
                return preferredId
            }
        }

        val targetRawOffsetMs = targetOffsetHours.roundToInt().coerceIn(-12, 14) * 3_600_000
        val canonical = getSelectableTimeZones()
        val exactMatch = canonical.firstOrNull { TimeZone.getTimeZone(it).rawOffset == targetRawOffsetMs }
        if (exactMatch != null) return exactMatch

        return canonical.minByOrNull { id ->
            abs(TimeZone.getTimeZone(id).rawOffset - targetRawOffsetMs)
        } ?: preferredId.ifBlank { TimeZone.getDefault().id }
    }

    internal fun normalizeTimeZoneId(id: String): String = when (id) {
        "Asia/Calcutta" -> "Asia/Kolkata"
        "Asia/Dacca" -> "Asia/Dhaka"
        "Asia/Katmandu" -> "Asia/Kathmandu"
        "Asia/Saigon" -> "Asia/Ho_Chi_Minh"
        "Asia/Rangoon" -> "Asia/Yangon"
        "Asia/Ujung_Pandang" -> "Asia/Makassar"
        "Asia/Macao" -> "Asia/Macau"
        "Europe/Kiev" -> "Europe/Kyiv"
        else -> id
    }

    private val cachedSelectableTimeZones: List<String> by lazy {
        TimeZone.getAvailableIDs()
            .filter { isCanonicalZoneId(it) }
            .map { normalizeTimeZoneId(it) }
            .distinct()
            .sorted()
    }

    fun getSelectableTimeZones(): List<String> = cachedSelectableTimeZones

    private fun isCanonicalZoneId(id: String): Boolean {
        if (!id.contains('/')) return false
        if (id.startsWith("Etc/") || id.startsWith("SystemV/")) return false
        return id.startsWith("Africa/") ||
            id.startsWith("America/") ||
            id.startsWith("Antarctica/") ||
            id.startsWith("Asia/") ||
            id.startsWith("Atlantic/") ||
            id.startsWith("Australia/") ||
            id.startsWith("Europe/") ||
            id.startsWith("Indian/") ||
            id.startsWith("Pacific/")
    }

    fun formatUtcOffset(timeZoneId: String, timestampMs: Long = System.currentTimeMillis()): String {
        val tz = if (timeZoneId.isNotBlank()) TimeZone.getTimeZone(timeZoneId) else TimeZone.getDefault()
        val offsetMins = tz.getOffset(timestampMs) / 60_000
        val sign = if (offsetMins >= 0) "+" else "-"
        val absMins = abs(offsetMins)
        val hours = absMins / 60
        val mins = absMins % 60
        return String.format(Locale.US, "UTC%s%02d:%02d", sign, hours, mins)
    }

    /**
     * Triggers a short, subtle, battery-efficient haptic pulse on Qibla alignment while
     * respecting Android VIBRATE permission, vibrator hardware, haptic system setting,
     * and silent ringer mode.
     */
    @Suppress("DEPRECATION")
    fun triggerSubtleQiblaVibration(context: Context): Boolean {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.VIBRATE) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }

        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        if (audioManager?.ringerMode == AudioManager.RINGER_MODE_SILENT) {
            return false
        }

        val hapticsEnabled = runCatching {
            Settings.System.getInt(
                context.contentResolver,
                Settings.System.HAPTIC_FEEDBACK_ENABLED,
                1
            ) == 1
        }.getOrDefault(true)
        if (!hapticsEnabled) {
            return false
        }

        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)
                ?.defaultVibrator
        } else {
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        } ?: return false

        if (!vibrator.hasVibrator()) {
            return false
        }

        return runCatching {
            val effect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK)
            } else {
                val amplitude = if (vibrator.hasAmplitudeControl()) 96 else VibrationEffect.DEFAULT_AMPLITUDE
                VibrationEffect.createOneShot(35L, amplitude)
            }
            vibrator.vibrate(effect)
            true
        }.getOrDefault(false)
    }
}

object CompassMath {
    private const val RAD_TO_DEG = (180.0 / Math.PI).toFloat()

    /**
     * Extracts magnetic azimuth, pitch, roll, and normalized tilt coordinates from a row-major
     * 3x3 Android rotation matrix (device -> world East/North/Up), accounting for display
     * rotation (Surface.ROTATION_0/90/180/270) and steep upright viewing angles.
     */
    fun extractOrientation(
        rotMatrix: FloatArray,
        displayRotation: Int = Surface.ROTATION_0
    ): CompassOrientation {
        if (rotMatrix.size < 9) {
            return CompassOrientation(0f, 0f, 0f, 0f, 0f, false)
        }
        // Device basis vectors expressed in world (East, North, Up) coordinates
        val xE = rotMatrix[0]; val xN = rotMatrix[3]; val xU = rotMatrix[6]
        val yE = rotMatrix[1]; val yN = rotMatrix[4]; val yU = rotMatrix[7]
        val zE = rotMatrix[2]; val zN = rotMatrix[5]; val zU = rotMatrix[8]

        // Map to screen-aligned basis (right, up, out-of-screen)
        val rightU: Float
        val upE: Float
        val upN: Float
        val upU: Float
        when (displayRotation) {
            Surface.ROTATION_90 -> {
                rightU = -yU
                upE = xE; upN = xN; upU = xU
            }
            Surface.ROTATION_180 -> {
                rightU = -xU
                upE = -yE; upN = -yN; upU = -yU
            }
            Surface.ROTATION_270 -> {
                rightU = yU
                upE = -xE; upN = -xN; upU = -xU
            }
            else -> {
                rightU = xU
                upE = yE; upN = yN; upU = yU
            }
        }

        val pitchDeg = asin((-upU).coerceIn(-1f, 1f)) * RAD_TO_DEG
        val rollDeg = atan2(-rightU, zU) * RAD_TO_DEG

        // When held nearly upright, screen-up approaches vertical; project through the rear/front axis
        val upHorizontal = hypot(upE.toDouble(), upN.toDouble())
        val forwardE: Float
        val forwardN: Float
        if (upHorizontal < 0.35 || abs(pitchDeg) > 65f) {
            if (upU >= 0f) {
                forwardE = -zE
                forwardN = -zN
            } else {
                forwardE = zE
                forwardN = zN
            }
        } else {
            forwardE = upE
            forwardN = upN
        }

        val rawAzimuth = atan2(forwardE.toDouble(), forwardN.toDouble()) * (180.0 / Math.PI)
        val azimuthDeg = ((rawAzimuth.toFloat() % 360f) + 360f) % 360f
        val safeAzimuth = if (azimuthDeg.isFinite()) azimuthDeg else 0f

        return CompassOrientation(
            azimuthDegrees = safeAzimuth,
            pitchDegrees = if (pitchDeg.isFinite()) pitchDeg else 0f,
            rollDegrees = if (rollDeg.isFinite()) rollDeg else 0f,
            tiltX = rightU.coerceIn(-1f, 1f),
            tiltY = (-upU).coerceIn(-1f, 1f),
            isTiltedSteeply = abs(pitchDeg) > 50f || abs(rollDeg) > 45f
        )
    }

    /**
     * Returns magnetic declination in degrees (add to magnetic heading to get True North).
     */
    fun getMagneticDeclination(
        latitude: Double,
        longitude: Double,
        altitudeMeters: Double = 0.0,
        timeMillis: Long = System.currentTimeMillis()
    ): Float {
        return runCatching {
            GeomagneticField(
                latitude.toFloat().coerceIn(-90f, 90f),
                longitude.toFloat().coerceIn(-180f, 180f),
                altitudeMeters.toFloat(),
                timeMillis
            ).declination
        }.getOrDefault(0f)
    }

    /**
     * Circular exponential smoothing on unit vector components to prevent 359° <-> 0° wrap jitter.
     */
    fun smoothHeadingDegrees(currentDeg: Float, targetDeg: Float, alpha: Float = 0.18f): Float {
        val curRad = Math.toRadians(currentDeg.toDouble())
        val tgtRad = Math.toRadians(targetDeg.toDouble())
        val x = (1.0 - alpha) * cos(curRad) + alpha * cos(tgtRad)
        val y = (1.0 - alpha) * sin(curRad) + alpha * sin(tgtRad)
        val deg = Math.toDegrees(atan2(y, x)).toFloat()
        return ((deg % 360f) + 360f) % 360f
    }

    /**
     * Returns a continuous unwrapped angle closest to [previousContinuous] for smooth Compose rotation.
     */
    fun unwrapAngle(previousContinuous: Float, newTarget0To360: Float): Float {
        val normalizedTarget = ((newTarget0To360 % 360f) + 360f) % 360f
        val normalizedPrev = ((previousContinuous % 360f) + 360f) % 360f
        var delta = normalizedTarget - normalizedPrev
        if (delta > 180f) delta -= 360f
        if (delta < -180f) delta += 360f
        return previousContinuous + delta
    }

    /**
     * Signed angular difference from current True Heading to Qibla Bearing in [-180, +180].
     * Positive = turn right (clockwise), Negative = turn left (counter-clockwise).
     */
    fun relativeQiblaDelta(qiblaBearing: Float, trueHeading: Float): Float {
        return ((((qiblaBearing - trueHeading) % 360f) + 540f) % 360f) - 180f
    }

    /**
     * Evaluates Qibla alignment with hysteresis to prevent continuous chatter around the threshold.
     * Enters alignment within ±[enterThresholdDeg] and exits only beyond ±[exitThresholdDeg].
     */
    fun updateAlignmentState(
        currentlyAligned: Boolean,
        relativeDeltaDeg: Float,
        hasSensorReading: Boolean,
        enterThresholdDeg: Float = 3.0f,
        exitThresholdDeg: Float = 8.0f
    ): Boolean {
        if (!hasSensorReading) return false
        val absDelta = abs(relativeDeltaDeg)
        return if (currentlyAligned) {
            absDelta <= exitThresholdDeg
        } else {
            absDelta <= enterThresholdDeg
        }
    }
}
