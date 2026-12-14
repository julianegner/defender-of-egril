@file:OptIn(org.jetbrains.compose.resources.InternalResourceApi::class)

package de.egril.defender.ui.infopage

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.hyperether.resources.stringResource
import de.egril.defender.ui.ScrollableColumnWithScrollbar
import defender_of_egril.composeapp.generated.resources.*
import kotlinx.coroutines.launch

/**
 * Composable displaying installation instructions for all platforms
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun InstallationInfo(scrollState: ScrollState = rememberScrollState()) {
    val scope = rememberCoroutineScope()
    val windowsRequester = remember { BringIntoViewRequester() }
    val androidRequester = remember { BringIntoViewRequester() }
    val iosRequester = remember { BringIntoViewRequester() }
    val linuxRequester = remember { BringIntoViewRequester() }
    val macosRequester = remember { BringIntoViewRequester() }
    val webRequester = remember { BringIntoViewRequester() }
    val steamDeckRequester = remember { BringIntoViewRequester() }

    SelectionContainer {
        ScrollableColumnWithScrollbar(
            scrollState = scrollState,
            modifier = Modifier.fillMaxWidth(),
        ) {
            // Header
            Text(
                text = stringResource(Res.string.installation_info_title),
                style = MaterialTheme.typography.headlineLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                color = MaterialTheme.colorScheme.onBackground,
            )

            // Table of contents with links to each platform section
            InstallationTableOfContents(
                entries =
                    listOf(
                        stringResource(Res.string.installation_windows_title) to windowsRequester,
                        stringResource(Res.string.installation_android_title) to androidRequester,
                        stringResource(Res.string.installation_ios_title) to iosRequester,
                        stringResource(Res.string.installation_linux_title) to linuxRequester,
                        stringResource(Res.string.installation_macos_title) to macosRequester,
                        stringResource(Res.string.installation_web_title) to webRequester,
                        stringResource(Res.string.installation_steam_deck_title) to steamDeckRequester,
                    ),
                onEntryClick = { requester -> scope.launch { requester.bringIntoView() } },
            )

            // Scrollable content
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth(),
            ) {
                // Windows Section
                PlatformSection(
                    title = stringResource(Res.string.installation_windows_title),
                    requester = windowsRequester,
                    content = {
                        InstallationStep(stringResource(Res.string.installation_windows_step1))
                        InstallationStep(stringResource(Res.string.installation_windows_step2))
                        InstallationStep(stringResource(Res.string.installation_windows_step3))
                        InstallationSubStep(stringResource(Res.string.installation_windows_step3a))
                        InstallationSubStep(stringResource(Res.string.installation_windows_step3b))
                        InstallationNote(stringResource(Res.string.installation_windows_note))
                    },
                )

                Spacer(modifier = Modifier.height(20.dp))

                // Android Section
                PlatformSection(
                    title = stringResource(Res.string.installation_android_title),
                    requester = androidRequester,
                    content = {
                        PlayStoreInfo()
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = stringResource(Res.string.download_info_sideload_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                        InstallationStep(stringResource(Res.string.installation_android_step1))
                        InstallationSubStep(stringResource(Res.string.installation_android_step1a))
                        InstallationSubStep(stringResource(Res.string.installation_android_step1b))
                        InstallationStep(stringResource(Res.string.installation_android_step2))
                        InstallationStep(stringResource(Res.string.installation_android_step3))
                        InstallationStep(stringResource(Res.string.installation_android_step4))
                        InstallationNote(stringResource(Res.string.installation_android_note))
                    },
                )

                Spacer(modifier = Modifier.height(20.dp))

                // iOS Section
                PlatformSection(
                    title = stringResource(Res.string.installation_ios_title),
                    requester = iosRequester,
                    content = {
                        InstallationStep(stringResource(Res.string.installation_ios_step1))
                        InstallationStep(stringResource(Res.string.installation_ios_step2))
                    },
                )

                Spacer(modifier = Modifier.height(20.dp))

                // Linux Section
                PlatformSection(
                    title = stringResource(Res.string.installation_linux_title),
                    requester = linuxRequester,
                    content = {
                        LinuxPackageManagerInstallInfo()
                        Spacer(modifier = Modifier.height(12.dp))
                        InstallationStep(stringResource(Res.string.installation_linux_step1))
                        InstallationSubStep(stringResource(Res.string.installation_linux_step1a))
                        InstallationSubStep(stringResource(Res.string.installation_linux_step1b))
                        InstallationStep(stringResource(Res.string.installation_linux_step2))
                        InstallationSubStep(stringResource(Res.string.installation_linux_step2a))
                        InstallationSubStep(stringResource(Res.string.installation_linux_step2b))
                        InstallationStep(stringResource(Res.string.installation_linux_step3))
                    },
                )

                Spacer(modifier = Modifier.height(20.dp))

                // macOS Section
                PlatformSection(
                    title = stringResource(Res.string.installation_macos_title),
                    requester = macosRequester,
                    content = {
                        InstallationStep(stringResource(Res.string.installation_macos_step1))
                        InstallationStep(stringResource(Res.string.installation_macos_step2))
                        InstallationStep(stringResource(Res.string.installation_macos_step3))
                        InstallationNote(stringResource(Res.string.installation_macos_note))
                    },
                )

                Spacer(modifier = Modifier.height(20.dp))

                // Web/Browser Section
                PlatformSection(
                    title = stringResource(Res.string.installation_web_title),
                    requester = webRequester,
                    content = {
                        InstallationStep(stringResource(Res.string.installation_web_step1))
                        InstallationStep(stringResource(Res.string.installation_web_step2))
                    },
                )

                Spacer(modifier = Modifier.height(20.dp))

                // Steam Deck Section
                PlatformSection(
                    title = stringResource(Res.string.installation_steam_deck_title),
                    requester = steamDeckRequester,
                    content = {
                        InstallationStep(stringResource(Res.string.installation_steam_deck_step1))
                        InstallationStep(stringResource(Res.string.installation_steam_deck_step2))
                        InstallationStep(stringResource(Res.string.installation_steam_deck_step3))
                        InstallationStep(stringResource(Res.string.installation_steam_deck_step4))
                        InstallationStep(stringResource(Res.string.installation_steam_deck_step5))
                        InstallationStep(stringResource(Res.string.installation_steam_deck_step6))
                        InstallationStep(stringResource(Res.string.installation_steam_deck_step7))
                        InstallationNote(stringResource(Res.string.installation_steam_deck_note))
                    },
                )

                Spacer(modifier = Modifier.height(20.dp))

                // Link to detailed documentation
                Text(
                    text = stringResource(Res.string.installation_details_link),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                )
            }
        }
    }
}

@Composable
fun LinuxPackageManagerInstallInfo() {
    Text(
        text = stringResource(Res.string.installation_linux_package_managers_title),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(bottom = 8.dp),
    )
    InstallationStep(stringResource(Res.string.installation_linux_snapstore_step))
    CommandText(stringResource(Res.string.installation_linux_snapstore_command))

    Spacer(modifier = Modifier.height(8.dp))

    InstallationStep(stringResource(Res.string.installation_linux_apt_step))
    InstallationSubStep(stringResource(Res.string.installation_linux_apt_setup_label))
    CommandText(stringResource(Res.string.installation_linux_apt_setup_command))
    InstallationSubStep(stringResource(Res.string.installation_linux_apt_install_label))
    CommandText(stringResource(Res.string.installation_linux_apt_install_command))
}

@Composable
private fun InstallationTableOfContents(
    entries: List<Pair<String, BringIntoViewRequester>>,
    onEntryClick: (BringIntoViewRequester) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
    ) {
        Text(
            text = stringResource(Res.string.installation_toc_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(bottom = 4.dp),
        )
        entries.forEach { (title, requester) ->
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                textDecoration = TextDecoration.Underline,
                modifier =
                    Modifier
                        .padding(start = 16.dp, bottom = 2.dp)
                        .clickable { onEntryClick(requester) },
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PlatformSection(
    title: String,
    requester: BringIntoViewRequester,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().bringIntoViewRequester(requester),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(bottom = 8.dp),
        )

        content()
    }
}

@Composable
private fun InstallationStep(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(bottom = 4.dp),
    )
}

@Composable
private fun InstallationSubStep(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(start = 16.dp, bottom = 4.dp),
    )
}

@Composable
private fun InstallationNote(text: String) {
    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
        colors =
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
            ),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(12.dp),
        )
    }
}

@Composable
private fun CommandText(text: String) {
    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
        colors =
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
            ),
    ) {
        Text(
            text = text,
            style =
                MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(12.dp),
        )
    }
}

/**
 * Platform-specific impressum section
 * Implemented only for WASM platform
 */
