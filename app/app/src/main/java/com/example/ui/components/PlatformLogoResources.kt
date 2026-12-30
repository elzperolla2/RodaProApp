package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.network.PlatformLogoCache
import com.example.data.local.RidePlatform
import com.example.domain.rides.PlatformCatalog
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.CardNavyElevated
import com.example.ui.theme.TextPrimary

/**
 * Mapeamento único dos logos oficiais extraídos do Google Play para cada
 * plataforma suportada pelo RodaNorte. Se o painel enviar uma logo customizada
 * em [PlatformLogoCache], ela tem prioridade.
 */
object PlatformLogoResources {

    private val bitmapCache = mutableMapOf<Int, Bitmap>()

    @DrawableRes
    fun drawableResFor(
        platform: RidePlatform? = null,
        platformName: String? = null,
        packageName: String? = null
    ): Int? {
        val resolved = platform ?: PlatformCatalog.inferPlatform(null, packageName, platformName)
        val combined = listOfNotNull(platformName, packageName)
            .joinToString(" ")
            .lowercase()
        return when {
            combined.contains("lalamove") -> R.drawable.logo_lalamove
            combined.contains("lamover") -> R.drawable.logo_lamover
            resolved == RidePlatform.UBER -> R.drawable.logo_uber
            resolved == RidePlatform.NINE_NINE -> R.drawable.logo_99
            resolved == RidePlatform.INDRIVE -> R.drawable.logo_indrive
            resolved == RidePlatform.LAMOVE -> R.drawable.logo_lamover
            resolved == RidePlatform.RAPIDOC -> R.drawable.logo_rapido_car
            resolved == RidePlatform.URBAN66 -> R.drawable.logo_urban66
            resolved == RidePlatform.URBANO -> R.drawable.logo_urbano_norte
            resolved == RidePlatform.WAZE -> R.drawable.logo_waze
            else -> null
        }
    }

    fun resolveBitmap(
        context: Context,
        platformName: String? = null,
        packageName: String? = null,
        platform: RidePlatform? = null
    ): Bitmap? {
        PlatformLogoCache.bitmapFor(packageName)?.let { return it }
        val resId = drawableResFor(platform, platformName, packageName) ?: return null
        synchronized(bitmapCache) {
            bitmapCache[resId]?.let { return it }
            val decoded = runCatching {
                BitmapFactory.decodeResource(context.resources, resId)
            }.getOrNull() ?: return null
            bitmapCache[resId] = decoded
            return decoded
        }
    }

    fun warmUpAll(context: Context) {
        val ids = listOf(
            R.drawable.logo_uber,
            R.drawable.logo_99,
            R.drawable.logo_indrive,
            R.drawable.logo_lamover,
            R.drawable.logo_lalamove,
            R.drawable.logo_rapido_car,
            R.drawable.logo_urban66,
            R.drawable.logo_urbano_norte,
            R.drawable.logo_waze
        )
        synchronized(bitmapCache) {
            ids.forEach { resId ->
                if (bitmapCache[resId] == null) {
                    runCatching { BitmapFactory.decodeResource(context.resources, resId) }
                        .getOrNull()
                        ?.let { bitmapCache[resId] = it }
                }
            }
        }
    }

    fun displayBrandColor(platform: RidePlatform): Color = when (platform) {
        RidePlatform.URBANO -> Color(0xFF10B981)
        RidePlatform.RAPIDOC -> Color(0xFFEF4444)
        RidePlatform.URBAN66 -> Color(0xFFF5C400)
        RidePlatform.NINE_NINE -> Color(0xFFFACC15)
        RidePlatform.UBER -> Color(0xFF1E293B)
        RidePlatform.INDRIVE -> Color(0xFF84CC16)
        RidePlatform.LAMOVE -> Color(0xFFF97316)
        RidePlatform.WAZE -> Color(0xFF38BDF8)
        RidePlatform.PARTICULAR -> Color(0xFF22D3EE)
        RidePlatform.OUTRA -> Color(0xFF64748B)
    }

    fun shortLabel(platform: RidePlatform): String = when (platform) {
        RidePlatform.URBANO -> "UN"
        RidePlatform.RAPIDOC -> "RC"
        RidePlatform.URBAN66 -> "66"
        RidePlatform.NINE_NINE -> "99"
        RidePlatform.UBER -> "UB"
        RidePlatform.INDRIVE -> "iD"
        RidePlatform.LAMOVE -> "LM"
        RidePlatform.WAZE -> "WZ"
        RidePlatform.PARTICULAR -> "PT"
        RidePlatform.OUTRA -> "AP"
    }
}

@Composable
fun PlatformLogoAvatar(
    platform: RidePlatform? = null,
    platformName: String? = null,
    packageName: String? = null,
    size: Dp = 42.dp,
    modifier: Modifier = Modifier,
    borderColor: Color = BorderNavy
) {
    val resolvedPlatform = remember(platform, platformName, packageName) {
        platform ?: PlatformCatalog.inferPlatform(null, packageName, platformName)
    }
    val remoteBitmap = remember(packageName) {
        PlatformLogoCache.bitmapFor(packageName)
    }
    val resId = remember(resolvedPlatform, platformName, packageName) {
        PlatformLogoResources.drawableResFor(resolvedPlatform, platformName, packageName)
    }
    val label = remember(platformName, resolvedPlatform) {
        platformName?.takeIf { it.isNotBlank() } ?: resolvedPlatform.displayName
    }

    Surface(
        modifier = modifier.size(size),
        shape = CircleShape,
        color = CardNavyElevated,
        border = BorderStroke(1.dp, borderColor.copy(alpha = 0.7f))
    ) {
        when {
            remoteBitmap != null -> {
                Image(
                    bitmap = remoteBitmap.asImageBitmap(),
                    contentDescription = "Logo $label",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().clip(CircleShape)
                )
            }
            resId != null -> {
                Image(
                    painter = painterResource(id = resId),
                    contentDescription = "Logo $label",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().clip(CircleShape)
                )
            }
            else -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(PlatformLogoResources.displayBrandColor(resolvedPlatform).copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = PlatformLogoResources.shortLabel(resolvedPlatform),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = (size.value * 0.34f).sp
                        ),
                        color = TextPrimary
                    )
                }
            }
        }
    }
}
