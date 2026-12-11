package com.rankly.app.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * Palette "Brand Poorks", derivata dal logo dell'app: maialino rosa su fondo navy
 * con raggi giallo oro e arancio. Dark-First, ad alto contrasto, senza riferimenti sportivi.
 */
object PoorksColors {
    // Superfici navy (fondo del logo #071949)
    val Night = Color(0xFF040D2E)
    val Navy = Color(0xFF071949)
    val NavyRaised = Color(0xFF0B2156)
    val Card = Color(0xFF102A66)
    val CardHigh = Color(0xFF173579)
    val Outline = Color(0xFF2B4A97)
    val OutlineSoft = Color(0xFF1D3A80)

    // Testi
    val TextPrimary = Color(0xFFF5F6FF)
    val TextSecondary = Color(0xFFB7C2EA)
    val TextMuted = Color(0xFF8393C9)
    /** Testo scuro da usare sopra gli accenti brillanti (rosa, oro, arancio). */
    val OnAccent = Color(0xFF040D2E)

    // Maialino
    val Pink = Color(0xFFFF5F7A)
    val PinkLight = Color(0xFFFF9DAE)
    val PinkDeep = Color(0xFFD9406F)
    val PinkContainer = Color(0xFF4A1638)
    val Peach = Color(0xFFF7B98A)

    // Raggi "sunburst"
    val Sun = Color(0xFFFFC21A)
    val SunLight = Color(0xFFFFE45C)
    val Orange = Color(0xFFFF7A1A)
    val SunContainer = Color(0xFF3D2E0A)

    // Accento freddo per i soggetti reali
    val Sky = Color(0xFF6FC3FF)

    // Podio
    val Gold = Color(0xFFFFC21A)
    val Silver = Color(0xFFCFD8F0)
    val Bronze = Color(0xFFE8955A)

    // Stati
    val Success = Color(0xFF4FE0A0)
    val Error = Color(0xFFFF6B6B)
    val ErrorContainer = Color(0xFF4A1424)
}

object PoorksBrushes {
    /** Gradiente delle azioni principali (rosa → arancio). */
    val Primary: Brush = Brush.horizontalGradient(listOf(PoorksColors.Pink, PoorksColors.Orange))

    /** Gradiente dei raggi del logo (oro → arancio), usato per punteggi e podio. */
    val Sunburst: Brush = Brush.linearGradient(listOf(PoorksColors.SunLight, PoorksColors.Sun, PoorksColors.Orange))

    /** Sfondo delle card in evidenza. */
    val Hero: Brush = Brush.linearGradient(listOf(Color(0xFF1A3A8A), PoorksColors.Card, Color(0xFF0C1F57)))

    /** Sfondo generale dell'app. */
    val Background: Brush = Brush.verticalGradient(listOf(Color(0xFF0B2260), PoorksColors.Navy, PoorksColors.Night))
}