@Composable
fun ImpressumSection() {
    // Only show impressum if the compile flag is set
    if (!de.egril.defender.WithImpressum.withImpressum) {
        return
    }

    val uriHandler = LocalUriHandler.current

    Spacer(modifier = Modifier.height(20.dp))

    Column(
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = de.egril.defender.ui.ImpressumConstants.IMPRESSUM_TITLE,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(bottom = 8.dp),
        )

        // Impressum content
        Column(
            modifier =
                Modifier
                    .padding(12.dp)
                    .fillMaxWidth(),
        ) {
            Text(
                text =
                    buildString {
                        append(de.egril.defender.ui.ImpressumConstants.IMPRESSUM_NAME)
                        append("\n")
                        append(de.egril.defender.ui.ImpressumConstants.IMPRESSUM_STREET)
                        append("\n")
                        append(de.egril.defender.ui.ImpressumConstants.IMPRESSUM_POSTAL_CODE)
                        append(" ")
                        append(de.egril.defender.ui.ImpressumConstants.IMPRESSUM_CITY)
                        append("\n")
                        append(de.egril.defender.ui.ImpressumConstants.IMPRESSUM_COUNTRY)
                    },
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(bottom = 4.dp),
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = de.egril.defender.ui.ImpressumConstants.IMPRESSUM_EMAIL_LABEL,
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    text = de.egril.defender.ui.ImpressumConstants.IMPRESSUM_EMAIL,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    textDecoration = TextDecoration.Underline,
                    modifier =
                        Modifier.clickable {
                            uriHandler.openUri("mailto:${de.egril.defender.ui.ImpressumConstants.IMPRESSUM_EMAIL}")
                        },
                )
            }
        }
    }
}
