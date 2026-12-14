package com.rankly.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rankly.app.domain.ScoreEngine
import com.rankly.app.domain.ScoreFormat
import com.rankly.app.ui.theme.PoorksColors
import kotlin.math.roundToInt

/** Colori dei campi di testo nel tema brand. */
@Composable
fun poorksFieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedTextColor = PoorksColors.TextPrimary,
    unfocusedTextColor = PoorksColors.TextPrimary,
    disabledTextColor = PoorksColors.TextSecondary,
    focusedContainerColor = PoorksColors.NavyRaised,
    unfocusedContainerColor = PoorksColors.NavyRaised,
    disabledContainerColor = PoorksColors.NavyRaised.copy(alpha = 0.6f),
    errorContainerColor = PoorksColors.NavyRaised,
    cursorColor = PoorksColors.Pink,
    errorCursorColor = PoorksColors.Error,
    focusedBorderColor = PoorksColors.Pink,
    unfocusedBorderColor = PoorksColors.Outline,
    disabledBorderColor = PoorksColors.Outline.copy(alpha = 0.45f),
    errorBorderColor = PoorksColors.Error,
    focusedLabelColor = PoorksColors.Pink,
    unfocusedLabelColor = PoorksColors.TextSecondary,
    disabledLabelColor = PoorksColors.TextMuted,
    errorLabelColor = PoorksColors.Error,
    focusedLeadingIconColor = PoorksColors.Pink,
    unfocusedLeadingIconColor = PoorksColors.TextSecondary,
    disabledLeadingIconColor = PoorksColors.TextMuted,
    focusedTrailingIconColor = PoorksColors.TextSecondary,
    unfocusedTrailingIconColor = PoorksColors.TextSecondary,
    disabledTrailingIconColor = PoorksColors.TextMuted,
    focusedPlaceholderColor = PoorksColors.TextMuted,
    unfocusedPlaceholderColor = PoorksColors.TextMuted,
    focusedSupportingTextColor = PoorksColors.TextMuted,
    unfocusedSupportingTextColor = PoorksColors.TextMuted,
    errorSupportingTextColor = PoorksColors.Error
)

/** Campo di testo brand con etichetta, icona e testo di supporto opzionali. */
@Composable
fun PoorksTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String?,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    enabled: Boolean = true,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 6,
    leadingIcon: ImageVector? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    supportingText: String? = null,
    isError: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    textStyle: TextStyle = MaterialTheme.typography.bodyLarge
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        enabled = enabled,
        textStyle = textStyle,
        label = if (label != null) {
            { Text(label) }
        } else {
            null
        },
        placeholder = if (placeholder != null) {
            { Text(placeholder) }
        } else {
            null
        },
        leadingIcon = if (leadingIcon != null) {
            { Icon(imageVector = leadingIcon, contentDescription = null) }
        } else {
            null
        },
        trailingIcon = trailingIcon,
        supportingText = if (supportingText != null) {
            { Text(supportingText) }
        } else {
            null
        },
        isError = isError,
        keyboardOptions = keyboardOptions,
        visualTransformation = visualTransformation,
        singleLine = singleLine,
        maxLines = maxLines,
        minLines = minLines,
        shape = MaterialTheme.shapes.medium,
        colors = poorksFieldColors()
    )
}

/**
 * Campo password: testo nascosto e pulsante "Mostra/Nascondi" (le icone a forma di occhio non
 * sono incluse in `material-icons-core`). Il valore va tenuto in `remember`, non in
 * `rememberSaveable`, per non salvare la password nello stato dell'Activity.
 */
@Composable
fun PasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    supportingText: String? = null,
    isError: Boolean = false,
    enabled: Boolean = true,
    imeAction: ImeAction = ImeAction.Next
) {
    var visible by rememberSaveable { mutableStateOf(false) }
    PoorksTextField(
        value = value,
        onValueChange = onValueChange,
        label = label,
        modifier = modifier,
        enabled = enabled,
        supportingText = supportingText,
        isError = isError,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = imeAction),
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            Text(
                text = if (visible) "Nascondi" else "Mostra",
                color = PoorksColors.Pink,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(
                        enabled = enabled,
                        onClickLabel = if (visible) "Nascondi password" else "Mostra password",
                        role = Role.Button
                    ) { visible = !visible }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
    )
}

