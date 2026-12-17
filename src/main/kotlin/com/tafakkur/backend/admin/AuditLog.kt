package com.tafakkur.backend.admin

import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "audit_logs")
class AuditLog(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long = 0,

    @Column(name = "admin_id", nullable = false)
    var adminId: UUID = UUID(0, 0),

    @Column(nullable = false)
    var action: String = "",

    @Column(nullable = false)
    var entity: String = "",

    @Column(name = "entity_id")
    var entityId: String? = null,

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    var details: MutableMap<String, Any> = mutableMapOf(),

    @Column(name = "created_at", nullable = false, updatable = false)
    var createdAt: Instant = Instant.now()
)

@Repository
interface AuditLogRepository : JpaRepository<AuditLog, Long> {
    fun findAllByOrderByCreatedAtDesc(pageable: Pageable): List<AuditLog>
}
