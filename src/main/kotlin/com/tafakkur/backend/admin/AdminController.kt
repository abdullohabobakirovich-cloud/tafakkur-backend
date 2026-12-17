package com.tafakkur.backend.admin

import jakarta.validation.Valid
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.multipart.MultipartFile
import java.util.UUID

@RestController
@RequestMapping("/api/v1/admin")
class AdminController(private val service: AdminService) {

    @GetMapping("/stats")
    fun stats() = service.stats()

    // Kitoblar
    @PostMapping("/books")
    fun createBook(@Valid @RequestBody req: BookRequest) = service.createBook(req)

    @PostMapping("/books/import")
    fun bulkImport(@RequestBody req: BulkImportRequest) = service.bulkImport(req)

    @PutMapping("/books/{id}")
    fun updateBook(@PathVariable id: UUID, @RequestBody req: BookRequest) = service.updateBook(id, req)

    @DeleteMapping("/books/{id}")
    fun deleteBook(@PathVariable id: UUID) = service.deleteBook(id)

    @PatchMapping("/books/{id}/media")
    fun updateMedia(@PathVariable id: UUID, @RequestBody req: MediaRequest) = service.updateMedia(id, req)

    /** kind: cover | pdf | audio | film | cartoon — faylni yuklaydi va kitobga biriktiradi. */
    @PostMapping("/books/{id}/upload/{kind}")
    fun uploadMedia(
        @PathVariable id: UUID,
        @PathVariable kind: String,
        @RequestParam("file") file: MultipartFile
    ) = service.uploadMedia(id, kind, file)

    // Kitob testi (sertifikat uchun)
    @PutMapping("/books/{id}/quiz")
    fun saveQuiz(@PathVariable id: UUID, @RequestBody req: QuizRequest) = service.saveQuiz(id, req)

    @GetMapping("/books/{id}/quiz")
    fun quiz(@PathVariable id: UUID) = service.quiz(id)

    @DeleteMapping("/books/{id}/quiz")
    fun deleteQuiz(@PathVariable id: UUID) = service.deleteQuiz(id)

    // Foydalanuvchilar
    @GetMapping("/users")
    fun users(
        @RequestParam(required = false) q: String?,
        @RequestParam(required = false) blocked: Boolean?,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int
    ) = service.listUsers(q, blocked, page, size)

    @PatchMapping("/users/{publicId}/block")
    fun block(@PathVariable publicId: Int, @RequestBody req: BlockRequest) = service.blockUser(publicId, req)

    @PostMapping("/users/{publicId}/coins-gift")
    fun giftCoins(@PathVariable publicId: Int, @RequestBody req: CoinsGiftRequest) = service.giftCoins(publicId, req)

    @PostMapping("/users/{publicId}/premium-gift")
    fun giftPremium(@PathVariable publicId: Int, @RequestBody req: PremiumGiftRequest) = service.giftPremium(publicId, req)

    // Adminlar
    @GetMapping("/admins")
    fun admins() = service.admins()

    @PostMapping("/admins")
    fun createAdmin(@Valid @RequestBody req: CreateAdminRequest) = service.createAdmin(req)

    // Premium planlar
    @PostMapping("/premium-plans")
    fun savePlan(
        @RequestParam code: String,
        @RequestParam name: String,
        @RequestParam priceCoins: Long,
        @RequestParam durationDays: Int,
        @RequestParam(defaultValue = "true") isActive: Boolean
    ) = service.savePlan(code, name, priceCoins, durationDays, isActive)

    // Sovrinlar
    @GetMapping("/prizes")
    fun prizes() = service.listPrizes()

    @PostMapping("/prizes")
    fun savePrize(@RequestBody req: PrizeRequest) = service.savePrize(null, req)

    @PutMapping("/prizes/{id}")
    fun updatePrize(@PathVariable id: UUID, @RequestBody req: PrizeRequest) = service.savePrize(id, req)

    @DeleteMapping("/prizes/{id}")
    fun deletePrize(@PathVariable id: UUID) = service.deletePrize(id)

    // To'lovlar va audit
    @GetMapping("/payments")
    fun payments(
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int
    ) = service.listPayments(page, size)

    @GetMapping("/audit-logs")
    fun audit(
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int
    ) = service.auditLogs(page, size)

    // Fikr/baholarni moderatsiya qilish
    @GetMapping("/reviews")
    fun reviews(
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int
    ) = service.listReviews(page, size)

    @DeleteMapping("/reviews/{id}")
    fun deleteReview(@PathVariable id: UUID) = service.deleteReview(id)
}
