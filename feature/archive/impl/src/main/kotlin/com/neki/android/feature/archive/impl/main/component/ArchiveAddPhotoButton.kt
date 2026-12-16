package com.neki.android.feature.archive.impl.main.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.neki.android.core.designsystem.ComponentPreview
import com.neki.android.core.designsystem.modifier.buttonShadow
import com.neki.android.core.designsystem.ui.theme.NekiTheme
import com.neki.android.feature.archive.impl.R
import com.neki.android.core.designsystem.R as DesignR

private const val FAB_LABEL_ANIMATION_DURATION_MILLIS = 220

@Composable
internal fun ArchiveAddPhotoButton(
    lazyState: LazyStaggeredGridState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ArchiveAddPhotoButton(
        showLabel = !lazyState.canScrollBackward,
        onClick = onClick,
        modifier = modifier,
    )
}

@Composable
private fun ArchiveAddPhotoButton(
    showLabel: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(R.string.archive_add_photo)
    val labelTransition = updateTransition(targetState = showLabel, label = "Add photo label")
    val startPadding by labelTransition.animateDp(
        transitionSpec = { tween(FAB_LABEL_ANIMATION_DURATION_MILLIS) },
        label = "Add photo button start padding",
    ) { expanded -> if (expanded) 18.dp else 13.dp }

    Surface(
        onClick = onClick,
        modifier = modifier
            .height(54.dp)
            .semantics { contentDescription = label }
            .buttonShadow(color = Color.Black.copy(alpha = 0.32f), offsetY = 0.dp),
        shape = CircleShape,
        color = NekiTheme.colorScheme.primary400,
        contentColor = NekiTheme.colorScheme.white,
    ) {
        Row(
            modifier = Modifier.padding(start = startPadding, end = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(DesignR.drawable.icon_plus),
                contentDescription = null,
            )
            labelTransition.AnimatedVisibility(
                visible = { it },
                enter = expandHorizontally(tween(FAB_LABEL_ANIMATION_DURATION_MILLIS), expandFrom = Alignment.End) +
                    fadeIn(tween(FAB_LABEL_ANIMATION_DURATION_MILLIS)),
                exit = shrinkHorizontally(tween(FAB_LABEL_ANIMATION_DURATION_MILLIS), shrinkTowards = Alignment.End) +
                    fadeOut(tween(FAB_LABEL_ANIMATION_DURATION_MILLIS)),
            ) {
                Text(
                    text = label,
                    modifier = Modifier
                        .padding(start = 6.dp, end = 9.dp)
                        .clearAndSetSemantics {},
                    style = NekiTheme.typography.body16SemiBold,
                )
            }
        }
    }
}

@ComponentPreview
@Composable
private fun ArchiveAddPhotoButtonPreview() {
    NekiTheme {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            ArchiveAddPhotoButton(showLabel = true, onClick = {})
            ArchiveAddPhotoButton(showLabel = false, onClick = {})
        }
    }
}
