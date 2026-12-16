package com.sharpenfocus.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/** Full-screen block page. Recommitting never opens the blocked thing: it records the win and goes home. */
class BlockActivity : ComponentActivity() {
    private var target by mutableStateOf("")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        target = intent.getStringExtra(EXTRA_TARGET) ?: ""
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) { override fun handleOnBackPressed() = goHome() })
        setContent { SFTheme { BlockScreen(target, Store(this)) { Store(this).recordResisted(); goHome() } } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        target = intent.getStringExtra(EXTRA_TARGET) ?: target
    }

    private fun goHome() {
        startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finish()
    }

    companion object { const val EXTRA_TARGET = "target" }
}

private val glow = Shadow(color = C.neon, blurRadius = 18f)

@Composable
fun BlockScreen(target: String, store: Store, onRecommit: () -> Unit) {
    val quote = remember { randomQuote() }
    var typed by remember { mutableStateOf("") }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(1000); now = System.currentTimeMillis() } }
    val count = countPhrase(typed).coerceAtMost(PHRASE_TIMES)
    val edge = 34.dp

    Box(Modifier.fillMaxSize().background(C.bg)) {
        // FOCUS texture across the whole screen.
        Text(
            "FOCUS ".repeat(400), Modifier.fillMaxSize().clipToBounds().alpha(0.32f),
            style = TextStyle(color = C.neon, fontFamily = Mono, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp, lineHeight = 32.sp, letterSpacing = 3.sp, shadow = glow)
        )
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(Color(0x99040903), Color(0xE6040903), Color(0xE6040903), Color(0x99040903)))))

        // I AM INDISTRACTABLE on all four edges.
        val edgeStyle = TextStyle(color = C.neon, fontWeight = FontWeight.Black, fontSize = 20.sp, letterSpacing = 2.sp, shadow = glow)
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxWidth().height(edge).background(Color(0xF2040903)), Alignment.Center) { Text(PHRASE, style = edgeStyle) }
            Row(Modifier.weight(1f).fillMaxWidth()) {
                Box(Modifier.width(edge).fillMaxHeight().background(Color(0xF2040903)), Alignment.Center) {
                    Text(PHRASE, style = edgeStyle, softWrap = false, modifier = Modifier.requiredWidth(400.dp).rotate(-90f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
                Column(
                    Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).imePadding().padding(horizontal = 14.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("● SHARPENFOCUS", style = monoLabel.copy(color = C.neon))
                        Text(if (target.isNotBlank()) "$target / blocked".uppercase() else "BLOCKED", style = monoLabel)
                    }
                    Text(AFFIRMATION.uppercase(), color = C.peach, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, lineHeight = 25.sp)
                    Text("I AM IN DEEP WORK MODE", color = C.neon, fontFamily = Mono, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, letterSpacing = 2.sp, style = TextStyle(shadow = glow))
                    val status = when {
                        store.sessionActive() -> "${fmtDuration(store.sessionEndsAt - now)} left in your ${if (store.sessionNuclear) "nuclear " else ""}deep work session"
                        store.alwaysOn -> "This is on your always-blocked list."
                        store.scheduleActive() -> "Your focus schedule is running."
                        else -> "Blocked to keep you on track."
                    }
                    Body(status, C.muted)
                    Card {
                        Eyebrow("Recommit")
                        Body("Type $PHRASE $PHRASE_TIMES times to get back to work.")
                        OutlinedTextField(
                            typed, { if (it.length - typed.length <= MAX_TYPED_JUMP) typed = it }, // typing and keyboard suggestions, no pasting Modifier.fillMaxWidth().heightIn(min = 120.dp),
                            placeholder = { Text("$PHRASE\n$PHRASE\n…") }, colors = sfFieldColors()
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("$count / $PHRASE_TIMES", style = monoLabel.copy(color = C.neon), modifier = Modifier.weight(1f))
                            NeonButton("I'm back to work", enabled = count >= PHRASE_TIMES, onClick = onRecommit)
                        }
                    }
                    val n = store.resistedToday
                    if (n > 0) Body("You've pulled yourself back $n time${if (n == 1) "" else "s"} today.", C.neonDim)
                    Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("“${quote.text}”", color = C.text, fontSize = 17.sp, lineHeight = 24.sp, fontStyle = FontStyle.Italic)
                        Text("${quote.author.uppercase()} · ${quote.source}", style = monoLabel)
                    }
                }
                Box(Modifier.width(edge).fillMaxHeight().background(Color(0xF2040903)), Alignment.Center) {
                    Text(PHRASE, style = edgeStyle, softWrap = false, modifier = Modifier.requiredWidth(400.dp).rotate(90f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
            }
            Box(Modifier.fillMaxWidth().height(edge).background(Color(0xF2040903)), Alignment.Center) { Text(PHRASE, style = edgeStyle) }
        }
    }
}
