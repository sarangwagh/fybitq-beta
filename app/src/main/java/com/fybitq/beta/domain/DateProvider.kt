package com.fybitq.beta.domain

import java.time.LocalDate

interface DateProvider {
    fun today(): LocalDate
    fun nowMillis(): Long
}

class SystemDateProvider : DateProvider {
    override fun today(): LocalDate = LocalDate.now()

    override fun nowMillis(): Long = System.currentTimeMillis()
}
