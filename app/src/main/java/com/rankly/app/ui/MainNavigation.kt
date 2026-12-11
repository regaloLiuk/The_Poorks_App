package com.rankly.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.rankly.app.ui.components.PoorksIcons
import com.rankly.app.ui.theme.PoorksBrushes
import com.rankly.app.ui.theme.PoorksColors

/**
 * Destinazioni sopra le tab principali. Contengono solo identificativi, così lo stack di
 * navigazione può essere salvato e ripristinato (rotazione, process death).
 */
sealed interface Route {
    val key: String

    /** Pagina di riepilogo con Social Notes Wall. */
    data class Detail(val subjectId: String) : Route {
        override val key: String get() = "detail|$subjectId"
    }

    /** Pagina Voto in modalità Contribute. */
    data class Rate(val subjectId: String) : Route {
        override val key: String get() = "rate|$subjectId"
    }

    /** Pagina Voto in modalità Create (solo Amministratore). */
    data class CreateSubject(val groupId: String) : Route {
        override val key: String get() = "create|$groupId"
    }

    /** Gestione gruppo (solo Amministratore). */
    data class GroupSettings(val groupId: String) : Route {
        override val key: String get() = "settings|$groupId"
    }

    /** Creazione o ingresso in un altro gruppo. */
    data object AddGroup : Route {
        override val key: String get() = "add"
    }

    companion object {
        fun decode(key: String): Route? {
            val argument = key.substringAfter('|', "")
            return when (key.substringBefore('|')) {
                "detail" -> Detail(argument)
                "rate" -> Rate(argument)
                "create" -> CreateSubject(argument)
                "settings" -> GroupSettings(argument)
                "add" -> AddGroup
                else -> null
            }
        }
    }
}

/** Salva lo stack di navigazione come lista di chiavi testuali. */
val RouteStackSaver = listSaver<SnapshotStateList<Route>, String>(
    save = { stack -> stack.map { it.key } },
    restore = { keys -> keys.mapNotNull { Route.decode(it) }.toMutableStateList() }
)

/** Sezioni della Bottom Bar (l'azione centrale "+" è separata). */
enum class MainTab(val label: String) {
    Dashboard("Classifica"),
    Pending("Da votare"),
    Group("Gruppo"),
    Profile("Profilo")
}

/**
 * Bottom Bar flottante: Classifica | Da votare (badge pendenti) | + | Gruppo | Profilo.
 * Il "+" propone un soggetto se l'utente è Amministratore, altrimenti apre il primo da votare.
 */
@Composable
fun PoorksBottomBar(
    selected: MainTab,
    pendingCount: Int,
    isAdmin: Boolean,
    onSelect: (MainTab) -> Unit,
    onCenterAction: () -> Unit
) {
    val shape = RoundedCornerShape(28.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Transparent, PoorksColors.Night.copy(alpha = 0.9f))))
            .navigationBarsPadding()
            .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(70.dp)
                .shadow(elevation = 18.dp, shape = shape, ambientColor = Color.Black, spotColor = Color.Black)
                .clip(shape)
                .background(PoorksColors.Card)
                .border(1.dp, PoorksColors.Outline.copy(alpha = 0.6f), shape)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NavItem(MainTab.Dashboard, Icons.Filled.Home, selected, onSelect, Modifier.weight(1f))
            NavItem(MainTab.Pending, Icons.Filled.Star, selected, onSelect, Modifier.weight(1f), badge = pendingCount)
            CenterAction(isAdmin = isAdmin, onClick = onCenterAction, modifier = Modifier.weight(1f))
            NavItem(MainTab.Group, PoorksIcons.Group, selected, onSelect, Modifier.weight(1f))
            NavItem(MainTab.Profile, Icons.Filled.Person, selected, onSelect, Modifier.weight(1f))
        }
    }
}

@Composable
private fun NavItem(
    tab: MainTab,
    icon: ImageVector,
    selected: MainTab,
    onSelect: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
    badge: Int = 0
) {
    val isSelected = tab == selected
    val tint by animateColorAsState(
        targetValue = if (isSelected) PoorksColors.Pink else PoorksColors.TextMuted,
        label = "navTint"
    )
    Column(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClickLabel = tab.label, role = Role.Tab) { onSelect(tab) },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        BadgedBox(
            badge = {
                if (badge > 0) {
                    Badge(containerColor = PoorksColors.Sun, contentColor = PoorksColors.OnAccent) {
                        Text(text = if (badge > 99) "99+" else badge.toString())
                    }
                }
            }
        ) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (isSelected) PoorksColors.PinkContainer else Color.Transparent)
                    .padding(horizontal = 14.dp, vertical = 4.dp)
            ) {
                Icon(imageVector = icon, contentDescription = tab.label, tint = tint, modifier = Modifier.size(22.dp))
            }
        }
        Text(text = tab.label, color = tint, style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}

@Composable
private fun CenterAction(isAdmin: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val description = if (isAdmin) "Proponi un nuovo soggetto" else "Vota il prossimo soggetto"
    Box(modifier = modifier.fillMaxHeight(), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .shadow(elevation = 14.dp, shape = CircleShape, ambientColor = PoorksColors.Pink, spotColor = PoorksColors.Pink)
                .clip(CircleShape)
                .background(PoorksBrushes.Primary)
                .clickable(onClickLabel = description, role = Role.Button, onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = description,
                tint = PoorksColors.OnAccent,
                modifier = Modifier.size(30.dp)
            )
        }
    }
}
