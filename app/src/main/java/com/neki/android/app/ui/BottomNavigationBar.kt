package com.neki.android.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import com.neki.android.app.navigation.TopLevelNavItem
import com.neki.android.core.designsystem.modifier.tabbarShadow
import com.neki.android.core.designsystem.ui.theme.NekiTheme

internal val BottomNavigationBarHeight = 52.dp

@Composable
fun BottomNavigationBar(
    currentKey: NavKey,
    currentTab: NavKey,
    tabs: List<TopLevelNavItem> = TopLevelNavItem.entries,
    onTabSelected: (TopLevelNavItem) -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .tabbarShadow(),
        color = NekiTheme.colorScheme.white,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(BottomNavigationBarHeight)
                .selectableGroup()
                .padding(horizontal = 13.5.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            tabs.forEach { tab ->
                BottomNavigationBarItem(
                    modifier = Modifier.weight(1f),
                    selected = tab.navKey == currentTab,
                    tab = tab,
                    onClick = { if (tab.navKey != currentKey) onTabSelected(tab) },
                )
            }
        }
    }
}

@Composable
fun BottomNavigationBarItem(
    selected: Boolean,
    tab: TopLevelNavItem,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
) {
    val icon = if (selected) tab.selectedIconRes else tab.unselectedIconRes
    val iconColor = when {
        selected && tab == TopLevelNavItem.EVENT -> Color.Unspecified
        selected -> NekiTheme.colorScheme.gray800
        else -> NekiTheme.colorScheme.gray200
    }
    val textColor = if (selected) NekiTheme.colorScheme.gray800 else NekiTheme.colorScheme.gray500
    val textStyle = if (selected) NekiTheme.typography.caption12SemiBold else NekiTheme.typography.caption12Medium

    Column(
        modifier = modifier
            .fillMaxHeight()
            .selectable(selected = selected, role = Role.Tab, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    ) {
        Icon(
            modifier = Modifier.size(26.dp),
            imageVector = ImageVector.vectorResource(icon),
            contentDescription = null,
            tint = iconColor,
        )
        Text(
            text = stringResource(tab.iconStringRes),
            color = textColor,
            style = textStyle,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun BottomNavigationBarPreview() {
    var currentTab by remember { mutableStateOf(TopLevelNavItem.ARCHIVE) }
    NekiTheme {
        Box(
            modifier = Modifier.padding(top = 40.dp),
        ) {
            BottomNavigationBar(
                tabs = TopLevelNavItem.entries,
                currentTab = currentTab.navKey,
                currentKey = currentTab.navKey,
                onTabSelected = { currentTab = it },
            )
        }
    }
}
