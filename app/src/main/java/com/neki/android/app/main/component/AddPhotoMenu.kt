package com.neki.android.app.main.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.neki.android.app.R
import com.neki.android.app.ui.BottomNavigationBarHeight
import com.neki.android.core.designsystem.DevicePreview
import com.neki.android.core.designsystem.modifier.buttonShadow
import com.neki.android.core.designsystem.modifier.dropdownShadow
import com.neki.android.core.designsystem.modifier.noRippleClickable
import com.neki.android.core.designsystem.ui.theme.NekiTheme
import com.neki.android.core.designsystem.R as DesignR

@Composable
internal fun AddPhotoMenu(
    onDismiss: () -> Unit,
    onClickQRScan: () -> Unit,
    onClickGallery: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val qrFocusRequester = remember { FocusRequester() }

    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(Color.Black.copy(alpha = 0.45f))
                .focusProperties { canFocus = false }
                .noRippleClickable(onClick = onDismiss)
                .clearAndSetSemantics {},
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .focusProperties { onExit = { cancelFocusChange() } }
                .focusGroup()
                .navigationBarsPadding()
                .padding(end = 20.dp, bottom = BottomNavigationBarHeight + 16.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val shape = RoundedCornerShape(12.dp)
            Surface(
                modifier = Modifier
                    .width(154.dp)
                    .dropdownShadow(shape = shape),
                shape = shape,
                color = NekiTheme.colorScheme.white,
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    AddPhotoMenuOption(
                        label = stringResource(R.string.add_photo_menu_qr),
                        onClick = onClickQRScan,
                        modifier = Modifier.focusRequester(qrFocusRequester),
                    )
                    AddPhotoMenuOption(
                        label = stringResource(R.string.add_photo_menu_gallery),
                        onClick = onClickGallery,
                    )
                }
            }
            Surface(
                onClick = onDismiss,
                modifier = Modifier
                    .size(54.dp)
                    .buttonShadow(color = Color.Black.copy(alpha = 0.32f), offsetY = 0.dp),
                shape = CircleShape,
                color = NekiTheme.colorScheme.white,
                contentColor = NekiTheme.colorScheme.gray900,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        modifier = Modifier.size(24.dp),
                        painter = painterResource(DesignR.drawable.icon_close),
                        contentDescription = stringResource(R.string.add_photo_menu_close),
                    )
                }
            }
        }
    }

    LaunchedEffect(qrFocusRequester) {
        qrFocusRequester.requestFocus()
    }
}

@Composable
private fun AddPhotoMenuOption(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 34.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = 16.dp, end = 12.dp, top = 5.dp, bottom = 5.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = label,
            color = NekiTheme.colorScheme.gray900,
            style = NekiTheme.typography.body16Medium,
        )
    }
}

@DevicePreview
@Composable
private fun AddPhotoMenuPreview() {
    NekiTheme {
        AddPhotoMenu(
            onDismiss = {},
            onClickQRScan = {},
            onClickGallery = {},
            modifier = Modifier.fillMaxSize(),
        )
    }
}
