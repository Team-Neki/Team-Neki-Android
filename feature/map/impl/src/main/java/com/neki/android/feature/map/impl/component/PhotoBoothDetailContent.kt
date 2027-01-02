package com.neki.android.feature.map.impl.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.neki.android.feature.map.impl.image.rememberBrandImageRequest
import com.neki.android.core.designsystem.ComponentPreview
import com.neki.android.core.designsystem.R
import com.neki.android.core.designsystem.modifier.cardShadow
import com.neki.android.core.designsystem.modifier.noRippleClickableSingle
import com.neki.android.core.designsystem.ui.theme.NekiTheme
import com.neki.android.core.model.PhotoBooth

@Composable
internal fun PhotoBoothDetailContent(
    photoBooth: PhotoBooth,
    modifier: Modifier = Modifier,
    isFavorite: Boolean = false,
    showDistance: Boolean = true,
    onClickFavorite: () -> Unit = {},
    onClickCloseCard: () -> Unit = {},
    onClickCard: () -> Unit = {},
    onClickDirection: () -> Unit = {},
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, bottom = 26.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            CloseButton(onClick = onClickCloseCard)
        }
        PhotoBoothDetailCard(
            photoBooth = photoBooth,
            isFavorite = isFavorite,
            onClick = onClickCard,
            onClickFavorite = onClickFavorite,
            onClickDirection = onClickDirection,
            showDistance = showDistance,
        )
    }
}

@Composable
private fun PhotoBoothDetailCard(
    photoBooth: PhotoBooth,
    modifier: Modifier = Modifier,
    isFavorite: Boolean = false,
    showDistance: Boolean = true,
    onClick: () -> Unit = {},
    onClickFavorite: () -> Unit = {},
    onClickDirection: () -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .cardShadow(shape = RoundedCornerShape(20.dp))
            .background(
                shape = RoundedCornerShape(20.dp),
                color = NekiTheme.colorScheme.white,
            )
            .noRippleClickableSingle(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AsyncImage(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .size(70.dp),
            model = rememberBrandImageRequest(photoBooth.imageUrl),
            placeholder = painterResource(R.drawable.icon_photo_booth_empty),
            error = painterResource(R.drawable.icon_photo_booth_empty),
            contentDescription = null,
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = photoBooth.brandName,
                color = NekiTheme.colorScheme.gray900,
                style = NekiTheme.typography.title20SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    modifier = Modifier.weight(1f, fill = false),
                    text = photoBooth.branchName,
                    color = NekiTheme.colorScheme.gray600,
                    style = NekiTheme.typography.body14Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (showDistance) {
                    DistanceInfo(photoBooth.distance)
                }
            }
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CardFavoriteButton(
                isFavorite = isFavorite,
                onClick = onClickFavorite,
            )
            CardDirectionButton(
                onClick = onClickDirection,
            )
        }
    }
}

@ComponentPreview
@Composable
private fun PhotoBoothDetailCardPreview() {
    NekiTheme {
        PhotoBoothDetailCard(
            photoBooth = PhotoBooth(
                brandName = "인생네컷",
                branchName = "사당역점",
                distance = 300,
            ),
        )
    }
}

@ComponentPreview
@Composable
private fun PhotoBoothDetailCardLongTextPreview() {
    NekiTheme {
        PhotoBoothDetailCard(
            photoBooth = PhotoBooth(
                brandName = "브랜드명이매우길어지는경우테스트용브랜드네임",
                branchName = "지점명이매우길어지는경우테스트용지점네임",
                distance = 1200,
            ),
        )
    }
}

@ComponentPreview
@Composable
private fun PhotoBoothDetailContentPreview() {
    NekiTheme {
        PhotoBoothDetailContent(
            photoBooth = PhotoBooth(
                brandName = "인생네컷",
                branchName = "사당역점",
                distance = 300,
            ),
        )
    }
}

@ComponentPreview
@Composable
private fun PhotoBoothDetailWithoutDistancePreview() {
    NekiTheme {
        PhotoBoothDetailContent(
            photoBooth = PhotoBooth(
                brandName = "인생네컷",
                branchName = "강남역점",
            ),
            showDistance = false,
        )
    }
}
