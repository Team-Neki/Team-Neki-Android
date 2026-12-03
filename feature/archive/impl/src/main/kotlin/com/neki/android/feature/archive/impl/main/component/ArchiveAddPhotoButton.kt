package com.neki.android.feature.archive.impl.main.component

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.neki.android.core.designsystem.ComponentPreview
import com.neki.android.core.designsystem.modifier.buttonShadow
import com.neki.android.core.designsystem.ui.theme.NekiTheme
import com.neki.android.feature.archive.impl.R
import com.neki.android.core.designsystem.R as DesignR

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

    Surface(
        onClick = onClick,
        modifier = modifier
            .height(54.dp)
            .buttonShadow(color = Color.Black.copy(alpha = 0.32f), offsetY = 0.dp),
        shape = CircleShape,
        color = NekiTheme.colorScheme.primary400,
        contentColor = NekiTheme.colorScheme.white,
    ) {
        Row(
            modifier = if (showLabel) {
                Modifier.padding(start = 18.dp, end = 22.dp)
            } else {
                Modifier.padding(horizontal = 13.dp)
            },
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(DesignR.drawable.icon_plus),
                contentDescription = if (showLabel) null else label,
            )
            if (showLabel) {
                Text(text = label, style = NekiTheme.typography.body16SemiBold)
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
