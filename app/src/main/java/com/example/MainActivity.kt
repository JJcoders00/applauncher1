package com.example

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.BatteryManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date

class MainActivity : ComponentActivity() {
    private lateinit var launcherModel: LauncherModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        launcherModel = LauncherModel(this)

        setContent {
            MaterialTheme {
                val apps by launcherModel.installedApps.collectAsState(emptyList())

                LaunchedEffect(Unit) {
                    launcherModel.loadApps()
                }

                if (apps.isNotEmpty()) {
                    IOSLauncherScreen(
                        apps = apps,
                        onAppLaunch = { launchApp(it) },
                        onAppUninstall = { uninstallApp(it) }
                    )
                } else {
                    Box(modifier = Modifier.fillMaxSize().background(Color.Black))
                }
            }
        }
    }

    private fun launchApp(packageName: String) {
        val pm = packageManager
        val intent = pm.getLaunchIntentForPackage(packageName)
        if (intent != null) {
            startActivity(intent)
        }
    }

    private fun uninstallApp(packageName: String) {
        val intent = Intent(Intent.ACTION_DELETE).apply {
            data = Uri.parse("package:$packageName")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        startActivity(intent)
    }
}

@Composable
fun IOSLauncherScreen(
    apps: List<AppInfo>,
    onAppLaunch: (String) -> Unit,
    onAppUninstall: (String) -> Unit
) {
    var isJiggling by remember { mutableStateOf(false) }

    val dockApps = apps.take(minOf(4, apps.size))
    val desktopApps = apps.drop(dockApps.size)

    val appsPerPage = 24
    val desktopPages = if (desktopApps.isEmpty()) 1 else (desktopApps.size + appsPerPage - 1) / appsPerPage
    val totalPages = 1 + desktopPages

    val pagerState = rememberPagerState(initialPage = 1, pageCount = { totalPages })

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(onTap = { isJiggling = false })
            }
    ) {
        IOSWallpaper()

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            if (page == 0) {
                WidgetPage()
            } else {
                val pageIndex = page - 1
                val startIndex = pageIndex * appsPerPage
                val endIndex = minOf(startIndex + appsPerPage, desktopApps.size)
                val pageItems = if (startIndex < desktopApps.size) desktopApps.subList(startIndex, endIndex) else emptyList()

                AppGridScreen(
                    apps = pageItems,
                    isJiggling = isJiggling,
                    onAppLaunch = onAppLaunch,
                    onAppLongPress = { isJiggling = true },
                    onAppUninstall = onAppUninstall
                )
            }
        }

        // Pager indicators
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 126.dp),
            horizontalArrangement = Arrangement.Center
        ) {
            repeat(totalPages) { index ->
                val isSelected = pagerState.currentPage == index
                Box(
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .size(if (isSelected) 8.dp else 6.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) Color.White else Color.White.copy(alpha = 0.4f))
                )
            }
        }

        // Apple Dock
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .fillMaxWidth()
                .height(90.dp)
                .clip(RoundedCornerShape(32.dp))
                .background(Color.White.copy(alpha = 0.22f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                dockApps.forEach { app ->
                    AppIcon(
                        app = app,
                        isJiggling = isJiggling,
                        onClick = { onAppLaunch(app.packageName) },
                        onLongPress = { isJiggling = true },
                        onUninstall = { onAppUninstall(app.packageName) },
                        showLabel = false
                    )
                }
            }
        }
    }
}

@Composable
fun IOSWallpaper() {
    Box(modifier = Modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF0F2027), Color(0xFF203A43), Color(0xFF2C5364))
                )
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFFF0080).copy(alpha = 0.4f), Color.Transparent),
                    center = Offset(size.width * 1.1f, size.height * 0.15f),
                    radius = size.width
                ),
                center = Offset(size.width * 1.1f, size.height * 0.15f),
                radius = size.width
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF7928CA).copy(alpha = 0.5f), Color.Transparent),
                    center = Offset(-size.width * 0.2f, size.height * 0.85f),
                    radius = size.width * 1.2f
                ),
                center = Offset(-size.width * 0.2f, size.height * 0.85f),
                radius = size.width * 1.2f
            )
        }
    }
}

@Composable
fun AppGridScreen(
    apps: List<AppInfo>,
    isJiggling: Boolean,
    onAppLaunch: (String) -> Unit,
    onAppLongPress: () -> Unit,
    onAppUninstall: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 40.dp, start = 12.dp, end = 12.dp, bottom = 140.dp)
            .statusBarsPadding()
    ) {
        val rows = apps.chunked(4)
        for (rowItems in rows) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                for (app in rowItems) {
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        AppIcon(
                            app = app,
                            isJiggling = isJiggling,
                            onClick = { onAppLaunch(app.packageName) },
                            onLongPress = onAppLongPress,
                            onUninstall = { onAppUninstall(app.packageName) }
                        )
                    }
                }
                repeat(4 - rowItems.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
fun WidgetPage() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 40.dp, start = 20.dp, end = 20.dp)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            IOSCalendarWidget(modifier = Modifier.weight(1f).aspectRatio(1f))
            IOSBatteryWidget(modifier = Modifier.weight(1f).aspectRatio(1f))
        }
        Spacer(modifier = Modifier.height(16.dp))
        IOSWelcomeWidget(modifier = Modifier.fillMaxWidth().height(160.dp))
    }
}

