package de.egril.defender.ui.infopage

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

class InstallationTableOfContentsTest {
    private val languageFiles =
        listOf(
            "values/strings.xml",
            "values-de/strings.xml",
            "values-es/strings.xml",
            "values-fr/strings.xml",
            "values-it/strings.xml",
        )

    @Test
    fun installationInfoRendersTableOfContentsLinkedToSections() {
        val installationInfo =
            File(
                "src/commonMain/kotlin/de/egril/defender/ui/infopage/InstallationInfo.kt",
            ).readText()

        assertTrue(installationInfo.contains("InstallationTableOfContents("))
        assertTrue(installationInfo.contains("Res.string.installation_toc_title"))
        assertTrue(installationInfo.contains("bringIntoViewRequester(requester)"))
        assertTrue(installationInfo.contains("requester.bringIntoView()"))
    }

    @Test
    fun tableOfContentsTitleExistsInAllLanguages() {
        languageFiles.forEach { path ->
            val stringsXml =
                File(
                    "src/commonMain/composeResources/$path",
                ).readText()

            assertTrue(
                stringsXml.contains("<string name=\"installation_toc_title\">"),
                "Missing installation_toc_title in $path",
            )
        }
    }
}
