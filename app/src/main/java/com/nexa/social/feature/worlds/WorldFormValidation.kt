package com.nexa.social.feature.worlds

/** Match the actual constraints on public.nexa_worlds. */
internal object WorldFormValidation {
    const val NAME_MAX = 100
    const val DESCRIPTION_MAX = 3000
    const val RULE_MAX = 180
    const val MAX_RULES = 12

    fun nameError(name: String): String? = when {
        name.trim().length < 3 -> "اسم العالم يجب أن يحتوي على 3 أحرف على الأقل"
        name.trim().length > NAME_MAX -> "اسم العالم طويل جدًا"
        else -> null
    }

    fun descriptionError(description: String): String? =
        if (description.length > DESCRIPTION_MAX) "الوصف يتجاوز 3000 حرف" else null

    fun parseRules(input: String): List<String> =
        input.lineSequence().map { it.trim().removePrefix("•").trim() }
            .filter { it.isNotBlank() }.distinct().toList()

    fun rulesError(input: String): String? {
        val rules = parseRules(input)
        return when {
            rules.size > MAX_RULES -> "يمكنك كتابة حتى 12 قاعدة"
            rules.any { it.length > RULE_MAX } -> "يجب ألا تزيد القاعدة الواحدة على 180 حرفًا"
            else -> null
        }
    }

    fun canSubmit(name: String, description: String, rules: String): Boolean =
        nameError(name) == null && descriptionError(description) == null &&
            rulesError(rules) == null
}
