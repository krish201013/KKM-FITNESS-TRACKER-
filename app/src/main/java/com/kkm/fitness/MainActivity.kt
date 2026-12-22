package com.kkm.fitness

import android.content.Context
import android.graphics.BitmapFactory
import android.hardware.*
import android.os.*
import androidx.activity.*
import androidx.activity.compose.*
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay
import java.io.File
import java.time.LocalDate

class Store(c: Context) {
    private val p = c.getSharedPreferences("kkm", 0)
    private var tick by mutableIntStateOf(0)
    fun get(k: String, d: Int = 0): Int { tick; return p.getInt(k, d) }
    fun set(k: String, v: Int) { p.edit().putInt(k, v).apply(); tick++ }
    fun add(k: String, v: Int) = set(k, get(k) + v)
}
fun day(back: Long = 0) = LocalDate.now().minusDays(back).toString()

class MainActivity : ComponentActivity(), SensorEventListener {
    private lateinit var store: Store
    private val sensors by lazy { getSystemService(SensorManager::class.java) }
    private val ask = registerForActivityResult(RequestPermission()) { if (it) listen() }
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        enableEdgeToEdge()
        store = Store(this)
        setContent { MaterialTheme(darkColorScheme()) { App(store) } }
        ask.launch(android.Manifest.permission.ACTIVITY_RECOGNITION)
    }
    private fun listen() {
        sensors.unregisterListener(this)
        sensors.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)?.let { sensors.registerListener(this, it, SensorManager.SENSOR_DELAY_UI) }
    }
    override fun onResume() { super.onResume(); listen() }
    override fun onPause() { super.onPause(); sensors.unregisterListener(this) }
    override fun onSensorChanged(e: SensorEvent) {
        val now = e.values[0].toInt()
        val last = store.get("last", -1)
        if (last >= 0) store.add("steps" + day(), if (now >= last) now - last else now)
        store.set("last", now)
    }
    override fun onAccuracyChanged(s: Sensor?, a: Int) {}
}

@Composable
fun Glass(mod: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    var down by remember { mutableStateOf(false) }
    val s by animateFloatAsState(if (down) .94f else 1f, spring(.4f, 500f), label = "squish")
    val click by rememberUpdatedState(onClick)
    val shape = RoundedCornerShape(28.dp)
    Column(mod.graphicsLayer { scaleX = s; scaleY = s }.clip(shape)
        .background(Brush.linearGradient(listOf(Color.White.copy(.22f), Color.White.copy(.07f))))
        .border(1.dp, Brush.linearGradient(listOf(Color.White.copy(.7f), Color.White.copy(.1f))), shape)
        .then(if (onClick == null) Modifier else Modifier.pointerInput(Unit) {
            detectTapGestures(onPress = { down = true; tryAwaitRelease(); down = false }, onTap = { click?.invoke() })
        }).padding(18.dp), content = content)
}

@Composable fun T(s: String, size: Int = 16) = Text(s, color = Color.White, fontSize = size.sp)

val themes = listOf(
    listOf(Color(0xFF0B1E3F), Color(0xFF00C2A8), Color(0xFF6A5CFF)),
    listOf(Color(0xFF2A0B35), Color(0xFFFF5E78), Color(0xFFFFB347)),
    listOf(Color(0xFF04251C), Color(0xFF7CFF6B), Color(0xFF0091FF)))

