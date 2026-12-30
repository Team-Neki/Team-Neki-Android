package com.neki.android.feature.archive.impl.photo_detail.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.unit.dp
import com.neki.android.core.designsystem.ComponentPreview
import com.neki.android.core.designsystem.R
import com.neki.android.core.designsystem.actionbar.NekiActionBar
import com.neki.android.core.designsystem.button.NekiIconButton
import com.neki.android.core.designsystem.ui.theme.NekiTheme
import com.neki.android.feature.archive.impl.R as ArchiveR

@Composable
internal fun PhotoDetailActionBar(
    isFavorite: Boolean,
    hasMemo: Boolean,
    modifier: Modifier = Modifier,
    canShareOnKakaoTalk: Boolean = true,
    canShareOnInstagram: Boolean = true,
    onClickDownload: () -> Unit = {},
    onClickFavorite: () -> Unit = {},
    onClickMemo: () -> Unit = {},
    onClickKakaoShare: () -> Unit = {},
    onClickInstagram: () -> Unit = {},
    onClickDelete: () -> Unit = {},
) {
    NekiActionBar(
        modifier = modifier,
        content = {
            Row(
                modifier = Modifier.padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NekiIconButton(
                    onClick = onClickDownload,
                ) {
                    Icon(
                        modifier = Modifier.size(28.dp),
                        imageVector = ImageVector.vectorResource(R.drawable.icon_download),
                        contentDescription = null,
                        tint = NekiTheme.colorScheme.gray700,
                    )
                }
                NekiIconButton(
                    onClick = onClickFavorite,
                    singleClick = false,
                ) {
                    Icon(
                        modifier = Modifier.size(28.dp),
                        imageVector = ImageVector.vectorResource(
                            if (isFavorite) R.drawable.icon_favorite_filled
                            else R.drawable.icon_favorite_stroked,
                        ),
                        contentDescription = null,
                        tint = if (isFavorite) NekiTheme.colorScheme.primary400
                        else NekiTheme.colorScheme.gray700,
                    )
                }
                NekiIconButton(
                    onClick = onClickMemo,
                ) {
                    Icon(
                        modifier = Modifier.size(28.dp),
                        imageVector = ImageVector.vectorResource(
                            if (hasMemo) R.drawable.icon_memo_filled
                            else R.drawable.icon_memo_stroked,
                        ),
                        contentDescription = null,
                        tint = NekiTheme.colorScheme.gray700,
                    )
                }
                NekiIconButton(
                    enabled = canShareOnKakaoTalk,
                    onClick = onClickKakaoShare,
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .background(Color(0xFFF9DB00), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            modifier = Modifier.size(16.dp),
                            imageVector = ImageVector.vectorResource(R.drawable.icon_kakao_talk),
                            contentDescription = "카카오톡 공유",
                            tint = Color.Unspecified,
                        )
                    }
                }
                NekiIconButton(
                    enabled = canShareOnInstagram,
                    onClick = onClickInstagram,
                ) {
                    Icon(
                        modifier = Modifier.size(28.dp),
                        imageVector = ImageVector.vectorResource(ArchiveR.drawable.icon_instagram_story),
                        contentDescription = "인스타그램 스토리 공유",
                        tint = NekiTheme.colorScheme.gray700,
                    )
                }
            }
            NekiIconButton(
                modifier = Modifier.padding(8.dp),
                onClick = onClickDelete,
            ) {
                Icon(
                    modifier = Modifier.size(28.dp),
                    imageVector = ImageVector.vectorResource(R.drawable.icon_trash),
                    contentDescription = null,
                    tint = NekiTheme.colorScheme.gray700,
                )
            }
        },
    )
}

@ComponentPreview
@Composable
private fun PhotoDetailActionBarClosedPreview() {
    NekiTheme {
        PhotoDetailActionBar(
            isFavorite = false,
            hasMemo = false,
        )
    }
}

@ComponentPreview
@Composable
private fun PhotoDetailActionBarMemoActivePreview() {
    NekiTheme {
        PhotoDetailActionBar(
            isFavorite = true,
            hasMemo = true,
        )
    }
}
