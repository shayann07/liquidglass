package com.wexpa.liquidglass.material3

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * An app takes a dialog away by setting to null what the dialog shows: `if (name != null) AlertDialog { Text(name!!) }`. Its content must not be composed
 * again after that, as it is not in Material's own dialog.
 */
@OptIn(ExperimentalTestApi::class)
class GlassGoneContentTest {
    private fun goes(content: @Composable (name: () -> String?) -> Unit) = runComposeUiTest {
        var name by mutableStateOf<String?>("Io")
        setContent { MaterialTheme { Scaffold { _ -> Box(Modifier.fillMaxSize()) { content { name } } } } }
        // A tab bar has its labels twice, for the ink of either side of the selection.
        fun shown(moon: String): Boolean { waitForIdle(); return onAllNodesWithText(moon).fetchSemanticsNodes().isNotEmpty() }
        for (moon in listOf("Io", "Europa")) {
            name = moon
            assertTrue(shown(moon), "$moon is not there")
            name = null
            assertFalse(shown(moon), "$moon is still there")
        }
    }

    @Test fun aDialog() = goes { name -> if (name() != null) AlertDialog({}, { Text("OK") }, title = { Text(name()!!) }) }
    @Test fun aMenu() = goes { name -> Box { DropdownMenu(name() != null, {}) { Text(name()!!) } } }
    @Test fun aTabBar() = goes { name -> if (name() != null) NavigationBar { NavigationBarItem(true, {}, { Text(name()!!) }) } }
    @Test fun aSheet() = goes { name -> if (name() != null) ModalBottomSheet({}) { Text(name()!!) } }
    @Test fun aSegmentedButton() = goes { name -> if (name() != null) SingleChoiceSegmentedButtonRow { SegmentedButton(true, {}, androidx.compose.material3.SegmentedButtonDefaults.itemShape(0, 1)) { Text(name()!!) } } }
}