@Composable
fun IOSCalendarWidget(modifier: Modifier = Modifier) {
    var time by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) {
        while (true) {
            time = Date()
            delay(1000)
        }
    }

    val dayName = SimpleDateFormat("EEEE").format(time)
    val dayNumber = SimpleDateFormat("d").format(time)

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xFF1C1C1E).copy(alpha = 0.85f))
            .padding(16.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Text(
                text = dayName.uppercase(),
                color = Color(0xFFFF453A),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.sp
            )
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = dayNumber,
                color = Color.White,
                fontSize = 58.sp,
                fontWeight = FontWeight.Light,
                letterSpacing = (-2).sp,
                modifier = Modifier.offset(y = 6.dp)
            )
        }
    }
}

@Composable
fun IOSBatteryWidget(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var batteryState by remember { mutableStateOf(100) }
    var isCharging by remember { mutableStateOf(false) }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
                val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                if (level != -1 && scale != -1) {
                    batteryState = (level * 100 / scale.toFloat()).toInt()
                }
                isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
            }
        }
        context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        onDispose { context.unregisterReceiver(receiver) }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xFF1C1C1E).copy(alpha = 0.85f))
    ) {
        val sweepAngle = (batteryState / 100f) * 360f
        val ringColor = if (isCharging) Color(0xFF32D74B) else if (batteryState > 20) Color(0xFF32D74B) else Color(0xFFFF453A)

        Box(modifier = Modifier.align(Alignment.Center).size(110.dp).padding(bottom = 12.dp)) {
            Canvas(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                val strokeWidth = 14.dp.toPx()
                drawArc(
                    color = Color(0xFF3A3A3C),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(strokeWidth, cap = StrokeCap.Round)
                )
                drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    sweepAngle = sweepAngle,
                    useCenter = false,
                    style = Stroke(strokeWidth, cap = StrokeCap.Round)
                )
            }
            Text(
                text = "$batteryState%",
                color = Color.White,
                fontWeight = FontWeight.Medium,
                fontSize = 20.sp,
                modifier = Modifier.align(Alignment.Center)
            )
        }
        Text(
            text = "iPhone", // Emulating the text of the device name shown on iOS battery widget
            color = Color.Gray,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp)
        )
    }
}

@Composable
fun IOSWelcomeWidget(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color(0xFF8E2DE2).copy(alpha=0.9f), Color(0xFF4A00E0).copy(alpha=0.9f))
                )
            )
            .padding(24.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
            Text(
                text = "Welcome to Elysium",
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Swipe right to access your apps. Long press any icon to activate Jiggle Mode.",
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 15.sp,
                fontWeight = FontWeight.Normal,
                lineHeight = 20.sp
            )
        }
    }
}

@Composable
fun AppIcon(
    app: AppInfo,
    isJiggling: Boolean,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
    onUninstall: () -> Unit,
    showLabel: Boolean = true
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.88f else 1f,
        animationSpec = spring(stiffness = 500f, dampingRatio = 0.6f),
        label = "press_scale"
    )

    val jiggleAnimation = rememberInfiniteTransition(label = "jiggle")
    val rotation by if (isJiggling) {
        jiggleAnimation.animateFloat(
            initialValue = -2.5f,
            targetValue = 2.5f,
            animationSpec = infiniteRepeatable(
                animation = tween(130, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
                initialStartOffset = StartOffset(offsetMillis = (app.id.hashCode() % 100 + 100))
            ),
            label = "rotation"
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    val tx by if (isJiggling) {
        jiggleAnimation.animateFloat(
            initialValue = -1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(140, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
                initialStartOffset = StartOffset(offsetMillis = (app.id.hashCode() % 100))
            ),
            label = "translation"
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(76.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                rotationZ = rotation
                translationX = tx
                translationY = -tx
            }
            .pointerInput(isJiggling) {
                detectTapGestures(
                    onTap = { if (!isJiggling) onClick() },
                    onLongPress = { if (!isJiggling) onLongPress() }
                )
            }
    ) {
        Box(
            modifier = Modifier.size(60.dp)
        ) {
            androidx.compose.foundation.Image(
                bitmap = app.icon,
                contentDescription = app.label,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(14.dp)), // Authentic iOS squircle approximation
                contentScale = ContentScale.Crop
            )

            if (isJiggling) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset(x = (-6).dp, y = (-6).dp)
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFE5E5E5))
                        .clickable { onUninstall() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Uninstall",
                        tint = Color.Black,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        if (showLabel) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = app.label,
                color = Color.White,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                fontWeight = FontWeight.Medium,
                style = TextStyle(
                    shadow = Shadow(
                        color = Color.Black.copy(alpha = 0.5f),
                        offset = Offset(0f, 2f),
                        blurRadius = 4f
                    )
                )
            )
        }
    }
}
