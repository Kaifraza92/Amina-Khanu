package `in`.alzuhraacademy.portal.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import `in`.alzuhraacademy.portal.ui.theme.Cyan400
import `in`.alzuhraacademy.portal.ui.theme.Emerald500
import `in`.alzuhraacademy.portal.ui.theme.LocalAlZuhraColors
import `in`.alzuhraacademy.portal.ui.theme.Teal400

/**
 * Branded Al Zuhra Academy circular group icon used across Learning Circles list,
 * Chat Thread header, and Circle Info header.
 *
 * Automatically pairs the white calligraphy logo on dark sanctuary surfaces and the
 * black calligraphy logo on crisp light surfaces, with an optional emerald story ring
 * and live online-presence dot.
 */
@Composable
fun CircleGroupLogoAvatar(
    size: Dp = 48.dp,
    hasActiveStory: Boolean = false,
    showOnlineDot: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = LocalAlZuhraColors.current
    val storyBrush = Brush.linearGradient(listOf(Emerald500, Teal400, Cyan400))
    val logoPadding = (size * 0.17f).coerceAtLeast(5.dp)

    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(colors.surfaceCard)
                .then(
                    if (hasActiveStory) {
                        Modifier.border(2.2.dp, storyBrush, CircleShape)
                    } else {
                        Modifier.border(1.4.dp, colors.border, CircleShape)
                    }
                )
                .padding(logoPadding),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(
                    if (colors.isDark) R.drawable.logo_al_zuhra_dark else R.drawable.logo_al_zuhra_light
                ),
                contentDescription = stringResource(R.string.cd_group_logo),
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        }

        if (showOnlineDot) {
            val dotSize = (size * 0.25f).coerceIn(10.dp, 13.dp)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(dotSize)
                    .clip(CircleShape)
                    .background(Emerald500)
                    .border(2.dp, colors.surface, CircleShape)
            )
        }
    }
}
