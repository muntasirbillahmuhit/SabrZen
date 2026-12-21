package com.example.ui.screens

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.view.Display
import android.view.Surface
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.SabrZenUiState
import com.example.data.CompassMath
import com.example.data.LocationHelper
import com.example.data.PrayerCalculator
import com.example.ui.designsystem.*
import com.example.ui.theme.SabrZenThemeTokens
import com.example.ui.theme.SabrZenTypography
import com.example.ui.theme.findActivity
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

private val CARDINAL_LABEL_ANGLES = listOf("N" to 0f, "E" to 90f, "S" to 180f, "W" to 270f)

@Composable
fun QiblaScreen(
    uiState: SabrZenUiState,
    onRequestLocation: () -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val tokens = SabrZenThemeTokens.colors

    val hasCoordinates = uiState.settings.hasCoordinates
    var smoothedMagneticHeading by remember { mutableFloatStateOf(0f) }
    var continuousDialRotation by remember { mutableFloatStateOf(0f) }
    var continuousNeedleRotation by remember {
        mutableFloatStateOf(if (hasCoordinates) uiState.qiblaBearing.toFloat() else 0f)
    }
    var tiltX by remember { mutableFloatStateOf(0f) }
    var tiltY by remember { mutableFloatStateOf(0f) }
    var isTiltedSteeply by remember { mutableStateOf(false) }
    var hasSensor by remember { mutableStateOf(true) }
    var hasSensorReading by remember { mutableStateOf(false) }
    var isAligned by remember { mutableStateOf(false) }
    var sensorAccuracy by remember { mutableIntStateOf(SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM) }
    val altitudeMeters = uiState.altitudeMeters
    var showCalibrationDialog by remember { mutableStateOf(false) }

    // Lifecycle-aware hardware sensor registration with fallback chain:
    // 1. TYPE_ROTATION_VECTOR (gyro + accel + mag)
    // 2. TYPE_GEOMAGNETIC_ROTATION_VECTOR (accel + mag, for gyro-less devices)
    // 3. TYPE_ACCELEROMETER + TYPE_MAGNETIC_FIELD
    DisposableEffect(context, lifecycleOwner) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val rotationSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val geoRotationSensor = if (rotationSensor == null) {
            sensorManager?.getDefaultSensor(Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR)
        } else null
        val accelSensor = if (rotationSensor == null && geoRotationSensor == null) {
            sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        } else null
        val magnetSensor = if (rotationSensor == null && geoRotationSensor == null) {
            sensorManager?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
        } else null

        val hasUsableSensors = sensorManager != null && (
            rotationSensor != null ||
                geoRotationSensor != null ||
                (accelSensor != null && magnetSensor != null)
            )

        if (!hasUsableSensors || sensorManager == null) {
            hasSensor = false
            onDispose { }
        } else {
            hasSensor = true
            val displayRef = resolveDisplay(context)
            val rotMatrix = FloatArray(9)
            val inclinationMatrix = FloatArray(9)
            val accelReading = FloatArray(3)
            val magnetReading = FloatArray(3)
            var hasAccel = false
            var hasMagnet = false
            var isRegistered = false
            val lowPassAlpha = 0.25f

            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    if (event.values.size < 3) return
                    var hasMatrix = false
                    when (event.sensor.type) {
                        Sensor.TYPE_ROTATION_VECTOR,
                        Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR -> {
                            runCatching {
                                SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
                                hasMatrix = true
                            }
                            if (event.sensor.type == Sensor.TYPE_ROTATION_VECTOR &&
                                event.values.size >= 5 &&
                                event.values[4] >= 0f
                            ) {
                                val errRad = event.values[4]
                                sensorAccuracy = when {
                                    errRad <= 0.18f -> SensorManager.SENSOR_STATUS_ACCURACY_HIGH
                                    errRad <= 0.40f -> SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM
                                    else -> SensorManager.SENSOR_STATUS_ACCURACY_LOW
                                }
                            } else if (event.accuracy >= SensorManager.SENSOR_STATUS_UNRELIABLE) {
                                sensorAccuracy = event.accuracy
                            }
                        }
                        Sensor.TYPE_ACCELEROMETER -> {
                            if (!hasAccel) {
                                System.arraycopy(event.values, 0, accelReading, 0, 3)
                                hasAccel = true
                            } else {
                                for (i in 0..2) {
                                    accelReading[i] += lowPassAlpha * (event.values[i] - accelReading[i])
                                }
                            }
                        }
                        Sensor.TYPE_MAGNETIC_FIELD -> {
                            if (!hasMagnet) {
                                System.arraycopy(event.values, 0, magnetReading, 0, 3)
                                hasMagnet = true
                            } else {
                                for (i in 0..2) {
                                    magnetReading[i] += lowPassAlpha * (event.values[i] - magnetReading[i])
                                }
                            }
                            if (event.accuracy >= SensorManager.SENSOR_STATUS_UNRELIABLE) {
                                sensorAccuracy = event.accuracy
                            }
                        }
                    }

                    if (!hasMatrix && rotationSensor == null && geoRotationSensor == null && hasAccel && hasMagnet) {
                        hasMatrix = SensorManager.getRotationMatrix(
                            rotMatrix,
                            inclinationMatrix,
                            accelReading,
                            magnetReading
                        )
                    }

                    if (hasMatrix) {
                        val displayRotation = runCatching { displayRef?.rotation }.getOrNull()
                            ?: Surface.ROTATION_0
                        val orientation = CompassMath.extractOrientation(rotMatrix, displayRotation)
                        smoothedMagneticHeading = if (!hasSensorReading) {
                            hasSensorReading = true
                            orientation.azimuthDegrees
                        } else {
                            CompassMath.smoothHeadingDegrees(
                                currentDeg = smoothedMagneticHeading,
                                targetDeg = orientation.azimuthDegrees
                            )
                        }
                        tiltX += 0.22f * (orientation.tiltX - tiltX)
                        tiltY += 0.22f * (orientation.tiltY - tiltY)
                        isTiltedSteeply = orientation.isTiltedSteeply
                    }
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
                    val type = sensor?.type ?: return
                    if (type == Sensor.TYPE_MAGNETIC_FIELD ||
                        type == Sensor.TYPE_ROTATION_VECTOR ||
                        type == Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR
                    ) {
                        sensorAccuracy = accuracy
                    }
                }
            }

            fun register() {
                if (isRegistered) return
                when {
                    rotationSensor != null -> {
                        sensorManager.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_UI)
                    }
                    geoRotationSensor != null -> {
                        sensorManager.registerListener(listener, geoRotationSensor, SensorManager.SENSOR_DELAY_UI)
                    }
                    else -> {
                        sensorManager.registerListener(listener, accelSensor, SensorManager.SENSOR_DELAY_UI)
                        sensorManager.registerListener(listener, magnetSensor, SensorManager.SENSOR_DELAY_UI)
                    }
                }
                isRegistered = true
            }

            fun unregister() {
                if (!isRegistered) return
                sensorManager.unregisterListener(listener)
                isRegistered = false
            }

            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> register()
                    Lifecycle.Event.ON_PAUSE -> unregister()
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                register()
            }

            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
                unregister()
            }
        }
    }

    val declination = remember(hasCoordinates, uiState.settings.latitude, uiState.settings.longitude, altitudeMeters) {
        if (!hasCoordinates) {
            0f
        } else {
            CompassMath.getMagneticDeclination(
                latitude = uiState.settings.latitude,
                longitude = uiState.settings.longitude,
                altitudeMeters = altitudeMeters
            )
        }
    }

    val trueHeading = ((smoothedMagneticHeading + declination) % 360f + 360f) % 360f
    val qiblaBearing = uiState.qiblaBearing.toFloat()
    val relativeDelta = CompassMath.relativeQiblaDelta(qiblaBearing, trueHeading)
    val isAtKaaba = hasCoordinates && uiState.kaabaDistanceKm == 0

    // Maintain continuous unwrapped angles so dial & needle never spin backwards across 0°/360°
    LaunchedEffect(trueHeading, qiblaBearing, hasSensor, hasSensorReading, hasCoordinates) {
        val activeHeading = hasSensor && hasSensorReading
        val dialTarget = if (activeHeading) ((-trueHeading % 360f) + 360f) % 360f else 0f
        val needleTarget = when {
            !hasCoordinates -> 0f
            activeHeading -> (((qiblaBearing - trueHeading) % 360f) + 360f) % 360f
            else -> qiblaBearing
        }
        continuousDialRotation = CompassMath.unwrapAngle(continuousDialRotation, dialTarget)
        continuousNeedleRotation = CompassMath.unwrapAngle(continuousNeedleRotation, needleTarget)
    }

    // Trigger subtle one-shot vibration only when transitioning into Qibla alignment with valid coordinates
    LaunchedEffect(relativeDelta, hasSensor, hasSensorReading, hasCoordinates, isAtKaaba) {
        val nextAligned = if (isAtKaaba) {
            false
        } else {
            CompassMath.updateAlignmentState(
                currentlyAligned = isAligned,
                relativeDeltaDeg = relativeDelta,
                hasSensorReading = hasCoordinates && hasSensor && hasSensorReading
            )
        }
        if (nextAligned != isAligned) {
            isAligned = nextAligned
            if (nextAligned) {
                LocationHelper.triggerSubtleQiblaVibration(context)
            }
        }
    }

    val animatedDialRotation by animateFloatAsState(
        targetValue = continuousDialRotation,
        animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing),
        label = "dialRotation"
    )
    val animatedNeedleRotation by animateFloatAsState(
        targetValue = continuousNeedleRotation,
        animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing),
        label = "needleRotation"
    )

    val cardinal = PrayerCalculator.getCompassCardinal(uiState.qiblaBearing)
    val needsCalibration = hasSensor &&
        hasSensorReading &&
        sensorAccuracy <= SensorManager.SENSOR_STATUS_ACCURACY_LOW

    val statusText = when {
        uiState.isLocating && !hasCoordinates -> stringResource(R.string.location_finding_status)
        !hasCoordinates -> "LOCATION UNAVAILABLE"
        isAtKaaba -> "AT MASJID AL-HARAM"
        !hasSensor -> "COMPASS UNAVAILABLE"
        !hasSensorReading -> "DETECTING DIRECTION..."
        isAligned -> "FACING QIBLA"
        isTiltedSteeply -> "HOLD PHONE FLAT"
        relativeDelta > 0f -> "TURN RIGHT ${abs(relativeDelta).roundToInt()}°"
        else -> "TURN LEFT ${abs(relativeDelta).roundToInt()}°"
    }

    val statusDotColor = when {
        isAligned -> tokens.signalRed
        uiState.isLocating && !hasCoordinates -> tokens.signalRed
        !hasCoordinates || !hasSensor || !hasSensorReading -> tokens.textMuted
        else -> MaterialTheme.colorScheme.onBackground
    }

    val qiblaText = when {
        !hasCoordinates -> "--°"
        isAtKaaba -> "KAABA"
        else -> "${qiblaBearing.roundToInt()}° $cardinal"
    }

    val compassText = if (hasSensor && hasSensorReading) {
        "${trueHeading.roundToInt()}° ${PrayerCalculator.getCompassCardinal(trueHeading.toDouble())}"
    } else {
        "--°"
    }

    val distanceText = if (hasCoordinates) {
        String.format(Locale.US, "%,d km", uiState.kaabaDistanceKm)
    } else {
        "--"
    }

    val unavailableMessage = when {
        !hasCoordinates && uiState.locationError != null -> uiState.locationError
        !hasSensor && !hasCoordinates -> "Compass and location are unavailable on this device."
        !hasSensor -> "This device does not support a live compass. Face $qiblaText."
        !hasCoordinates -> "Location is needed to find the Qibla direction."
        else -> null
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("qibla_screen")
    ) {
        SabrZenTopBar(title = "Qibla")

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val isWideLandscape = maxWidth > maxHeight && maxWidth >= 600.dp

            if (isWideLandscape) {
                val dialSize = minOf(maxHeight - 40.dp, maxWidth * 0.44f).coerceIn(208.dp, 320.dp)
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 28.dp, vertical = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(36.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    QiblaCompassDial(
                        dialSize = dialSize,
                        animatedDialRotation = animatedDialRotation,
                        animatedNeedleRotation = animatedNeedleRotation,
                        relativeDelta = relativeDelta,
                        showTurnArc = hasCoordinates && hasSensor && hasSensorReading && !isAtKaaba,
                        showNeedle = hasCoordinates && !isAtKaaba,
                        showLevelBubble = hasSensor && hasSensorReading,
                        tiltX = tiltX,
                        tiltY = tiltY,
                        isTiltedSteeply = isTiltedSteeply,
                        isAligned = isAligned,
                        statusDescription = statusText
                    )

                    Column(
                        modifier = Modifier.widthIn(min = 240.dp, max = 340.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        QiblaStatusRow(
                            text = statusText,
                            dotColor = statusDotColor,
                            isAligned = isAligned
                        )
                        QiblaEssentialReadout(
                            qiblaText = qiblaText,
                            compassText = compassText,
                            distanceText = distanceText,
                            isAligned = isAligned
                        )
                        QiblaFooterNotice(
                            unavailableMessage = unavailableMessage,
                            showEnableLocation = !hasCoordinates,
                            isLocating = uiState.isLocating,
                            onRequestLocation = onRequestLocation,
                            needsCalibration = needsCalibration,
                            onOpenCalibration = { showCalibrationDialog = true }
                        )
                    }
                }
            } else {
                val dialSize = minOf(maxWidth - 48.dp, maxHeight * 0.56f).coerceIn(216.dp, 312.dp)
                val minContentHeight = (maxHeight - 32.dp).coerceAtLeast(0.dp)
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 420.dp)
                            .heightIn(min = minContentHeight),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically)
                    ) {
                        QiblaStatusRow(
                            text = statusText,
                            dotColor = statusDotColor,
                            isAligned = isAligned
                        )

                        QiblaCompassDial(
                            dialSize = dialSize,
                            animatedDialRotation = animatedDialRotation,
                            animatedNeedleRotation = animatedNeedleRotation,
                            relativeDelta = relativeDelta,
                            showTurnArc = hasCoordinates && hasSensor && hasSensorReading && !isAtKaaba,
                            showNeedle = hasCoordinates && !isAtKaaba,
                            showLevelBubble = hasSensor && hasSensorReading,
                            tiltX = tiltX,
                            tiltY = tiltY,
                            isTiltedSteeply = isTiltedSteeply,
                            isAligned = isAligned,
                            statusDescription = statusText
                        )

                        QiblaEssentialReadout(
                            qiblaText = qiblaText,
                            compassText = compassText,
                            distanceText = distanceText,
                            isAligned = isAligned
                        )

                        QiblaFooterNotice(
                            unavailableMessage = unavailableMessage,
                            showEnableLocation = !hasCoordinates,
                            isLocating = uiState.isLocating,
                            onRequestLocation = onRequestLocation,
                            needsCalibration = needsCalibration,
                            onOpenCalibration = { showCalibrationDialog = true }
                        )
                    }
                }
            }
        }
    }

    if (showCalibrationDialog) {
        SabrZenDialog(
            title = "Calibrate Compass",
            subtitle = "IMPROVE ACCURACY",
            onDismissRequest = { showCalibrationDialog = false }
        ) {
            Text(
                text = "1. Move away from metal objects, magnetic cases, laptops, or speakers.",
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                text = "2. Slowly move your phone in a figure-8 motion three times until the compass settles.",
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
private fun QiblaStatusRow(
    text: String,
    dotColor: androidx.compose.ui.graphics.Color,
    isAligned: Boolean
) {
    val tokens = SabrZenThemeTokens.colors
    val animatedDotColor by animateColorAsState(
        targetValue = dotColor,
        animationSpec = tween(durationMillis = 180),
        label = "qiblaStatusDot"
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(vertical = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(animatedDotColor)
        )
        Text(
            text = text,
            style = SabrZenTypography.dotLabel.copy(
                fontSize = 11.sp,
                letterSpacing = 1.4.sp
            ),
            color = if (isAligned) tokens.signalRed else tokens.textMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("qibla_status_text")
        )
    }
}

@Composable
private fun QiblaEssentialReadout(
    qiblaText: String,
    compassText: String,
    distanceText: String,
    isAligned: Boolean
) {
    val tokens = SabrZenThemeTokens.colors
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = qiblaText,
                style = SabrZenTypography.dotDisplayMedium.copy(fontSize = 30.sp),
                color = if (isAligned) tokens.signalRed else MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("qibla_direction_value")
            )
            Text(
                text = "QIBLA",
                style = SabrZenTypography.dotLabel,
                color = tokens.textMuted
            )
        }

        DotMatrixDivider()

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = compassText,
                    style = SabrZenTypography.monoLarge.copy(fontSize = 18.sp),
                    color = if (isAligned) tokens.signalRed else MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("qibla_heading_value")
                )
                Text(
                    text = "COMPASS",
                    style = SabrZenTypography.dotLabel,
                    color = tokens.textMuted
                )
            }

            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(32.dp)
                    .background(tokens.borderSubtle)
            )

            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = distanceText,
                    style = SabrZenTypography.monoLarge.copy(fontSize = 18.sp),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("qibla_distance_value")
                )
                Text(
                    text = "DISTANCE",
                    style = SabrZenTypography.dotLabel,
                    color = tokens.textMuted
                )
            }
        }
    }
}

