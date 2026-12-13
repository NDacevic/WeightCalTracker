package dev.nebojsadacevic.weightcaltracker.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.ui.theme.Ocean
import dev.nebojsadacevic.weightcaltracker.ui.theme.OceanType

/** The corners of every card. */
val CardShape = RoundedCornerShape(24.dp)

/** The hairline around dark cards, used instead of a shadow. */
val Hairline = BorderStroke(1.dp, Ocean.Border)

/**
 * A card of the design: a rounded surface with a hairline border and [padding] inside.
 *
 * @param onClick makes the whole card tappable; [onClickLabel] names the tap for screen readers.
 * @param spacing the space between the parts of [content].
 */
@Composable
fun OceanCard(
    modifier: Modifier = Modifier,
    color: Color = Ocean.Surface,
    border: BorderStroke? = Hairline,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    spacing: Dp = 16.dp,
    padding: Dp = 20.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val inside: @Composable () -> Unit = {
        Column(Modifier.padding(padding), verticalArrangement = Arrangement.spacedBy(spacing), content = content)
    }
    if (onClick == null) {
        Surface(modifier.fillMaxWidth(), shape = CardShape, color = color, border = border, content = inside)
    } else {
        Surface(
            onClick = onClick,
            modifier = modifier
                .fillMaxWidth()
                // Names the tap for screen readers; the card supplies the action.
                .semantics { onClick(label = onClickLabel, action = null) },
            shape = CardShape,
            color = color,
            border = border,
            content = inside,
        )
    }
}

/** A rounded label, such as "1 entry ›" or the trend. Part of the card it sits on, not a button. */
@Composable
fun Pill(
    text: String,
    container: Color,
    content: Color,
    modifier: Modifier = Modifier,
    border: BorderStroke? = null,
    @DrawableRes leadingIcon: Int? = null,
    chevron: Boolean = false,
    horizontalPadding: Dp = 14.dp,
    verticalPadding: Dp = 6.dp,
    leading: (@Composable () -> Unit)? = null,
) {
    Surface(modifier, shape = CircleShape, color = container, contentColor = content, border = border) {
        Row(
            Modifier.padding(horizontal = horizontalPadding, vertical = verticalPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            leading?.invoke()
            leadingIcon?.let { Icon(painterResource(it), null, Modifier.size(16.dp)) }
            Text(text, style = OceanType.LabelSmall)
            if (chevron) Icon(painterResource(R.drawable.ic_chevron_right), null, Modifier.size(16.dp))
        }
    }
}

/** A square button with an icon, as the top bar uses: 44 dp to see, 48 dp to tap. */
@Composable
fun SquareIconButton(@DrawableRes icon: Int, contentDescription: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.size(44.dp),
        shape = RoundedCornerShape(16.dp),
        color = Ocean.Surface,
        contentColor = Ocean.Mist,
        border = Hairline,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), contentDescription, Modifier.size(22.dp))
        }
    }
}

/** The bar at the top of every screen: what the screen is on the left, its buttons on the right. */
@Composable
fun AppTopBar(
    leading: @Composable RowScope.() -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(Ocean.Abyss)
            .statusBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            content = leading,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), content = actions)
    }
}

/** A screen's name in the top bar. */
@Composable
fun ScreenTitle(text: String) {
    Text(
        text,
        style = OceanType.TitleLarge,
        color = Ocean.Ice,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.semantics { heading() },
    )
}

/** The date on Today, in a pill. */
@Composable
fun DatePill(text: String) {
    Pill(
        text = text,
        container = Ocean.Elevated,
        content = Ocean.Ice,
        border = Hairline,
        modifier = Modifier.semantics { heading() },
    )
}

/** The bottom navigation: a pill that floats above the bottom of the screen. */
@Composable
fun FloatingNavBar(content: @Composable RowScope.() -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 384.dp).fillMaxWidth(),
            shape = CircleShape,
            color = Ocean.Surface,
            border = Hairline,
            shadowElevation = 6.dp,
        ) {
            Row(
                Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                content = content,
            )
        }
    }
}

/** One tab of [FloatingNavBar]; the selected one sits in a cobalt pill. */
@Composable
fun RowScope.FloatingNavItem(
    label: String,
    @DrawableRes icon: Int,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val color = if (selected) Ocean.Ice else Ocean.Mist
    Column(
        Modifier
            .weight(1f)
            .clip(CircleShape)
            .background(if (selected) Ocean.Cobalt else Color.Transparent)
            .selectable(selected = selected, onClick = onClick, role = Role.Tab)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Icon(painterResource(icon), null, Modifier.size(20.dp), tint = color)
        Text(label, style = OceanType.LabelSmall, color = color, maxLines = 1)
    }
}
