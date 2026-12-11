/**
 * Copyright (C) 2026  Antonio Tari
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
package luci.sixsixsix.powerampache2.presentation.common

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Generic sort-option dropdown, shared by Albums, Artists and Playlists.
 * The label lambda localizes each option; the options list is usually the
 * enum's entries.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> SortDropdownMenu(
    modifier: Modifier = Modifier,
    currentSelection: T,
    options: List<T>,
    label: @Composable (T) -> String,
    expanded: Boolean,
    onSelection: (T) -> Unit,
    onDismissMenu: () -> Unit,
    onExpandedChange: (Boolean) -> Unit
) {
    val icon = if (expanded) { Icons.Filled.KeyboardArrowUp } else { Icons.Filled.KeyboardArrowDown }

    ExposedDropdownMenuBox(
        modifier = modifier,
        expanded = expanded,
        onExpandedChange = { onExpandedChange(!expanded) }
    ) {
        DropdownMenuItem(
            modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
            text = { Text(label(currentSelection), maxLines = 1) },
            onClick = {
                if (expanded) onDismissMenu() else onExpandedChange(true)
            },
            trailingIcon = { Icon(icon, contentDescription = "", tint = MaterialTheme.colorScheme.primary) }
        )

        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = onDismissMenu
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(label(option)) },
                    onClick = {
                        if (option != currentSelection) onSelection(option)
                        onDismissMenu()
                    }
                )
            }
        }
    }
}
