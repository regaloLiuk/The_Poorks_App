package com.rankly.app.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rankly.app.R
import com.rankly.app.data.local.ImageCodec
import com.rankly.app.ui.theme.PoorksBrushes
import com.rankly.app.ui.theme.PoorksColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Decodifica asincrona (fuori dal main thread) di un avatar o di un logo.
 * Supporta i data URI salvati su Supabase e i vecchi URI locali; restituisce null finché
 * l'immagine non è pronta o se non è più leggibile.
 */
@Composable
fun rememberImageBitmap(source: String?, sizePx: Int): ImageBitmap? {
    if (source.isNullOrBlank() || LocalInspectionMode.current) return null
    val context = LocalContext.current
    val image by produceState(
        initialValue = ImageCodec.cached(source, sizePx),
        key1 = source,
        key2 = sizePx
    ) {
        if (value == null) {
            value = withContext(Dispatchers.IO) {
                ImageCodec.decode(context.applicationContext, source, sizePx)
            }
        }
    }
    return image
}

/**
 * Selettore foto di sistema (Photo Picker, senza permessi di archiviazione).
 * L'immagine scelta viene ridotta a miniatura e restituita come data URI in [onImage].
 */
@Composable
fun rememberImagePicker(
    sizePx: Int,
    onImage: (String) -> Unit,
    onError: (String) -> Unit
): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentOnImage by rememberUpdatedState(onImage)
    val currentOnError by rememberUpdatedState(onError)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                try {
                    currentOnImage(ImageCodec.importAsDataUri(context.applicationContext, uri, sizePx))
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (exception: Exception) {
                    currentOnError(exception.message ?: "Immagine non valida.")
                }
            }
        }
    }
    return remember(launcher) {
        { launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    }
}

/**
 * Avatar circolare: foto, iniziali su colore brand oppure icona generica per gli anonimi.
 */
@Composable
fun PoorksAvatar(
    image: String?,
    name: String,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    anonymous: Boolean = false,
    ring: Brush? = null
) {
    val sizePx = with(LocalDensity.current) { size.roundToPx() }
    val bitmap = if (anonymous) null else rememberImageBitmap(image, sizePx)
    val ringModifier = if (ring != null) Modifier.border(2.dp, ring, CircleShape).padding(3.dp) else Modifier
    Box(
        modifier = modifier
            .size(size)
            .then(ringModifier)
            .clip(CircleShape)
            .background(if (anonymous) PoorksColors.CardHigh else avatarColor(name)),
        contentAlignment = Alignment.Center
    ) {
        when {
            bitmap != null -> Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            anonymous -> Icon(
                imageVector = Icons.Filled.Person,
                contentDescription = null,
                tint = PoorksColors.TextMuted,
                modifier = Modifier.fillMaxSize(0.55f)
            )
            else -> Text(
                text = initials(name),
                color = PoorksColors.OnAccent,
                fontWeight = FontWeight.Black,
                fontSize = (size.value * 0.34f).sp
            )
        }
    }
}

/** Logo del gruppo (miniatura condivisa) oppure iniziali su gradiente "sunburst". */
@Composable
fun GroupLogo(
    logo: String?,
    name: String,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp
) {
    val sizePx = with(LocalDensity.current) { size.roundToPx() }
    val bitmap = rememberImageBitmap(logo, sizePx)
    val shape = RoundedCornerShape(size * 0.3f)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(PoorksBrushes.Sunburst)
            .border(1.dp, PoorksColors.SunLight.copy(alpha = 0.5f), shape),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = "Logo del gruppo $name",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = initials(name),
                color = PoorksColors.OnAccent,
                fontWeight = FontWeight.Black,
                fontSize = (size.value * 0.34f).sp
            )
        }
    }
}

/** Logo dell'app (maialino) con anello oro. */
@Composable
fun BrandLogo(modifier: Modifier = Modifier, size: Dp = 72.dp) {
    Image(
        painter = painterResource(R.drawable.poorks_logo),
        contentDescription = "Logo The Poorks App",
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .border(3.dp, PoorksBrushes.Sunburst, CircleShape)
    )
}

private val AvatarPalette = listOf(
    PoorksColors.Pink,
    PoorksColors.Sun,
    PoorksColors.Orange,
    PoorksColors.Sky,
    PoorksColors.PinkLight,
    PoorksColors.Peach
)

private fun avatarColor(name: String): Color = AvatarPalette[name.hashCode().mod(AvatarPalette.size)]

internal fun initials(name: String): String {
    val parts = name.trim().split(" ").filter { it.isNotBlank() }
    return when {
        parts.isEmpty() -> "?"
        parts.size == 1 -> parts[0].take(1).uppercase()
        else -> (parts[0].take(1) + parts[1].take(1)).uppercase()
    }
}
