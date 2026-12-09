package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.assets.AssetSpriteManager
import com.example.model.GameConstants
import com.example.model.HudSnapshot
import com.example.model.MenuOverlay
import com.example.ui.components.DreadMenuButton
import com.example.ui.components.DreadUiButton
import com.example.ui.theme.DreadColors
import kotlin.math.roundToInt

@Composable
fun MainMenuScreen(
    hud: HudSnapshot,
    sprites: AssetSpriteManager,
    onPlay: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHowTo: () -> Unit,
    onOpenAbout: () -> Unit
) {
    val titleBmp = remember(sprites) {
        sprites.get("title")?.bitmap ?: sprites.loadSingleSync("images/UI/Titulo.png")
    }
    val infinite = rememberInfiniteTransition(label = "titleFloat")
    val floatY by infinite.animateFloat(
        initialValue = 0f,
        targetValue = -10f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "floatY"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.6f))
            .safeDrawingPadding()
    ) {
        if (hud.menuOverlay == MenuOverlay.NONE) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                if (titleBmp != null) {
                    Image(
                        bitmap = titleBmp,
                        contentDescription = "DREADWATER",
                        filterQuality = FilterQuality.None,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .widthIn(max = 520.dp)
                            .fillMaxWidth(0.85f)
                            .offset(y = floatY.dp)
                    )
                } else {
                    Text(
                        text = "DREADWATER",
                        style = MaterialTheme.typography.displayLarge.copy(
                            color = DreadColors.Gold,
                            fontSize = 42.sp,
                            shadow = Shadow(Color.Black, Offset(3f, 3f), 0f)
                        ),
                        modifier = Modifier.offset(y = floatY.dp)
                    )
                }
                Spacer(Modifier.height(16.dp))
                DreadMenuButton(
                    text = "JUGAR",
                    testTag = "menu_play_button",
                    backgroundColor = DreadColors.EmeraldBtn,
                    borderColor = DreadColors.Emerald,
                    textColor = Color.White,
                    onClick = onPlay,
                    modifier = Modifier.widthIn(max = 270.dp)
                )
                Spacer(Modifier.height(12.dp))
                DreadMenuButton(
                    text = "AJUSTES",
                    testTag = "menu_settings_button",
                    onClick = onOpenSettings
                )
                Spacer(Modifier.height(10.dp))
                DreadMenuButton(
                    text = "CÓMO JUGAR",
                    testTag = "menu_howto_button",
                    onClick = onOpenHowTo
                )
                Spacer(Modifier.height(10.dp))
                DreadMenuButton(
                    text = "ACERCA DE",
                    testTag = "menu_about_button",
                    onClick = onOpenAbout
                )
            }
        }
    }
}

@Composable
fun MainMenuRouter(
    hud: HudSnapshot,
    sprites: AssetSpriteManager,
    onPlay: () -> Unit,
    onOpenOverlay: (MenuOverlay) -> Unit,
    onToggleSetting: (String) -> Unit,
    onActivateDev: (String) -> Unit,
    onResetSave: () -> Unit
) {
    when (hud.menuOverlay) {
        MenuOverlay.NONE -> MainMenuScreen(
            hud = hud,
            sprites = sprites,
            onPlay = onPlay,
            onOpenSettings = { onOpenOverlay(MenuOverlay.SETTINGS) },
            onOpenHowTo = { onOpenOverlay(MenuOverlay.HOWTO) },
            onOpenAbout = { onOpenOverlay(MenuOverlay.ABOUT) }
        )
        MenuOverlay.SETTINGS -> SettingsMenuScreen(
            hud = hud,
            onToggleSetting = onToggleSetting,
            onActivateDev = onActivateDev,
            onResetSave = onResetSave,
            onBack = { onOpenOverlay(MenuOverlay.NONE) }
        )
        MenuOverlay.HOWTO -> HowToPlayScreen(
            onBack = { onOpenOverlay(MenuOverlay.NONE) }
        )
        MenuOverlay.ABOUT -> AboutMenuScreen(
            onBack = { onOpenOverlay(MenuOverlay.NONE) }
        )
    }
}

