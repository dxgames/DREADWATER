package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.assets.AssetSpriteManager
import com.example.ui.theme.DreadColors

@Composable
fun DreadMenuButton(
    text: String,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    backgroundColor: Color = DreadColors.SlateDark,
    borderColor: Color = DreadColors.Gold,
    textColor: Color = DreadColors.Gold,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(2.dp),
        border = BorderStroke(2.dp, borderColor),
        colors = ButtonDefaults.buttonColors(
            containerColor = backgroundColor,
            contentColor = textColor,
            disabledContainerColor = backgroundColor.copy(alpha = 0.55f),
            disabledContentColor = textColor.copy(alpha = 0.55f)
        ),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        modifier = modifier
            .defaultMinSize(minWidth = 240.dp, minHeight = 52.dp)
            .shadow(4.dp, RoundedCornerShape(2.dp))
            .testTag(testTag)
    ) {
        Text(
            text = text.uppercase(),
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            ),
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun DreadUiButton(
    text: String,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = DreadColors.Orange,
    borderColor: Color = Color.White,
    textColor: Color = Color.White,
    enabled: Boolean = true,
    fontSize: TextUnit = 15.sp
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(5.dp),
        border = BorderStroke(2.dp, borderColor),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = textColor,
            disabledContainerColor = containerColor.copy(alpha = 0.45f),
            disabledContentColor = textColor.copy(alpha = 0.55f)
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .testTag(testTag)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.Bold,
                fontSize = fontSize
            ),
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun PortOptionRow(
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    backgroundColor: Color = DreadColors.SlateMid,
    borderColor: Color = Color(0xFF7F8C8D),
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(backgroundColor)
            .border(1.5.dp, borderColor, RoundedCornerShape(5.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp)
            .alpha(if (enabled) 1f else 0.65f)
            .testTag(testTag),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

@Composable
fun UiAssetIcon(
    sprites: AssetSpriteManager,
    spriteKey: String,
    assetPathFallback: String? = null,
    fallbackEmoji: String = "",
    contentDescription: String,
    size: Dp = 18.dp,
    modifier: Modifier = Modifier
) {
    val preloaded = sprites.get(spriteKey)?.bitmap
    val fallbackBmp = remember(spriteKey, assetPathFallback, preloaded) {
        if (preloaded == null && assetPathFallback != null) {
            sprites.loadSingleSync(assetPathFallback)
        } else null
    }
    val bmp = preloaded ?: fallbackBmp
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = contentDescription,
            filterQuality = FilterQuality.None,
            contentScale = ContentScale.Fit,
            modifier = modifier.size(size)
        )
    } else if (fallbackEmoji.isNotEmpty()) {
        Box(
            modifier = modifier.size(size),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = fallbackEmoji,
                fontSize = (size.value * 0.8f).sp
            )
        }
    }
}
