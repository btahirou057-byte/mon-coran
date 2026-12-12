package com.moncoran.app

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.coroutines.resume
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine

// Mode mémorisation (hifz) : répétition de versets, pause pour réciter,
// texte masqué pour s'auto-tester et suivi des versets mémorisés.

private const val HIFZ_PREFS = "hifz"
private const val HIFZ_KEY = "done"

private fun hifzKey(surah: Int, ayah: Int) = "$surah:$ayah"

private enum class HideMode { SHOW, FIRST_WORD, HIDDEN }

/** Joue un verset une fois et attend la fin. Renvoie sa durée en ms, ou -1 en cas d'erreur. */
private suspend fun playOnce(context: Context, url: String): Int {
    val file = fetchAudio(context, url) ?: return -1
    return suspendCancellableCoroutine { cont ->
        val mp = MediaPlayer()
        var released = false
        fun release() {
            if (!released) {
                released = true
                try {
                    mp.release()
                } catch (_: Exception) {
                }
            }
        }
        fun finish(result: Int) {
            release()
            if (cont.isActive) cont.resume(result)
        }
        cont.invokeOnCancellation { release() }
        try {
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            mp.setDataSource(file.absolutePath)
            mp.setOnCompletionListener { finish(it.duration) }
            mp.setOnErrorListener { _, _, _ ->
                file.delete()
                finish(-1)
                true
            }
            mp.prepare()
            mp.start()
        } catch (_: Exception) {
            finish(-1)
        }
    }
}

@Composable
fun HifzScreen(surahs: List<SurahData>, onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(HIFZ_PREFS, Context.MODE_PRIVATE) }
    var done by remember {
        mutableStateOf(prefs.getStringSet(HIFZ_KEY, emptySet())?.toSet() ?: emptySet())
    }
    fun toggleDone(key: String) {
        val updated = done.toMutableSet()
        if (!updated.add(key)) updated.remove(key)
        done = updated
        prefs.edit().putStringSet(HIFZ_KEY, updated).apply()
    }

    var selected by remember { mutableStateOf<SurahData?>(null) }
    val current = selected
    if (current == null) {
        HifzSurahList(surahs, done, onBack) { selected = it }
    } else {
        key(current.number) {
            HifzSession(
                surah = current,
                done = done,
                onToggleDone = { toggleDone(it) },
                onBack = { selected = null }
            )
        }
    }
}

@Composable
private fun HifzTopBar(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextButton(onClick = onBack) {
            Text(tr("‹ Retour", "‹ Back", "‹ 返回", "‹ رجوع"), color = Green)
        }
        Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Green)
    }
}