@Composable
fun SettingsMenuScreen(
    hud: HudSnapshot,
    onToggleSetting: (String) -> Unit,
    onActivateDev: (String) -> Unit,
    onResetSave: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    var devCode by remember { mutableStateOf("") }
    var resetArmed by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.65f))
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 360.dp)
                .fillMaxWidth(0.92f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "AJUSTES",
                style = MaterialTheme.typography.headlineMedium.copy(
                    color = DreadColors.Gold,
                    shadow = Shadow(Color.Black, Offset(2f, 2f), 0f)
                )
            )
            Spacer(Modifier.height(14.dp))

            SettingToggleButton("MÚSICA", hud.settings.music, "setting_music_btn") { onToggleSetting("music") }
            Spacer(Modifier.height(8.dp))
            SettingToggleButton("AMBIENTE", hud.settings.ambient, "setting_ambient_btn") { onToggleSetting("ambient") }
            Spacer(Modifier.height(8.dp))
            SettingToggleButton("SONIDO", hud.settings.sound, "setting_sound_btn") { onToggleSetting("sound") }
            Spacer(Modifier.height(8.dp))
            SettingToggleButton("VIBRACIÓN", hud.settings.vibrate, "setting_vibrate_btn") { onToggleSetting("vibrate") }

            Spacer(Modifier.height(14.dp))
            Text(
                text = "MODO DESARROLLADOR",
                color = DreadColors.SilverText,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = devCode,
                onValueChange = { devCode = it.uppercase() },
                placeholder = {
                    Text(
                        "Código...",
                        color = Color(0xFF7F8C8D),
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { onActivateDev(devCode) }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = DreadColors.SlateDeep,
                    unfocusedContainerColor = DreadColors.SlateDeep,
                    focusedBorderColor = DreadColors.Gold,
                    unfocusedBorderColor = Color(0xFF7F8C8D),
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dev_code_input")
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { onActivateDev(devCode) },
                shape = RoundedCornerShape(3.dp),
                border = BorderStroke(2.dp, DreadColors.PurpleLight),
                colors = ButtonDefaults.buttonColors(
                    containerColor = DreadColors.PurpleBtn,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("dev_activate_button")
            ) {
                Text("ACTIVAR", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
            if (hud.devStatus.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = hud.devStatus,
                    color = if (hud.devStatusOk) DreadColors.Gold else DreadColors.Crimson,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(Modifier.height(14.dp))
            DreadMenuButton(
                text = if (resetArmed) "¿SEGURO? TOCAR OTRA VEZ" else "BORRAR PARTIDA",
                testTag = "reset_save_button",
                backgroundColor = if (resetArmed) DreadColors.CrimsonDark else DreadColors.SlateDark,
                borderColor = DreadColors.Crimson,
                textColor = if (resetArmed) Color.White else DreadColors.Crimson,
                onClick = {
                    if (!resetArmed) {
                        resetArmed = true
                    } else {
                        resetArmed = false
                        onResetSave()
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            DreadMenuButton(
                text = "VOLVER",
                testTag = "settings_back_button",
                onClick = onBack,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun SettingToggleButton(
    label: String,
    enabled: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    DreadMenuButton(
        text = "$label: ${if (enabled) "SÍ" else "NO"}",
        testTag = testTag,
        backgroundColor = if (enabled) DreadColors.SlateDark else Color(0xFF1F2A36),
        borderColor = if (enabled) DreadColors.Gold else Color(0xFF7F8C8D),
        textColor = if (enabled) DreadColors.Gold else DreadColors.SilverText,
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
fun HowToPlayScreen(onBack: () -> Unit) {
    BackHandler { onBack() }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth(0.92f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "CÓMO JUGAR",
                style = MaterialTheme.typography.headlineMedium.copy(
                    color = DreadColors.Gold,
                    shadow = Shadow(Color.Black, Offset(2f, 2f), 0f)
                )
            )
            Spacer(Modifier.height(12.dp))
            val lines = listOf(
                "⚓ Ancla / Velas: Toca el botón azul para zarpar o detenerte." to "⚓",
                "⬅️ ➡️ Timón: Gira a babor o estribor." to "⬅️",
                "🔫 Cañones: Dispara en combate por babor, estribor, proa o popa (mejoras en astillero)." to "🔫",
                "💣 Escaramuzas en altamar: ¡Los enemigos te atacan sin detener el mar!" to "💣",
                "🧰 Kits de reparación: Úsalos arriba a la izquierda en emergencias." to "🧰",
                "🗺️ Minimapa (arriba derecha): Tócalo para abrir el mapa completo y marcar un destino." to "🗺️",
                "⚓ Puertos: Amarra para acceder a la Taberna, Misiones, Astillero y Estilos de barco." to "⚓",
                "🎲 En la taberna puedes jugar al Dado Mentiroso y a La Quilla Baja para ganar oro, ron y rumores." to "🎲"
            )
            lines.forEach { (txt, _) ->
                Text(
                    text = txt,
                    color = Color.White,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            }
            Spacer(Modifier.height(14.dp))
            DreadUiButton(
                text = "VOLVER",
                testTag = "howto_back_button",
                containerColor = DreadColors.Orange,
                onClick = onBack
            )
        }
    }
}

@Composable
fun AboutMenuScreen(onBack: () -> Unit) {
    BackHandler { onBack() }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 440.dp)
                .fillMaxWidth(0.9f)
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "ACERCA DE",
                style = MaterialTheme.typography.headlineMedium.copy(
                    color = DreadColors.Gold,
                    shadow = Shadow(Color.Black, Offset(2f, 2f), 0f)
                )
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = "Creado por DX GAMES\n\nVersión ${GameConstants.VERSION}\n\nNavega aguas traicioneras, caza tesoros ocultos y enfréntate al legendario Barco Fantasma.",
                color = Color.White,
                fontSize = 16.sp,
                lineHeight = 24.sp,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(20.dp))
            DreadMenuButton(
                text = "VOLVER",
                testTag = "about_back_button",
                onClick = onBack
            )
        }
    }
}

@Composable
fun LoadingScreen(hud: HudSnapshot) {
    val pct = (hud.loadingProgress.coerceIn(0f, 1f) * 100f).roundToInt()
    val infinite = rememberInfiniteTransition(label = "ldStripe")
    val stripeShift by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 36f,
        animationSpec = infiniteRepeatable(tween(800, easing = LinearEasing)),
        label = "stripe"
    )
    val shipBob by infinite.animateFloat(
        initialValue = -2f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "shipBob"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(DreadColors.LoadSeaTop, DreadColors.LoadSeaBg)))
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth(0.86f)
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "DREADWATER",
                style = MaterialTheme.typography.displayLarge.copy(
                    color = DreadColors.Gold,
                    letterSpacing = 3.sp,
                    shadow = Shadow(Color.Black, Offset(3f, 3f), 0f)
                )
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "ZARPAN VELAS...",
                color = Color(0xFFA9CCE3),
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(18.dp))

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0x88000000))
                    .border(2.dp, Color(0xFF5DADE2), RoundedCornerShape(14.dp))
                    .testTag("loading_progress_bar")
            ) {
                val trackW = maxWidth
                val fillFrac = hud.loadingProgress.coerceIn(0f, 1f)
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val fillW = size.width * fillFrac
                    if (fillW > 0f) {
                        drawRect(
                            color = Color(0xFF2980B9),
                            size = androidx.compose.ui.geometry.Size(fillW, size.height)
                        )
                        var x = -size.height + stripeShift
                        while (x < fillW + size.height) {
                            drawLine(
                                color = Color(0x44FFFFFF),
                                start = Offset(x, size.height),
                                end = Offset(x + size.height, 0f),
                                strokeWidth = 10f
                            )
                            x += 24f
                        }
                    }
                }
                val shipOffset = (trackW - 28.dp) * fillFrac
                Text(
                    text = "⛵",
                    fontSize = 20.sp,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .offset(x = shipOffset, y = shipBob.dp)
                )
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = "$pct%",
                color = DreadColors.Gold,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = hud.loadingTip,
                color = Color(0xFFD5E8F7),
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}
