/**
 * Copyright (C) 2024  Antonio Tari
 *
 * This file is a part of Power Ampache 2
 * Ampache Android client application
 * @author Antonio Tari
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 *
 */
package luci.sixsixsix.powerampache2.presentation.screens.main.screens.components

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import luci.sixsixsix.powerampache2.BuildConfig
import luci.sixsixsix.powerampache2.R
import luci.sixsixsix.powerampache2.presentation.dialogs.EraseConfirmDialog
import luci.sixsixsix.powerampache2.domain.common.Constants
import luci.sixsixsix.powerampache2.common.toHslColor
import luci.sixsixsix.powerampache2.domain.models.User
import luci.sixsixsix.powerampache2.presentation.common.PowerAmpSwitch
import luci.sixsixsix.powerampache2.presentation.common.donate_btn.DonateButton
import luci.sixsixsix.powerampache2.presentation.common.donate_btn.DonateButtonPreview
import luci.sixsixsix.powerampache2.presentation.common.TextWithOverline
import luci.sixsixsix.powerampache2.presentation.common.TextWithSubtitle

val drawerItems = listOf(
    MainContentMenuItem.Home,
    MainContentMenuItem.Library,
    MainContentMenuItem.Timeline,
    MainContentMenuItem.Genres,
    MainContentMenuItem.Offline,
    MainContentMenuItem.Plugins,
    MainContentMenuItem.Settings,
    MainContentMenuItem.About,
    //MainContentMenuItem.Logout
)

/** true while the server counts zero stations: the entry shows anyway, so the page can be tested */
internal const val FORCE_RADIO_MENU_VISIBILITY = true

/** the podcasts and the stations show only if the server counts at least one of them */
fun drawerItemsFor(
    podcastCount: Int,
    showTimeline: Boolean = true,
    liveStreamCount: Int = 0,
    /** the stations need the server: they are hidden in offline mode, even when the entry is forced */
    isOffline: Boolean = false
): List<MainContentMenuItem> {
    // the timeline is an Ampache feature: Nextcloud has no social wall
    val items = drawerItems.filter { showTimeline || it != MainContentMenuItem.Timeline }.toMutableList()
    if (podcastCount > 0) {
        // right below the timeline, or below the library on a server that has no timeline
        val above = if (showTimeline) MainContentMenuItem.Timeline else MainContentMenuItem.Library
        items.add(items.indexOf(above) + 1, MainContentMenuItem.Podcasts)
    }
    if (!isOffline && (FORCE_RADIO_MENU_VISIBILITY || liveStreamCount > 0)) {
        // right after the podcasts; without podcasts it takes the place the podcasts would have
        val above = if (items.contains(MainContentMenuItem.Podcasts)) {
            MainContentMenuItem.Podcasts
        } else if (showTimeline) {
            MainContentMenuItem.Timeline
        } else {
            MainContentMenuItem.Library
        }
        items.add(items.indexOf(above) + 1, MainContentMenuItem.LiveStreams)
    }
    return items
}

