package vector2d

import java.io.File

/**
 * Ищет файл игры на десктопе, когда стандартное чтение ресурсов Compose его не нашло
 * (например, среда запуска не копирует composeResources). Места поиска по порядку:
 * папка composeResources/files проекта (от текущей папки и выше), ресурсы в classpath.
 */
fun jvmFindAsset(path: String): ByteArray? {
    val folders = listOf(
        "app/src/commonMain/composeResources/files",
        "src/commonMain/composeResources/files",
        "composeResources/files",
        "files"
    )
    var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
    repeat(4) {
        if (dir != null) {
            for (folder in folders) {
                val file = File(File(dir, folder), path)
                if (file.isFile) return file.readBytes()
            }
            dir = dir?.parentFile
        }
    }
    val loader = Thread.currentThread().contextClassLoader ?: ClassLoader.getSystemClassLoader()
    for (name in listOf("files/$path", "composeResources/vector2d.app.resources/files/$path", path)) {
        loader.getResourceAsStream(name)?.use { return it.readBytes() }
    }
    return null
}
