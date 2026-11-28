package com.example.utils

enum class PasswordStrengthLevel(val label: String, val fraction: Float) {
    EMPTY("", 0f),
    WEAK("Weak", 0.33f),
    FAIR("Fair", 0.66f),
    STRONG("Strong", 1f)
}

object PasswordStrength {
    fun evaluate(password: String): PasswordStrengthLevel {
        if (password.isEmpty()) return PasswordStrengthLevel.EMPTY
        var score = 0
        if (password.length >= 6) score++
        if (password.length >= 10) score++
        if (password.any { it.isUpperCase() } && password.any { it.isLowerCase() }) score++
        if (password.any { it.isDigit() }) score++
        if (password.any { !it.isLetterOrDigit() }) score++

        return when {
            password.length < 6 || score <= 1 -> PasswordStrengthLevel.WEAK
            score <= 3 -> PasswordStrengthLevel.FAIR
            else -> PasswordStrengthLevel.STRONG
        }
    }
}