@Composable
fun MainDrawer(
    modifier: Modifier = Modifier,
    user: User,
    versionInfo: String,
    hideDonationButtons: Boolean,
    currentItem: MainContentMenuItem,
    items: List<MainContentMenuItem> = drawerItems,
    onItemClick: (MainContentMenuItem) -> Unit,
    /** the same offline mode switch as in the settings, drawn under the last entry of the menu */
    isOfflineMode: Boolean = false,
    onOfflineModeToggle: () -> Unit = {},
    donateButton: @Composable () -> Unit = { DonateButton(
        isTransparent = true,
        modifier = Modifier.padding(horizontal = 16.dp)
    ) }
) {
    ModalDrawerSheet(
        modifier = modifier,
        //modifier = Modifier.fillMaxWidth(0.8f)
    ) {
        DrawerHeader(user) {
            onItemClick(MainContentMenuItem.Logout)
        }
        HorizontalDivider()
        DrawerBody(
            currentItem = currentItem,
            modifier = Modifier.weight(1f),
            items = items,
            onItemClick = onItemClick,
            isOfflineMode = isOfflineMode,
            onOfflineModeToggle = onOfflineModeToggle
        )
        if (!hideDonationButtons) {
            donateButton()
        }
        Text(
            modifier = Modifier
                .padding(8.dp)
                .fillMaxWidth()
                .background(
                    if (BuildConfig.DEBUG) MaterialTheme.colorScheme.tertiaryContainer else Color.Transparent
                )
            ,
            text = "v$versionInfo",
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.Light,
            color = if (BuildConfig.DEBUG) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DrawerHeader(
    currentUser: User,
    onLogoutAction: () -> Unit
) {
    // logging out is asked for first: the button is at the top of the menu and easy to hit by accident
    var showLogoutDialog by remember { mutableStateOf(false) }
    // if dogmazic user show custom information
    val user = if (Constants.config.dogmazicDemoUser.lowercase() == currentUser.username.lowercase()
        && Constants.config.dogmazicDemoUrl.lowercase() == currentUser.serverUrl.lowercase()
        ) {
        User.demoUser()
    } else {
        currentUser
    }

    Box(modifier = Modifier
        .fillMaxWidth()
        .padding(vertical = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        var showFullUserInfo by remember { mutableStateOf(false) }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .clickable {
                    showFullUserInfo = !showFullUserInfo
                }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth()
            ) {

                UserHead(id = user.id,
                    firstName = user.username,
                    lastName = "",
                    imageUrl = user.art
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 20.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Start
                    ) {
                        Text(
                            text = user.username,
                            fontSize = 18.sp,
                            maxLines = 1,
                            lineHeight = 18.sp,
                            fontWeight = FontWeight.Normal
                        )
                    }

                    Text(
                        modifier = Modifier
                            .padding(start = 0.dp),
                        text = currentUser.serverUrl.uppercase(),
                        fontSize = 10.sp,
                        maxLines = 1,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                IconButton(onClick = { showLogoutDialog = true }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Logout,
                        contentDescription = "logout current user"
                    )
                }
                if (showLogoutDialog) {
                    EraseConfirmDialog(
                        onDismissRequest = { showLogoutDialog = false },
                        onConfirmation = {
                            showLogoutDialog = false
                            onLogoutAction()
                        },
                        dialogTitle = R.string.logout_confirm_title,
                        dialogText = R.string.logout_confirm_text,
                        buttonOkText = R.string.menu_drawer_logout
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))

            AnimatedVisibility(visible = showFullUserInfo && !user.isNotImplemented()) {
                UserInfoSection(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            showFullUserInfo = !showFullUserInfo
                        },
                    user = user
                )
            }
        }
    }
}

@Composable
fun DrawerBody(
    currentItem: MainContentMenuItem,
    items: List<MainContentMenuItem>,
    modifier: Modifier = Modifier,
    itemTextStyle: TextStyle = TextStyle(fontSize = 18.sp),
    onItemClick: (MainContentMenuItem) -> Unit,
    isOfflineMode: Boolean = false,
    onOfflineModeToggle: () -> Unit = {}
) {
    LazyColumn(modifier) {
        items(items) { item ->
            NavigationDrawerItem(
                shape = RoundedCornerShape(1.dp),
                selected = currentItem == item,
                label = {
                    Text(text = stringResource(item.title), style = itemTextStyle)
                },
                icon = {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = item.contentDescription
                    )
                },
                onClick = {
                    onItemClick(item)
                },
            )
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Start,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Spacer(modifier = Modifier.width(16.dp))
                Text(text = stringResource(R.string.settings_offlineMode_title), style = itemTextStyle)
                Spacer(modifier = Modifier.width(16.dp))
                Switch(
                    modifier = Modifier.padding(start = 10.dp),
                    checked = isOfflineMode,
                    onCheckedChange = { onOfflineModeToggle() },
                    enabled = true
                )
            }
        }
    }
}

@Composable
fun UserHead(
    id: String,
    firstName: String,
    lastName: String,
    imageUrl: String?,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    textStyle: TextStyle = MaterialTheme.typography.labelMedium,
) {
    AnimatedVisibility(visible = !imageUrl.isNullOrBlank()) {
        AsyncImage(
            model = imageUrl,
            modifier = modifier
                .size(size)
                .clip(CircleShape),
            contentScale = ContentScale.Crop,
            placeholder = painterResource(id = R.drawable.placeholder_album),
            error = painterResource(id = R.drawable.placeholder_album),
            contentDescription = "user avatar image",
        )
    }

    AnimatedVisibility(visible = imageUrl.isNullOrBlank()) {
        Box(modifier.size(size), contentAlignment = Alignment.Center) {
            val color = remember(id, firstName, lastName) {
                val name = listOf(firstName, lastName)
                    .joinToString(separator = "")
                    .uppercase()
                Color("$id / $name".toHslColor())
            }
            val initials = (firstName.take(1) + lastName.take(1)).uppercase()
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(SolidColor(color))
            }
            Text(text = initials, style = textStyle, color = Color.White)
        }
    }
}

@Composable
fun UserInfoSection(
    modifier: Modifier = Modifier,
    user: User
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.wrapContentHeight()
        ) {
            UserInfoTextWithTitle(title = R.string.settings_userInfo_username, subtitle = user.username)
            if (user.fullNamePublic == 1) {
                UserInfoTextWithTitle(title = R.string.settings_userInfo_fullName, subtitle = user.fullName)
            }
            UserInfoTextWithTitle(title = R.string.settings_userInfo_email, subtitle = user.email)
            UserInfoTextWithTitle(title = R.string.settings_userInfo_website, subtitle = user.website)
            UserInfoTextWithTitle(title = R.string.settings_userInfo_city, subtitle = user.city)
            UserInfoTextWithTitle(title = R.string.settings_userInfo_state, subtitle = user.state)
            UserInfoTextWithTitle(title = R.string.settings_userInfo_id,
                subtitle = if (!user.isError()) user.id else stringResource(id = R.string.error_user_fetch))
        }
    }
}

@Composable
private fun UserInfoTextWithTitle(@StringRes title: Int, subtitle: String?) {
    subtitle?.let {
        if (it.isNotBlank()) {
            TextWithOverline(title = title, subtitle = it)
        }
    }
}

@Composable @Preview
fun PreviewDrawer() {
    MainDrawer(
        //modifier = Modifier.weight(1f),
        user = User.mockUser(),
        versionInfo = "0.666-beta (666)",
        hideDonationButtons = false,
        currentItem = drawerItems[1],
        donateButton = {
            DonateButtonPreview()
        },
        onItemClick = { }
    )
}