@Composable
private fun QiblaFooterNotice(
    unavailableMessage: String?,
    showEnableLocation: Boolean,
    isLocating: Boolean,
    onRequestLocation: () -> Unit,
    needsCalibration: Boolean,
    onOpenCalibration: () -> Unit
) {
    val tokens = SabrZenThemeTokens.colors
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        AnimatedVisibility(
            visible = unavailableMessage != null,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(140))
        ) {
            Text(
                text = unavailableMessage.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = tokens.textMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(horizontal = 8.dp)
                    .testTag("qibla_unavailable_message")
            )
        }

        AnimatedVisibility(
            visible = showEnableLocation,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(140))
        ) {
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .border(
                        1.dp,
                        if (isLocating) tokens.borderStrong else tokens.signalRed.copy(alpha = 0.65f),
                        RoundedCornerShape(999.dp)
                    )
                    .background(
                        if (isLocating) MaterialTheme.colorScheme.surfaceVariant
                        else tokens.signalRedContainer.copy(alpha = 0.45f)
                    )
                    .clickable(enabled = !isLocating, onClick = onRequestLocation)
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .testTag("qibla_enable_location_button"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isLocating) {
                        stringResource(R.string.location_finding_status)
                    } else {
                        stringResource(R.string.location_enable_button)
                    },
                    style = SabrZenTypography.dotLabel.copy(fontSize = 10.sp),
                    color = if (isLocating) tokens.textMuted else tokens.signalRed,
                    maxLines = 1
                )
            }
        }

        AnimatedVisibility(
            visible = needsCalibration,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(140))
        ) {
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .border(1.dp, tokens.signalRed.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
                    .background(tokens.signalRedContainer.copy(alpha = 0.45f))
                    .clickable(onClick = onOpenCalibration)
                    .padding(horizontal = 18.dp, vertical = 10.dp)
                    .testTag("qibla_calibrate_button"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(tokens.signalRed)
                    )
                    Text(
                        text = "CALIBRATE COMPASS",
                        style = SabrZenTypography.dotLabel.copy(fontSize = 10.sp),
                        color = tokens.signalRed,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun QiblaCompassDial(
    dialSize: Dp,
    animatedDialRotation: Float,
    animatedNeedleRotation: Float,
    relativeDelta: Float,
    showTurnArc: Boolean,
    showNeedle: Boolean,
    showLevelBubble: Boolean,
    tiltX: Float,
    tiltY: Float,
    isTiltedSteeply: Boolean,
    isAligned: Boolean,
    statusDescription: String
) {
    val tokens = SabrZenThemeTokens.colors
    val textMeasurer = rememberTextMeasurer()
    val primaryLine = MaterialTheme.colorScheme.onBackground
    val subtleLine = tokens.borderSubtle
    val mutedText = tokens.textMuted
    val red = tokens.signalRed
    val surfaceBg = MaterialTheme.colorScheme.surface
    val borderColor by animateColorAsState(
        targetValue = if (isAligned) red else tokens.borderStrong,
        animationSpec = tween(durationMillis = 180),
        label = "qiblaBorderColor"
    )
    val borderWidth by animateDpAsState(
        targetValue = if (isAligned) 2.dp else 1.dp,
        animationSpec = tween(durationMillis = 180),
        label = "qiblaBorderWidth"
    )
    val cardinalStyle = MaterialTheme.typography.labelMedium.copy(
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp
    )
    val measuredCardinals = remember(textMeasurer, cardinalStyle, red, mutedText) {
        CARDINAL_LABEL_ANGLES.map { (label, angle) ->
            angle to textMeasurer.measure(
                text = label,
                style = cardinalStyle.copy(color = if (label == "N") red else mutedText)
            )
        }
    }
    val needlePath = remember { Path() }

    Box(
        modifier = Modifier
            .size(dialSize)
            .clip(CircleShape)
            .background(surfaceBg)
            .border(width = borderWidth, color = borderColor, shape = CircleShape)
            .semantics {
                contentDescription = "Qibla compass, $statusDescription"
            }
            .testTag("qibla_compass_dial"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp)
        ) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = size.minDimension / 2f

            if (isAligned) {
                drawCircle(
                    color = red.copy(alpha = 0.14f),
                    radius = radius,
                    center = center,
                    style = Stroke(width = 10.dp.toPx())
                )
            }

            drawCircle(
                color = subtleLine,
                radius = radius,
                center = center,
                style = Stroke(1.dp.toPx())
            )
            drawCircle(
                color = subtleLine.copy(alpha = 0.7f),
                radius = radius * 0.62f,
                center = center,
                style = Stroke(1.dp.toPx())
            )

            if (showTurnArc && !isAligned && abs(relativeDelta) > 2f) {
                drawArc(
                    color = red.copy(alpha = 0.48f),
                    startAngle = -90f,
                    sweepAngle = relativeDelta.coerceIn(-180f, 180f),
                    useCenter = false,
                    topLeft = Offset(center.x - radius, center.y - radius),
                    size = Size(radius * 2f, radius * 2f),
                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // Fixed 12 o'clock reference marker
            drawLine(
                color = if (isAligned) red else primaryLine.copy(alpha = 0.75f),
                start = Offset(center.x, center.y - radius - 5.dp.toPx()),
                end = Offset(center.x, center.y - radius + 8.dp.toPx()),
                strokeWidth = 2.4.dp.toPx(),
                cap = StrokeCap.Round
            )

            rotate(animatedDialRotation, pivot = center) {
                for (deg in 0 until 360 step 5) {
                    val isMajor = deg % 30 == 0
                    val rad = deg * PI.toFloat() / 180f
                    val startR = radius * if (isMajor) 0.87f else 0.93f
                    val endR = radius * 0.98f
                    drawLine(
                        color = when {
                            deg == 0 -> red
                            isMajor -> primaryLine
                            else -> mutedText.copy(alpha = 0.35f)
                        },
                        start = Offset(center.x + startR * sin(rad), center.y - startR * cos(rad)),
                        end = Offset(center.x + endR * sin(rad), center.y - endR * cos(rad)),
                        strokeWidth = if (isMajor) 1.8.dp.toPx() else 1.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                measuredCardinals.forEach { (angleDeg, measured) ->
                    val rad = angleDeg * PI.toFloat() / 180f
                    val labelRadius = radius * 0.74f
                    val lx = center.x + labelRadius * sin(rad)
                    val ly = center.y - labelRadius * cos(rad)
                    rotate(-animatedDialRotation, pivot = Offset(lx, ly)) {
                        drawText(
                            textLayoutResult = measured,
                            topLeft = Offset(
                                lx - measured.size.width / 2f,
                                ly - measured.size.height / 2f
                            )
                        )
                    }
                }
            }

            if (showNeedle) {
                rotate(animatedNeedleRotation, pivot = center) {
                    val tipY = center.y - radius * 0.62f
                    needlePath.reset()
                    needlePath.moveTo(center.x, tipY)
                    needlePath.lineTo(center.x - 7.dp.toPx(), center.y - 14.dp.toPx())
                    needlePath.lineTo(center.x, center.y - 22.dp.toPx())
                    needlePath.lineTo(center.x + 7.dp.toPx(), center.y - 14.dp.toPx())
                    needlePath.close()
                    drawPath(path = needlePath, color = red)

                    drawLine(
                        color = red,
                        start = center,
                        end = Offset(center.x, tipY + 6.dp.toPx()),
                        strokeWidth = 2.2.dp.toPx(),
                        cap = StrokeCap.Round
                    )

                    val boxSize = 13.dp.toPx()
                    val boxLeft = center.x - boxSize / 2f
                    val boxTop = center.y - radius * 0.85f - boxSize / 2f
                    drawRect(
                        color = surfaceBg,
                        topLeft = Offset(boxLeft, boxTop),
                        size = Size(boxSize, boxSize)
                    )
                    drawRect(
                        color = if (isAligned) red else primaryLine,
                        topLeft = Offset(boxLeft, boxTop),
                        size = Size(boxSize, boxSize),
                        style = Stroke(width = 1.6.dp.toPx())
                    )
                    drawLine(
                        color = red,
                        start = Offset(boxLeft + 2.dp.toPx(), boxTop + boxSize * 0.34f),
                        end = Offset(boxLeft + boxSize - 2.dp.toPx(), boxTop + boxSize * 0.34f),
                        strokeWidth = 1.5.dp.toPx()
                    )
                }
            }

            val levelRadius = radius * 0.11f
            drawCircle(
                color = subtleLine,
                radius = levelRadius,
                center = center,
                style = Stroke(1.dp.toPx())
            )
            if (showLevelBubble) {
                val rawMag = hypot(tiltX.toDouble(), tiltY.toDouble()).toFloat()
                val clampedMag = rawMag.coerceAtMost(1f)
                val scale = if (rawMag > 1e-4f) clampedMag / rawMag else 0f
                val bubbleOffset = Offset(
                    center.x + tiltX * scale * levelRadius * 0.78f,
                    center.y + tiltY * scale * levelRadius * 0.78f
                )
                drawCircle(
                    color = if (isTiltedSteeply) mutedText.copy(alpha = 0.55f) else red.copy(alpha = 0.35f),
                    radius = 3.5.dp.toPx(),
                    center = bubbleOffset
                )
            }
            drawCircle(color = primaryLine, radius = 4.5.dp.toPx(), center = center)
            drawCircle(color = red, radius = 2.dp.toPx(), center = center)
        }
    }
}

@Suppress("DEPRECATION")
private fun resolveDisplay(context: Context): Display? {
    val activity = context.findActivity()
    if (activity != null) {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { activity.display }.getOrNull()
        } else {
            activity.windowManager?.defaultDisplay
        }
    }
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        runCatching { context.display }.getOrNull()
    } else {
        (context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)?.defaultDisplay
    }
}