/** Barra di ricerca con pulsante per svuotare il testo. */
@Composable
fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    PoorksTextField(
        value = value,
        onValueChange = onValueChange,
        label = null,
        placeholder = placeholder,
        leadingIcon = Icons.Filled.Search,
        trailingIcon = if (value.isNotEmpty()) {
            {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Cancella ricerca",
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { onValueChange("") }
                        .padding(6.dp)
                )
            }
        } else {
            null
        },
        modifier = modifier
    )
}

/** Pillola selezionabile (filtri, tipologia, modalità). */
@Composable
fun ChoicePill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val container by animateColorAsState(
        targetValue = if (selected) PoorksColors.Pink else PoorksColors.NavyRaised,
        label = "pillContainer"
    )
    val contentColor = when {
        !enabled -> PoorksColors.TextMuted
        selected -> PoorksColors.OnAccent
        else -> PoorksColors.TextSecondary
    }
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(container)
            .border(1.dp, if (selected) PoorksColors.Pink else PoorksColors.Outline.copy(alpha = 0.7f), CircleShape)
            .clickable(enabled = enabled, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text = text, color = contentColor, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

/** Riga con interruttore: tutta la riga è cliccabile (accessibilità Role.Switch). */
@Composable
fun ToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leading: String? = null,
    enabled: Boolean = true
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(PoorksColors.NavyRaised)
            .border(1.dp, if (checked) PoorksColors.Pink.copy(alpha = 0.6f) else PoorksColors.OutlineSoft, MaterialTheme.shapes.medium)
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (leading != null) Text(text = leading, fontSize = 22.sp)
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = PoorksColors.TextPrimary, style = MaterialTheme.typography.titleSmall)
            if (subtitle != null) {
                Text(text = subtitle, color = PoorksColors.TextMuted, style = MaterialTheme.typography.bodySmall)
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = PoorksColors.TextPrimary,
                checkedTrackColor = PoorksColors.Pink,
                checkedBorderColor = PoorksColors.Pink,
                uncheckedThumbColor = PoorksColors.TextSecondary,
                uncheckedTrackColor = PoorksColors.CardHigh,
                uncheckedBorderColor = PoorksColors.Outline
            )
        )
    }
}

/** Selettore numerico "− valore +" (valore dei bonus). */
@Composable
fun ValueStepper(
    value: Double,
    onValueChange: (Double) -> Unit,
    step: Double,
    min: Double,
    max: Double,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    format: (Double) -> String = ScoreFormat::signed
) {
    val epsilon = 1e-9
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(PoorksColors.CardHigh)
            .padding(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StepperButton(text = "−", enabled = enabled && value - step >= min - epsilon) {
            onValueChange((value - step).coerceAtLeast(min))
        }
        Text(
            text = format(value),
            color = if (enabled) PoorksColors.TextPrimary else PoorksColors.TextMuted,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(min = 44.dp)
        )
        StepperButton(text = "+", enabled = enabled && value + step <= max + epsilon) {
            onValueChange((value + step).coerceAtMost(max))
        }
    }
}

@Composable
private fun StepperButton(text: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(if (enabled) PoorksColors.NavyRaised else Color.Transparent)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (enabled) PoorksColors.TextPrimary else PoorksColors.TextMuted,
            style = MaterialTheme.typography.titleMedium
        )
    }
}

/**
 * Slider di una categoria (0..[max] a passi di [step]) con valore numerico in evidenza.
 * Il valore viene arrotondato al passo con [ScoreEngine.snap] (half up, mai troncato).
 */
@Composable
fun ScoreSlider(
    label: String,
    value: Double,
    max: Double,
    step: Double,
    onValueChange: (Double) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val steps = ((max / step).roundToInt() - 1).coerceAtLeast(0)
    val showTicks = steps in 1..20
    Column(modifier = modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Text(
                text = label,
                color = PoorksColors.TextPrimary,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = ScoreFormat.score(value),
                color = PoorksColors.Pink,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Black
            )
            Text(
                text = " / ${ScoreFormat.number(max)}",
                color = PoorksColors.TextMuted,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(bottom = 3.dp)
            )
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onValueChange(ScoreEngine.snap(it.toDouble(), step, max)) },
            valueRange = 0f..max.toFloat(),
            steps = steps,
            enabled = enabled,
            colors = SliderDefaults.colors(
                thumbColor = PoorksColors.Sun,
                activeTrackColor = PoorksColors.Pink,
                inactiveTrackColor = PoorksColors.CardHigh,
                activeTickColor = if (showTicks) PoorksColors.OnAccent.copy(alpha = 0.45f) else Color.Transparent,
                inactiveTickColor = if (showTicks) PoorksColors.TextMuted.copy(alpha = 0.6f) else Color.Transparent
            )
        )
    }
}
