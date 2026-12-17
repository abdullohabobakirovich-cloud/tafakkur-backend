package com.tafakkur.backend.config

import com.tafakkur.backend.common.ApiException
import org.springframework.stereotype.Service
import org.springframework.web.multipart.MultipartFile
import java.nio.file.Files
import java.nio.file.Path
import java.util.UUID

@Service
class StorageService(private val props: StorageProperties) {
    fun store(file: MultipartFile, prefix: String = "file"): String {
        val ext = file.originalFilename?.substringAfterLast('.', "")?.take(8)?.ifBlank { "bin" }
        val key = "${prefix}_${UUID.randomUUID()}.$ext"
        storeBytes(key, file.bytes)
        return key
    }

    fun storeBytes(key: String, bytes: ByteArray): String {
        val path = pathOf(key)
        Files.createDirectories(path.parent)
        Files.write(path, bytes)
        return key
    }

    /** Faqat storage ichidagi yo'llarga ruxsat beradi (path traversal himoyasi). */
    fun pathOf(key: String): Path {
        val root = Path.of(props.localPath).toAbsolutePath().normalize()
        val resolved = root.resolve(key).normalize()
        if (!resolved.startsWith(root)) {
            throw ApiException.forbidden("Fayl kaliti noto'g'ri")
        }
        return resolved
    }
}
