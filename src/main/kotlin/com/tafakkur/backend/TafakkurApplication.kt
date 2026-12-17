package com.tafakkur.backend

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication
import org.springframework.data.web.config.EnableSpringDataWebSupport

@SpringBootApplication
// Sahifalash javoblarining JSON tuzilishi barqaror bo'lishi uchun (PageImpl -> PagedModel)
@EnableSpringDataWebSupport(
    pageSerializationMode = EnableSpringDataWebSupport.PageSerializationMode.VIA_DTO
)
class TafakkurApplication

fun main(args: Array<String>) {
    runApplication<TafakkurApplication>(*args)
}
