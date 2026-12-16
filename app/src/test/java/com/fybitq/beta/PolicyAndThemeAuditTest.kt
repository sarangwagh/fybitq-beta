package com.fybitq.beta

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

class PolicyAndThemeAuditTest {

    private fun resolveProjectRoot(): File {
        var dir: File? = File(System.getProperty("user.dir") ?: ".").canonicalFile
        while (dir != null) {
            if (File(dir, "settings.gradle.kts").exists() && File(dir, "app/src/main/AndroidManifest.xml").exists()) {
                return dir
            }
            dir = dir.parentFile
        }
        error("Could not locate project root from user.dir=${System.getProperty("user.dir")}")
    }

    @Test
    fun zeroGradientsOrShadersExistInAnyMainResourcesOrKotlinSources() {
        val root = resolveProjectRoot()
        val forbiddenPatterns = listOf(
            "<gradient",
            "LinearGradient",
            "RadialGradient",
            "SweepGradient",
            "Shader"
        )

        val resFiles = File(root, "app/src/main/res")
            .walkTopDown()
            .filter { it.isFile && it.extension.equals("xml", ignoreCase = true) }
            .toList()
        val ktFiles = File(root, "app/src/main/java")
            .walkTopDown()
            .filter { it.isFile && it.extension.equals("kt", ignoreCase = true) }
            .toList()

        assertTrue("Expected XML resource files", resFiles.isNotEmpty())
        assertTrue("Expected Kotlin source files", ktFiles.isNotEmpty())

        val violations = mutableListOf<String>()
        for (file in resFiles + ktFiles) {
            val content = file.readText()
            for (pattern in forbiddenPatterns) {
                if (content.contains(pattern)) {
                    violations.add("${file.relativeTo(root).path} contains '$pattern'")
                }
            }
        }

        assertTrue("Gradient/Shader policy violations:\n${violations.joinToString("\n")}", violations.isEmpty())
    }

    @Test
    fun manifestHasNoNetworkPermissionsAndSecuresQuickAddAndWidgetServices() {
        val root = resolveProjectRoot()
        val manifestFile = File(root, "app/src/main/AndroidManifest.xml")
        assertTrue(manifestFile.exists())

        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(manifestFile)
        doc.documentElement.normalize()

        val permissions = doc.getElementsByTagName("uses-permission")
        for (i in 0 until permissions.length) {
            val el = permissions.item(i) as Element
            val name = el.getAttribute("android:name")
            assertFalse("Forbidden INTERNET permission found", name == "android.permission.INTERNET")
            assertFalse("Forbidden ACCESS_NETWORK_STATE permission found", name == "android.permission.ACCESS_NETWORK_STATE")
        }

        val activities = doc.getElementsByTagName("activity")
        var quickAddElement: Element? = null
        for (i in 0 until activities.length) {
            val el = activities.item(i) as Element
            if (el.getAttribute("android:name").endsWith("QuickAddTaskActivity")) {
                quickAddElement = el
                break
            }
        }
        assertTrue("QuickAddTaskActivity must be declared in AndroidManifest.xml", quickAddElement != null)
        assertTrue(
            "QuickAddTaskActivity must set android:taskAffinity=\"\"",
            quickAddElement!!.hasAttribute("android:taskAffinity") &&
                quickAddElement.getAttribute("android:taskAffinity") == ""
        )
        assertTrue(
            "QuickAddTaskActivity must set android:excludeFromRecents=\"true\"",
            quickAddElement.getAttribute("android:excludeFromRecents") == "true"
        )
        assertTrue(
            "QuickAddTaskActivity must set android:noHistory=\"true\"",
            quickAddElement.getAttribute("android:noHistory") == "true"
        )

        val services = doc.getElementsByTagName("service")
        val serviceMap = mutableMapOf<String, Element>()
        for (i in 0 until services.length) {
            val el = services.item(i) as Element
            serviceMap[el.getAttribute("android:name")] = el
        }

        val expectedServices = listOf(".widget.HabitWidgetService", ".widget.TaskerWidgetService")
        for (serviceName in expectedServices) {
            val el = serviceMap[serviceName]
            assertTrue("Missing widget service $serviceName", el != null)
            assertTrue(
                "$serviceName must require BIND_REMOTEVIEWS",
                el!!.getAttribute("android:permission") == "android.permission.BIND_REMOTEVIEWS"
            )
            assertTrue(
                "$serviceName must be android:exported=\"false\"",
                el.getAttribute("android:exported") == "false"
            )
        }
    }

    @Test
    fun widgetLayoutsUseStrictlyRemoteViewSafeTags() {
        val root = resolveProjectRoot()
        val allowedTags = setOf(
            "LinearLayout",
            "FrameLayout",
            "RelativeLayout",
            "TextView",
            "ImageView",
            "Button",
            "ListView"
        )

        val widgetLayouts = File(root, "app/src/main/res/layout")
            .listFiles { file -> file.isFile && file.name.startsWith("widget_") && file.extension == "xml" }
            ?.toList()
            .orEmpty()

        assertTrue("Expected widget_*.xml layouts", widgetLayouts.size >= 4)

        val factory = DocumentBuilderFactory.newInstance()
        val violations = mutableListOf<String>()
        for (layout in widgetLayouts) {
            val doc = factory.newDocumentBuilder().parse(layout)
            val allNodes = doc.getElementsByTagName("*")
            for (i in 0 until allNodes.length) {
                val tag = (allNodes.item(i) as Element).tagName
                if (tag !in allowedTags) {
                    violations.add("${layout.name} uses non-RemoteView tag <$tag>")
                }
            }
        }

        assertTrue("Widget RemoteView violations:\n${violations.joinToString("\n")}", violations.isEmpty())
    }

    @Test
    fun buildGradleContainsNoForbiddenThirdPartyHabitStreakGridTaskOrOrmLibraries() {
        val root = resolveProjectRoot()
        val gradleText = File(root, "app/build.gradle.kts").readText().lowercase()

        val forbiddenDependencies = listOf(
            "androidx.room",
            "sqldelight",
            "realm",
            "mpandroidchart",
            "kizitonwose",
            "calendarview",
            "dagger",
            "hilt",
            "koin",
            "retrofit",
            "okhttp"
        )

        val found = forbiddenDependencies.filter { gradleText.contains(it) }
        assertTrue("Forbidden dependencies found in app/build.gradle.kts: $found", found.isEmpty())
    }

    @Test
    fun rootLogoAssetAndGeneratedAppLogoResourcesExistIntact() {
        val root = resolveProjectRoot()
        val rootLogo = File(root, "FybitQ -Beta.png")
        assertTrue("Root FybitQ -Beta.png must exist", rootLogo.exists())
        assertTrue("Root FybitQ -Beta.png must be non-empty", rootLogo.length() > 10_000L)

        val drawableLogo = File(root, "app/src/main/res/drawable-nodpi/ic_fybitq_beta_logo.png")
        assertTrue("Drawable logo ic_fybitq_beta_logo.png must exist", drawableLogo.exists() && drawableLogo.length() > 0L)

        val densities = listOf("mdpi", "hdpi", "xhdpi", "xxhdpi", "xxxhdpi")
        for (density in densities) {
            val launcher = File(root, "app/src/main/res/mipmap-$density/ic_launcher.png")
            val round = File(root, "app/src/main/res/mipmap-$density/ic_launcher_round.png")
            assertTrue("Missing mipmap-$density/ic_launcher.png", launcher.exists() && launcher.length() > 0L)
            assertTrue("Missing mipmap-$density/ic_launcher_round.png", round.exists() && round.length() > 0L)
        }
    }
}
