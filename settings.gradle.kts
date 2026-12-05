pluginManagement {
    repositories {
        if (System.getenv("GITHUB_ACTIONS") != "true") maven("https://maven.aliyun.com/repository/google")
        if (System.getenv("GITHUB_ACTIONS") != "true") maven("https://maven.aliyun.com/repository/public")
        if (System.getenv("GITHUB_ACTIONS") != "true") maven("https://maven.aliyun.com/repository/gradle-plugin")
        google(); mavenCentral(); gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        exclusiveContent { forRepository { maven("https://jitpack.io") }; filter { includeGroup("com.github.QWEA0") } };
        if (System.getenv("GITHUB_ACTIONS") != "true") maven("https://maven.aliyun.com/repository/google")
        if (System.getenv("GITHUB_ACTIONS") != "true") maven("https://maven.aliyun.com/repository/public")
        google(); mavenCentral()
    }
}
rootProject.name = "CommunityCompose"
include(":app")