@Composable
fun Wallpaper(store: Store) {
    val c = LocalContext.current
    val image = remember(store.get("wall")) {
        File(c.filesDir, "wall").takeIf { store.get("wall") > 0 && it.exists() }?.let {
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(it.path, o)
            o.inSampleSize = maxOf(1, maxOf(o.outWidth, o.outHeight) / 1600)
            o.inJustDecodeBounds = false
            BitmapFactory.decodeFile(it.path, o)?.asImageBitmap()
        }
    }
    if (image != null) {
        Image(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Box(Modifier.fillMaxSize().background(Color.Black.copy(.35f)))
    } else {
        val t = themes[store.get("theme")]
        val move = rememberInfiniteTransition(label = "bg").animateFloat(0f, 1f,
            infiniteRepeatable(tween(9000), RepeatMode.Reverse), label = "m")
        Canvas(Modifier.fillMaxSize()) {
            drawRect(t[0])
            listOf(Offset(size.width * move.value, size.height * .2f), Offset(size.width * (1 - move.value), size.height * .75f))
                .forEachIndexed { i, o ->
                    drawCircle(Brush.radialGradient(listOf(t[i + 1], Color.Transparent), o, size.width), size.width, o)
                }
        }
    }
}

// name to MET value (approximate)
val activities = listOf("Walking" to 3.5, "Running" to 9.8, "Cycling" to 7.5, "Swimming" to 7.0, "Football" to 8.0,
    "Cricket" to 4.8, "Badminton" to 5.5, "Basketball" to 6.5, "Volleyball" to 4.0, "Tennis" to 7.3, "Table tennis" to 4.0,
    "Kabaddi" to 7.0, "Hockey" to 7.8, "Boxing" to 7.8, "Skipping" to 11.0, "Yoga" to 2.5, "Weight training" to 5.0,
    "HIIT" to 8.0, "Push-ups and sit-ups" to 3.8, "Dancing" to 5.0, "Hiking" to 6.0, "Climbing stairs" to 8.8)
val routine = listOf("Morning stretch", "10 minutes of meditation", "Eat fruit", "30 minutes of activity", "No screens before bed", "Sleep on time")

@Composable
fun App(store: Store) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var active by rememberSaveable { mutableIntStateOf(-1) }
    var start by rememberSaveable { mutableLongStateOf(0L) }
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(active) { while (active >= 0) { now = SystemClock.elapsedRealtime(); delay(500) } }
    val c = LocalContext.current
    val pick = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
        if (uri != null) {
            c.contentResolver.openInputStream(uri)?.use { i -> File(c.filesDir, "wall").outputStream().use { i.copyTo(it) } }
            store.add("wall", if (store.get("wall") < 0) 2 else 1)
        }
    }
    val d = day()
    val weight = store.get("weight", 60)
    Box(Modifier.fillMaxSize()) {
        Wallpaper(store)
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            T("KKM Fitness", 30)
            AnimatedContent(tab, Modifier.weight(1f), label = "tab",
                transitionSpec = { (fadeIn() + scaleIn(initialScale = .92f)) togetherWith fadeOut() }) { page ->
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    when (page) {
                        0 -> {
                            val steps = store.get("steps$d")
                            val goal = store.get("goal", 8000)
                            val fill by animateFloatAsState((steps.toFloat() / goal).coerceAtMost(1f), tween(900), label = "ring")
                            Glass(Modifier.fillMaxWidth()) {
                                Box(Modifier.align(Alignment.CenterHorizontally).size(220.dp), Alignment.Center) {
                                    Canvas(Modifier.fillMaxSize().padding(10.dp)) {
                                        val st = Stroke(18.dp.toPx(), cap = StrokeCap.Round)
                                        drawArc(Color.White.copy(.2f), 0f, 360f, false, style = st)
                                        drawArc(Color.White, -90f, 360 * fill, false, style = st)
                                    }
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) { T("$steps", 44); T("of $goal steps") }
                                }
                            }
                            T("Distance: %.2f km (estimate)".format(steps * 0.00072))
                            T("Calories: ${(steps * weight * 0.0005).toInt() + store.get("kcal$d")} kcal burned (estimate)")
                            Glass(Modifier.fillMaxWidth(), { store.add("water$d", 1) }) { T("Water: ${store.get("water$d")} glasses. Tap to add one") }
                            Glass(Modifier.fillMaxWidth()) {
                                T("Last 7 days")
                                (0L..6L).forEach { T("${day(it)}:  ${store.get("steps" + day(it))} steps") }
                            }
                        }
                        1 -> activities.forEachIndexed { i, (name, met) ->
                            val secs = if (active == i) ((now - start) / 1000).coerceAtLeast(0) else 0
                            Glass(Modifier.fillMaxWidth(), {
                                if (active == i) {
                                    store.add("kcal$d", (met * weight * (SystemClock.elapsedRealtime() - start) / 3600000).toInt())
                                    active = -1
                                } else if (active < 0) { start = SystemClock.elapsedRealtime(); now = start; active = i }
                            }) {
                                T(name, 20)
                                T(if (active == i) "%d:%02d. Tap to finish".format(secs / 60, secs % 60) else "Tap to start", 14)
                            }
                        }
                        2 -> routine.forEachIndexed { i, r ->
                            val done = store.get("r$i$d") == 1
                            Glass(Modifier.fillMaxWidth(), { store.set("r$i$d", if (done) 0 else 1) }) { T((if (done) "✅ " else "⬜ ") + r) }
                        }
                        else -> {
                            @Composable fun Stepper(label: String, key: String, def: Int, by: Int, min: Int) {
                                val v = store.get(key, def)
                                Glass(Modifier.fillMaxWidth()) {
                                    T("$label: $v")
                                    Row { TextButton({ store.set(key, maxOf(min, v - by)) }) { T("−", 28) }
                                        TextButton({ store.set(key, v + by) }) { T("+", 28) } }
                                }
                            }
                            Stepper("Step goal", "goal", 8000, 500, 500)
                            Stepper("Weight (kg)", "weight", 60, 1, 20)
                            Stepper("Height (cm)", "height", 165, 1, 80)
                            val h = store.get("height", 165) / 100.0
                            T("BMI: %.1f (adult measure only)".format(weight / (h * h)))
                            Glass(Modifier.fillMaxWidth(), { pick.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) }) { T("Choose your wallpaper") }
                            Glass(Modifier.fillMaxWidth(), {
                                if (store.get("wall") > 0) store.set("wall", -1) else store.set("theme", (store.get("theme") + 1) % themes.size)
                            }) { T("Next animated background") }
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Today", "Sports", "Routine", "You").forEachIndexed { i, n ->
                    Glass(Modifier.weight(1f), { tab = i }) { T(if (tab == i) "● $n" else n, 12) }
                }
            }
        }
    }
}
