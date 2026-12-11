package com.rankly.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rankly.app.domain.model.GroupMember
import com.rankly.app.ui.theme.PoorksBrushes
import com.rankly.app.ui.theme.PoorksColors

/**
 * Stories Bar dei partecipanti: il primo cerchio è "Il mio profilo", poi l'Amministratore
 * (anello oro e badge ADMIN) e gli altri membri. Gli anonimi hanno avatar generico.
 */
@Composable
fun MembersStrip(
    members: List<GroupMember>,
    myDeviceId: String,
    myName: String,
    myAvatar: String,
    modifier: Modifier = Modifier,
    onMyProfileClick: (() -> Unit)? = null
) {
    val me = members.firstOrNull { it.deviceId == myDeviceId }
    val others = members.filterNot { it.deviceId == myDeviceId }
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "me") {
            StoryBubble(
                image = myAvatar,
                name = myName.ifBlank { "Tu" },
                label = "Il mio profilo",
                anonymous = false,
                isAdmin = me?.isAdmin == true,
                ring = PoorksBrushes.Primary,
                onClick = onMyProfileClick
            )
        }
        items(others, key = { it.deviceId }) { member ->
            StoryBubble(
                image = member.avatar,
                name = member.displayName,
                label = member.displayName,
                anonymous = member.isAnonymous,
                isAdmin = member.isAdmin,
                ring = if (member.isAdmin) PoorksBrushes.Sunburst else SolidColor(PoorksColors.Outline)
            )
        }
    }
}

@Composable
private fun StoryBubble(
    image: String?,
    name: String,
    label: String,
    anonymous: Boolean,
    isAdmin: Boolean,
    ring: Brush,
    onClick: (() -> Unit)? = null
) {
    val clickModifier = if (onClick != null) {
        Modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
    } else {
        Modifier
    }
    Column(
        modifier = Modifier
            .width(74.dp)
            .then(clickModifier)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(contentAlignment = Alignment.BottomCenter) {
            PoorksAvatar(image = image, name = name, size = 62.dp, anonymous = anonymous, ring = ring)
            if (isAdmin) {
                TagPill(
                    text = "ADMIN",
                    color = PoorksColors.OnAccent,
                    container = PoorksColors.Gold,
                    modifier = Modifier.offset(y = 8.dp)
                )
            }
        }
        Spacer(Modifier.height(if (isAdmin) 12.dp else 6.dp))
        Text(
            text = label,
            color = if (isAdmin) PoorksColors.Gold else PoorksColors.TextSecondary,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
