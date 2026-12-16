package co.tusome.cbe.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import co.tusome.cbe.i18n.Strings
import co.tusome.cbe.ui.theme.LocalAppLanguage
import co.tusome.cbe.ui.theme.TusomePalette
import co.tusome.cbe.ui.theme.TusomeSpacing
import org.jetbrains.compose.resources.painterResource
import tusomecbe.shared.generated.resources.Res
import tusomecbe.shared.generated.resources.tusome_logo

@Composable
fun TusomeLogo(
    modifier: Modifier = Modifier,
    size: Dp = 72.dp,
    withCardBacking: Boolean = true
) {
    val shape = RoundedCornerShape((size.value * 0.24f).dp)
    if (withCardBacking) {
        Surface(
            modifier = modifier.size(size),
            shape = shape,
            color = Color.White,
            shadowElevation = 4.dp
        ) {
            Image(
                painter = painterResource(Res.drawable.tusome_logo),
                contentDescription = "Tusome CBE logo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().padding(4.dp).clip(shape)
            )
        }
    } else {
        Image(
            painter = painterResource(Res.drawable.tusome_logo),
            contentDescription = "Tusome CBE logo",
            contentScale = ContentScale.Crop,
            modifier = modifier.size(size).clip(shape)
        )
    }
}

@Composable
fun TusomeBrandHeader(
    modifier: Modifier = Modifier,
    logoSize: Dp = 84.dp,
    centered: Boolean = true,
    onDarkBackground: Boolean = false
) {
    val lang = LocalAppLanguage.current
    val taglineColor = if (onDarkBackground) Color(0xFFD6E4FF) else MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = modifier,
        horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start
    ) {
        TusomeLogo(size = logoSize)
        Spacer(Modifier.height(TusomeSpacing.md))
        Text(
            text = Strings.get("app_name", lang),
            style = MaterialTheme.typography.headlineMedium.copy(
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = androidx.compose.ui.unit.TextUnit(1.2f, androidx.compose.ui.unit.TextUnitType.Sp)
            ),
            color = if (onDarkBackground) Color.White else MaterialTheme.colorScheme.primary,
            textAlign = if (centered) TextAlign.Center else TextAlign.Start,
            modifier = Modifier.semantics { heading() }
        )
        Spacer(Modifier.height(TusomeSpacing.xs))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(TusomePalette.WarmOrange)
            )
            Text(
                text = Strings.get("tagline", lang),
                style = MaterialTheme.typography.bodyMedium,
                color = taglineColor,
                textAlign = if (centered) TextAlign.Center else TextAlign.Start
            )
        }
    }
}
