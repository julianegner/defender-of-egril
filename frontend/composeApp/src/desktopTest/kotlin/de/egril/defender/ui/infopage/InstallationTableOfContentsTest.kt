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
    fun installationInfoUsesFloatingTableOfContents() {
        val installationInfo =
            File(
                "src/commonMain/kotlin/de/egril/defender/ui/infopage/InstallationInfo.kt",
            ).readText()
        val floatingToc =
            File(
                "src/commonMain/kotlin/de/egril/defender/ui/infopage/FloatingTableOfContents.kt",
            ).readText()

        assertTrue(installationInfo.contains("FloatingTableOfContentsLayout("))
        assertTrue(floatingToc.contains("Res.string.installation_toc_title"))
        assertTrue(floatingToc.contains("requester.bringIntoView()"))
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