@Composable
private fun HifzSurahList(
    surahs: List<SurahData>,
    done: Set<String>,
    onBack: () -> Unit,
    onSelect: (SurahData) -> Unit
) {
    val total = surahs.sumOf { it.ayahs.size }
    val learned = surahs.sumOf { s -> s.ayahs.count { hifzKey(s.number, it.number) in done } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            HifzTopBar(tr("Mémoriser (Hifz)", "Memorize (Hifz)", "背诵（Hifz）", "الحفظ"), onBack)
        }
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Green),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(18.dp)
                ) {
                    Text(
                        tr("Ma progression", "My progress", "我的进度", "تقدّمي"),
                        color = Gold,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        tr(
                            "$learned / $total versets mémorisés",
                            "$learned / $total verses memorized",
                            "已背诵 $learned / $total 节",
                            "تم حفظ $learned / $total آية"
                        ),
                        color = Color.White
                    )
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { if (total > 0) learned / total.toFloat() else 0f },
                        modifier = Modifier.fillMaxWidth(),
                        color = Gold,
                        trackColor = Color.White.copy(alpha = 0.3f)
                    )
                }
            }
        }
        item {
            Text(
                tr(
                    "Choisis une sourate, une plage de versets, et répète-les jusqu'à les connaître par cœur.",
                    "Pick a surah and a range of verses, then repeat them until you know them by heart.",
                    "选择一章和经文范围，反复诵读直到熟记于心。",
                    "اختر سورة ومجموعة من الآيات، وكرّرها حتى تحفظها عن ظهر قلب."
                ),
                color = TextSecondary,
                fontSize = 14.sp
            )
        }
        items(surahs) { surah ->
            val count = surah.ayahs.count { hifzKey(surah.number, it.number) in done }
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelect(surah) },
                colors = CardDefaults.cardColors(containerColor = CardBg),
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            tr(
                                "Sourate ${surah.number}",
                                "Surah ${surah.number}",
                                "第 ${surah.number} 章",
                                "سورة ${surah.number}"
                            ),
                            color = Green,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            (if (count == surah.ayahs.size) "✅ " else "") + tr(
                                "$count / ${surah.ayahs.size} mémorisés",
                                "$count / ${surah.ayahs.size} memorized",
                                "已背 $count / ${surah.ayahs.size}",
                                "محفوظ $count / ${surah.ayahs.size}"
                            ),
                            color = TextSecondary,
                            fontSize = 13.sp
                        )
                    }
                    Text(surah.name, color = Green, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun RangeStepper(label: String, value: Int, min: Int, max: Int, onChange: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, modifier = Modifier.weight(1f), color = TextPrimary)
        listOf(-10 to "«", -1 to "‹").forEach { (step, sym) ->
            TextButton(
                onClick = { onChange((value + step).coerceIn(min, max)) },
                enabled = value > min,
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier.size(40.dp)
            ) { Text(sym, fontSize = 22.sp, color = if (value > min) Green else Color.Gray) }
        }
        Text(
            "$value",
            modifier = Modifier.width(44.dp),
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            color = TextPrimary
        )
        listOf(1 to "›", 10 to "»").forEach { (step, sym) ->
            TextButton(
                onClick = { onChange((value + step).coerceIn(min, max)) },
                enabled = value < max,
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier.size(40.dp)
            ) { Text(sym, fontSize = 22.sp, color = if (value < max) Green else Color.Gray) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> ChoiceRow(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit
) {
    Text(title, color = TextPrimary, modifier = Modifier.padding(top = 8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { (value, label) ->
            FilterChip(
                selected = value == selected,
                onClick = { onSelect(value) },
                label = { Text(label) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = Green,
                    selectedLabelColor = Color.White
                )
            )
        }
    }
}

@Composable
private fun HifzSession(
    surah: SurahData,
    done: Set<String>,
    onToggleDone: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val size = surah.ayahs.size

    var from by remember { mutableIntStateOf(1) }
    var to by remember { mutableIntStateOf(minOf(size, 5)) }
    var ayahReps by remember { mutableIntStateOf(3) }
    var rangeReps by remember { mutableIntStateOf(1) } // 0 = en boucle
    var reciteGap by remember { mutableStateOf(false) }
    var hideMode by remember { mutableStateOf(HideMode.SHOW) }
    var revealed by remember { mutableStateOf(setOf<Int>()) }

    var job by remember { mutableStateOf<Job?>(null) }
    var playing by remember { mutableStateOf(false) }
    var currentAyah by remember { mutableIntStateOf(-1) }
    var status by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    fun stop() {
        job?.cancel()
        job = null
        playing = false
        currentAyah = -1
        status = ""
    }

    fun start() {
        stop()
        error = null
        val first = from
        val last = to
        val perAyah = ayahReps
        val rounds = rangeReps
        val gap = reciteGap
        val reciter = reciters[selectedReciterIndex]
        val base = "https://cdn.islamic.network/quran/audio/${reciter.kbps}/${reciter.id}/"
        fun url(n: Int) = base + "${surah.ayahs[n - 1].globalNumber}.mp3"

        playing = true
        // Télécharge la plage à l'avance pour une lecture fluide (et hors ligne ensuite)
        scope.launch { for (n in first..last) fetchAudio(context, url(n)) }
        job = scope.launch {
            var round = 1
            while (rounds == 0 || round <= rounds) {
                for (n in first..last) {
                    currentAyah = n
                    for (k in 1..perAyah) {
                        val roundText = if (rounds == 1) "" else " · " + tr(
                            "série $round", "round $round", "第 $round 轮", "الجولة $round"
                        ) + (if (rounds > 1) "/$rounds" else "")
                        status = tr(
                            "Verset $n · écoute $k/$perAyah",
                            "Verse $n · listen $k/$perAyah",
                            "第 $n 节 · 第 $k/$perAyah 遍",
                            "الآية $n · الاستماع $k/$perAyah"
                        ) + roundText
                        val duration = playOnce(context, url(n))
                        if (duration < 0) {
                            error = tr(
                                "Audio indisponible. Vérifie ta connexion.",
                                "Audio unavailable. Check your connection.",
                                "音频不可用。请检查网络连接。",
                                "الصوت غير متاح. تحقق من الاتصال."
                            )
                            playing = false
                            currentAyah = -1
                            status = ""
                            return@launch
                        }
                        if (gap) {
                            status = tr(
                                "🗣 À toi : récite le verset $n",
                                "🗣 Your turn: recite verse $n",
                                "🗣 轮到你：背诵第 $n 节",
                                "🗣 دورك: اقرأ الآية $n"
                            ) + roundText
                            delay(duration.coerceIn(1500, 30000).toLong())
                        } else {
                            delay(400)
                        }
                    }
                }
                round++
            }
            playing = false
            currentAyah = -1
            status = tr("Session terminée ✓", "Session complete ✓", "本次练习完成 ✓", "انتهت الجلسة ✓")
        }
    }

    DisposableEffect(Unit) {
        onDispose { job?.cancel() }
    }

    val learnedHere = surah.ayahs.count { hifzKey(surah.number, it.number) in done }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            HifzTopBar(surah.name, onBack = { stop(); onBack() })
            Text(
                tr(
                    "Mémorisés : $learnedHere / $size versets",
                    "Memorized: $learnedHere / $size verses",
                    "已背诵：$learnedHere / $size 节",
                    "المحفوظ: $learnedHere / $size آية"
                ),
                color = TextSecondary
            )
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = CardBg),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(14.dp)
                ) {
                    RangeStepper(
                        tr("Du verset", "From verse", "起始节", "من الآية"),
                        from, 1, to
                    ) { stop(); from = it }
                    RangeStepper(
                        tr("Au verset", "To verse", "结束节", "إلى الآية"),
                        to, from, size
                    ) { stop(); to = it }

                    ChoiceRow(
                        tr("Écouter chaque verset", "Play each verse", "每节播放", "تكرار كل آية"),
                        listOf(1 to "1×", 3 to "3×", 5 to "5×", 10 to "10×"),
                        ayahReps
                    ) { stop(); ayahReps = it }

                    ChoiceRow(
                        tr("Répéter la série", "Repeat the range", "重复整段", "تكرار المقطع"),
                        listOf(1 to "1×", 3 to "3×", 5 to "5×", 0 to "∞"),
                        rangeReps
                    ) { stop(); rangeReps = it }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            tr(
                                "Pause pour réciter après chaque écoute",
                                "Pause to recite after each listen",
                                "每遍后暂停让我背诵",
                                "توقف للتلاوة بعد كل استماع"
                            ),
                            modifier = Modifier.weight(1f),
                            color = TextPrimary
                        )
                        Switch(
                            checked = reciteGap,
                            onCheckedChange = { stop(); reciteGap = it },
                            colors = SwitchDefaults.colors(checkedTrackColor = Green)
                        )
                    }

                    ChoiceRow(
                        tr("Texte des versets", "Verse text", "经文显示", "نص الآيات"),
                        listOf(
                            HideMode.SHOW to tr("Visible", "Visible", "显示", "ظاهر"),
                            HideMode.FIRST_WORD to tr("1er mot", "1st word", "首词", "أول كلمة"),
                            HideMode.HIDDEN to tr("Caché", "Hidden", "隐藏", "مخفي")
                        ),
                        hideMode
                    ) {
                        hideMode = it
                        revealed = emptySet()
                    }

                    Text(
                        "🎙 " + reciters[selectedReciterIndex].label + " ▾",
                        color = Green,
                        modifier = Modifier
                            .padding(top = 10.dp)
                            .clickable {
                                stop()
                                selectedReciterIndex = (selectedReciterIndex + 1) % reciters.size
                            }
                            .padding(vertical = 4.dp)
                    )
                }
            }
        }

        item {
            Button(
                onClick = { if (playing) stop() else start() },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Green)
            ) {
                Text(
                    if (playing) tr("⏹ Arrêter", "⏹ Stop", "⏹ 停止", "⏹ إيقاف")
                    else tr(
                        "▶ Commencer la mémorisation",
                        "▶ Start memorizing",
                        "▶ 开始背诵",
                        "▶ ابدأ الحفظ"
                    ),
                    color = Color.White,
                    fontSize = 16.sp
                )
            }
            if (status.isNotEmpty()) {
                Text(
                    status,
                    color = Green,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
            error?.let { Text(it, color = Color.Red, modifier = Modifier.padding(top = 6.dp)) }
        }

        items((from..to).toList()) { n ->
            val ayah = surah.ayahs[n - 1]
            val key = hifzKey(surah.number, n)
            val isDone = key in done
            val visible = hideMode == HideMode.SHOW || n in revealed
            val shown = when {
                visible -> ayah.text
                hideMode == HideMode.FIRST_WORD -> ayah.text.substringBefore(' ') + " …"
                else -> "• • •"
            }
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (n == currentAyah) Green.copy(alpha = 0.18f) else CardBg
                ),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(12.dp)
                ) {
                    Text(
                        tr("Verset $n", "Verse $n", "第 $n 节", "الآية $n"),
                        color = Green,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        shown,
                        style = TextStyle(textDirection = TextDirection.Rtl),
                        fontSize = 26.sp,
                        lineHeight = 46.sp,
                        textAlign = TextAlign.Center,
                        color = TextPrimary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = hideMode != HideMode.SHOW) {
                                revealed = if (n in revealed) revealed - n else revealed + n
                            }
                            .padding(vertical = 8.dp)
                    )
                    if (hideMode != HideMode.SHOW) {
                        Text(
                            if (visible) tr("Touche pour cacher", "Tap to hide", "点击隐藏", "اضغط للإخفاء")
                            else tr("Récite, puis touche pour vérifier", "Recite, then tap to check", "先背诵，再点击核对", "اقرأ ثم اضغط للتحقق"),
                            color = TextSecondary,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = isDone,
                            onCheckedChange = { onToggleDone(key) },
                            colors = CheckboxDefaults.colors(checkedColor = Green)
                        )
                        Text(
                            tr("Je le connais par cœur", "I know it by heart", "我已背熟", "أحفظها"),
                            color = TextPrimary,
                            modifier = Modifier.clickable { onToggleDone(key) }
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}
