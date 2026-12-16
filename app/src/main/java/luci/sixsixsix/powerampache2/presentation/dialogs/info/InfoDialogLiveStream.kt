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
package luci.sixsixsix.powerampache2.presentation.dialogs.info

import luci.sixsixsix.powerampache2.presentation.dialogs.info.components.InfoDialogLink
import luci.sixsixsix.powerampache2.presentation.dialogs.info.components.InfoDialogTextHorizontal
import luci.sixsixsix.powerampache2.presentation.models.LiveStreamUI
import luci.sixsixsix.powerampache2.presentation.models.infoRows
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import luci.sixsixsix.powerampache2.R

/**
 * What the server knows about a station: its name, its codec, its address, its catalog and the link to
 * its site. The server sends no picture and nothing else for a station.
 */
@Composable
fun InfoDialogLiveStream(stream: LiveStreamUI, onDismissRequest: () -> Unit) {
    val codecLabel = stringResource(id = R.string.live_stream_codec)
    val addressLabel = stringResource(id = R.string.live_stream_address)
    val catalogLabel = stringResource(id = R.string.live_stream_catalog)
    val websiteLabel = stringResource(id = R.string.live_stream_website)
    InfoDialogBase(onDismissRequest) {
        InfoDialogTextHorizontal(stream.title, "")
        HorizontalDivider(modifier = Modifier.fillMaxWidth().padding(vertical = dimensionResource(R.dimen.dialogInfo_padding_divider_vertical)))
        if (stream.details.isNotBlank()) InfoDialogTextHorizontal(stream.details, "")
        if (stream.stream.siteUrl.isNotBlank()) InfoDialogLink(websiteLabel, stream.stream.siteUrl)
        stream.infoRows(codecLabel, addressLabel, catalogLabel).forEach { (label, value) ->
            InfoDialogTextHorizontal(label, value)
        }
    }
}
