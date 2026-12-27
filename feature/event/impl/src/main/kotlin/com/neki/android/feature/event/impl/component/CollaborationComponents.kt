package com.neki.android.feature.event.impl.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.neki.android.core.designsystem.ui.theme.NekiTheme
import com.neki.android.feature.event.impl.R
import com.neki.android.core.model.CollaborationBrand
import com.neki.android.core.model.CollaborationStatus
import com.neki.android.core.model.CollaborationSummary
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
internal fun CollaborationIcon(
    @DrawableRes res: Int,
    modifier: Modifier = Modifier,
    tint: Color = NekiTheme.colorScheme.gray800,
) {
    Icon(painterResource(res), contentDescription = null, modifier = modifier, tint = tint)
}

@Composable
internal fun CollaborationPoster(url: String?, modifier: Modifier = Modifier) {
    AsyncImage(
        model = url,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier.background(NekiTheme.colorScheme.gray50),
    )
}

@Composable
internal fun CollaborationCard(
    item: CollaborationSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    showDaysToEnd: Boolean = false,
) {
    val today = LocalDate.now()
    val daysToEnd = item.daysUntilEnd(today)
    val label = when {
        item.status == CollaborationStatus.UPCOMING -> item.daysUntilStart(today)?.let { "${it}일 뒤 오픈" }
        item.status == CollaborationStatus.ENDED -> "종료됨"
        daysToEnd != null && daysToEnd in 0..3 -> when {
            daysToEnd == 0L -> "오늘 종료"
            showDaysToEnd -> "${daysToEnd}일 뒤 종료"
            else -> "마감 D-$daysToEnd"
        }
        item.isNew -> "NEW"
        else -> null
    }
    val shape = RoundedCornerShape(4.dp)
    Column(modifier = modifier.clip(shape).clickable(role = Role.Button, onClick = onClick)) {
        Box {
            CollaborationPoster(
                item.imageUrl,
                Modifier.fillMaxWidth().aspectRatio(0.75f).clip(shape),
            )
            if (label != null) {
                Text(
                    text = label,
                    modifier = Modifier
                        .padding(10.dp)
                        .background(
                            if (label == "NEW") NekiTheme.colorScheme.primary400.copy(alpha = 0.65f)
                            else NekiTheme.colorScheme.gray900.copy(alpha = 0.65f),
                            shape,
                        )
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    style = NekiTheme.typography.caption11SemiBold,
                    color = NekiTheme.colorScheme.white,
                )
            }
        }
        Text(
            text = item.brand.name,
            modifier = Modifier.padding(top = 8.dp),
            style = NekiTheme.typography.caption12Medium,
            color = NekiTheme.colorScheme.gray500,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = item.title,
            modifier = Modifier.padding(top = 2.dp),
            style = if (compact) NekiTheme.typography.body14SemiBold else NekiTheme.typography.body16SemiBold,
            color = NekiTheme.colorScheme.gray900,
            maxLines = if (compact) 1 else 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = item.period(compact = compact),
            modifier = Modifier.padding(top = 2.dp),
            color = NekiTheme.colorScheme.gray300,
            style = NekiTheme.typography.caption12Medium,
        )
    }
}

private val fullDateFormat = DateTimeFormatter.ofPattern("yy.MM.dd", Locale.KOREAN)
private val dayFormat = DateTimeFormatter.ofPattern("yy.MM.dd(E)", Locale.KOREAN)
private val compactDateFormat = DateTimeFormatter.ofPattern("MM.dd", Locale.KOREAN)

internal fun CollaborationSummary.period(compact: Boolean = false, detail: Boolean = false): String {
    val format = when {
        detail -> dayFormat
        compact -> compactDateFormat
        else -> fullDateFormat
    }
    val start = startDate?.format(format).orEmpty()
    val end = endDate?.format(format).orEmpty()
    return when {
        start.isEmpty() && end.isEmpty() -> "기간 미정"
        end.isEmpty() && !detail -> "$start – 미정"
        else -> "$start – $end".trim()
    }
}

@Composable
internal fun CollaborationBrandChip(
    brand: CollaborationBrand?,
    selected: Boolean,
    onClick: () -> Unit,
    outlined: Boolean = false,
) {
    val shape = if (outlined) RoundedCornerShape(8.dp) else CircleShape
    val colors = NekiTheme.colorScheme
    val container = if (selected && !outlined) colors.gray900 else colors.white
    val border = if (selected && outlined) colors.primary400 else colors.gray75
    val foreground = when {
        selected && outlined -> colors.primary500
        selected -> colors.white
        else -> colors.gray600
    }
    Row(
        modifier = Modifier
            .height(36.dp)
            .clip(shape)
            .background(container)
            .then(if (selected && !outlined) Modifier else Modifier.border(1.dp, border, shape))
            .toggleable(value = selected, role = Role.Checkbox, onValueChange = { onClick() })
            .padding(horizontal = if (outlined) 8.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (outlined && brand?.imageUrl != null) {
            CollaborationPoster(brand.imageUrl, Modifier.size(24.dp).clip(CircleShape))
        }
        Text(
            text = brand?.name ?: "전체",
            style = if (outlined) NekiTheme.typography.body14Medium else NekiTheme.typography.body14SemiBold,
            color = foreground,
        )
    }
}

@Composable
internal fun CollaborationEmpty(
    message: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 48.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            painter = painterResource(R.drawable.img_collaboration_empty),
            contentDescription = null,
            modifier = Modifier.size(width = 95.dp, height = 72.dp),
        )
        Text(
            text = message,
            style = NekiTheme.typography.body14Medium,
            color = NekiTheme.colorScheme.gray200,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
internal fun CollaborationActionButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
) {
    Button(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().height(52.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = NekiTheme.colorScheme.primary400,
            contentColor = NekiTheme.colorScheme.white,
        ),
    ) {
        if (icon != null) {
            CollaborationIcon(icon, Modifier.padding(end = 6.dp).size(22.dp), NekiTheme.colorScheme.white)
        }
        Text(label, style = NekiTheme.typography.body16SemiBold)
    }
}
