import org.jetbrains.intellij.platform.gradle.TestFrameworkType

plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jetbrains.intellij.platform")
}

group = providers.gradleProperty("pluginGroup").get()
version = providers.gradleProperty("pluginVersion").get()

kotlin {
    jvmToolchain(21)
}

dependencies {
    testImplementation("junit:junit:4.13.2")

    intellijPlatform {
        // An installed IDE may be built against instead of a downloaded one:
        // ./gradlew build -PplatformLocalPath="/path/to/PhpStorm"
        val localPath = providers.gradleProperty("platformLocalPath")

        if (localPath.isPresent) {
            local(localPath.get())
        } else {
            phpstorm(providers.gradleProperty("platformVersion"))
        }

        // The reducers are PHP, and what they refer to is asked of the plugin
        // that knows the classes of a project
        bundledPlugin("com.jetbrains.php")

        testFramework(TestFrameworkType.Platform)
    }
}

intellijPlatform {
    pluginConfiguration {
        ideaVersion {
            sinceBuild = providers.gradleProperty("pluginSinceBuild")
            // Nothing the plugin relies on is scheduled for removal, so it is
            // not tied to the versions known at the time of the release
            untilBuild = provider { null }
        }
    }

    publishing {
        token = providers.environmentVariable("PUBLISH_TOKEN")
    }
}

tasks.test {
    // A build server has no screen, so the tests are run with none anywhere:
    // what passes on a desktop is to pass there as well
    systemProperty("java.awt.headless", "true")
}
