package dev.anilbeesetti.nextplayer.settings.screens.player

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import dev.anilbeesetti.nextplayer.core.model.ControlButton
import dev.anilbeesetti.nextplayer.core.model.moved
import dev.anilbeesetti.nextplayer.core.model.toggled
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.NextDialog
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.core.ui.extensions.labelRes

/**
 * Picks the buttons under the player's seek bar: ticked ones show in the listed order, which the
 * arrows change; unticked ones wait at the end of the list.
 */
@Composable
internal fun ControlBarButtonsDialog(
    buttons: List<ControlButton>,
    onChange: (List<ControlButton>) -> Unit,
    onDismiss: () -> Unit,
) {
    val listed = buttons + ControlButton.entries.filterNot { it in buttons }
    NextDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.control_bar_buttons)) },
        content = {
            LazyColumn {
                items(
                    items = listed,
                    key = { it.name },
                ) { button ->
                    val shown = button in buttons
                    val index = buttons.indexOf(button)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .toggleable(
                                value = shown,
                                role = Role.Checkbox,
                                onValueChange = { onChange(buttons.toggled(button)) },
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = shown,
                            onCheckedChange = null,
                        )
                        Text(
                            text = stringResource(button.labelRes),
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            enabled = shown && index > 0,
                            onClick = {
                                onChange(
                                    buttons.moved(
                                        button,
                                        -1,
                                    ),
                                )
                            },
                        ) {
                            Icon(
                                imageVector = NextIcons.ArrowUpward,
                                contentDescription = stringResource(R.string.move_up),
                            )
                        }
                        IconButton(
                            enabled = shown && index < buttons.lastIndex,
                            onClick = {
                                onChange(
                                    buttons.moved(
                                        button,
                                        1,
                                    ),
                                )
                            },
                        ) {
                            Icon(
                                imageVector = NextIcons.ArrowDownward,
                                contentDescription = stringResource(R.string.move_down),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(text = stringResource(R.string.done)) }
        },
        dismissButton = {
            TextButton(onClick = { onChange(ControlButton.DEFAULTS) }) {
                Text(text = stringResource(R.string.reset))
            }
        },
    )
}
