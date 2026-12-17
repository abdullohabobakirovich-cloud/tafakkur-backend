package com.tafakkur.backend.security

import com.tafakkur.backend.common.ApiException
import org.springframework.security.core.context.SecurityContextHolder
import java.util.UUID

object CurrentUser {
    fun id(): UUID {
        val name = SecurityContextHolder.getContext().authentication?.name
            ?: throw ApiException.unauthorized()
        return runCatching { UUID.fromString(name) }
            .getOrElse { throw ApiException.unauthorized() }
    }
}
