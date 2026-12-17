package com.tafakkur.backend.config

import com.tafakkur.backend.common.ApiException
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.nio.file.Files

@RestController
@RequestMapping("/api/v1/files")
class FileController(
    private val storage: StorageService,
    private val access: FileAccessService
) {
    // Kalit ichida '/' bo'lishi mumkin (masalan books/kitob.pdf), shuning uchun catch-all ishlatamiz.
    @GetMapping("/{*key}")
    fun serve(
        @PathVariable key: String,
        @RequestParam exp: Long,
        @RequestParam sig: String
    ): ResponseEntity<ByteArray> {
        val fileKey = key.trimStart('/')
        if (!access.valid(fileKey, exp, sig)) throw ApiException.unauthorized("LINK_EXPIRED", "Havola muddati tugagan")
        val path = storage.pathOf(fileKey)
        if (!Files.exists(path)) throw ApiException.notFound("FILE_NOT_FOUND", "Fayl topilmadi")

        val type = when (path.fileName.toString().substringAfterLast('.', "").lowercase()) {
            "pdf" -> MediaType.APPLICATION_PDF
            "mp3", "m4a", "wav", "aac" -> MediaType.parseMediaType("audio/mpeg")
            "mp4", "mkv", "webm" -> MediaType.parseMediaType("video/mp4")
            "jpg", "jpeg" -> MediaType.IMAGE_JPEG
            "png" -> MediaType.IMAGE_PNG
            "webp" -> MediaType.parseMediaType("image/webp")
            else -> MediaType.APPLICATION_OCTET_STREAM
        }
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_TYPE, type.toString())
            .header(HttpHeaders.CACHE_CONTROL, "private, max-age=3600")
            .body(Files.readAllBytes(path))
    }
}
