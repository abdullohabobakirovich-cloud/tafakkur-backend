package com.tafakkur.backend.admin

data class BookRequest(
    val title: String,
    val author: String,
    val description: String? = null,
    val category: String? = null,
    val bookType: String? = null,
    val filmUrl: String? = null,
    val tags: List<String> = emptyList(),
    val isPaid: Boolean = false,
    val priceCoins: Long = 0,
    val premiumOnly: Boolean = false,
    val isPublished: Boolean = true,
    val coverKey: String? = null,
    val pdfKey: String? = null,
    val audioKey: String? = null,
    val filmKey: String? = null,
    val cartoonKey: String? = null
)

data class MediaRequest(
    val coverKey: String? = null,
    val pdfKey: String? = null,
    val audioKey: String? = null,
    val filmKey: String? = null,
    val filmUrl: String? = null,
    val cartoonKey: String? = null,
    val ttsStatus: String? = null
)

data class BulkImportRequest(val books: List<BookRequest>)

data class CoinsGiftRequest(val amount: Long, val reason: String? = null)
data class PremiumGiftRequest(val days: Int)
data class BlockRequest(val blocked: Boolean)
data class PrizeRequest(
    val title: String,
    val description: String? = null,
    val requiredReferrals: Int,
    val stock: Int = 0,
    val imageKey: String? = null,
    val isActive: Boolean = true
)
data class CreateAdminRequest(val phone: String, val password: String, val fullName: String)

data class QuizQuestionRequest(
    val prompt: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String? = null
)

data class QuizRequest(
    val title: String? = null,
    val passingScore: Int = 100,
    val isActive: Boolean = true,
    val questions: List<QuizQuestionRequest> = emptyList()
)
