package com.rankly.app.domain

/**
 * Regole dell'account (nickname univoco + password), allineate ai controlli di
 * `supabase/schema.sql` e della PWA (`pwa/src/account.ts`). Il database resta il controllo
 * definitivo (anche per l'unicità del nickname): qui gli errori vengono anticipati nel form.
 */
object AccountRules {
    const val MIN_NICKNAME_LENGTH = 3
    const val MAX_NICKNAME_LENGTH = 30
    const val MIN_PASSWORD_LENGTH = 8
    const val MAX_PASSWORD_LENGTH = 64

    const val NICKNAME_HINT = "Da 3 a 30 caratteri: lettere, numeri, punto, trattino o underscore."

    /** Restituisce il primo errore del nickname oppure null se è valido. */
    fun validateNickname(nickname: String): String? {
        val clean = nickname.trim()
        return when {
            clean.isEmpty() -> "Inserisci il nickname."
            clean.length !in MIN_NICKNAME_LENGTH..MAX_NICKNAME_LENGTH ||
                !clean.all { isAllowedNicknameChar(it) } -> "Nickname non valido. $NICKNAME_HINT"
            else -> null
        }
    }

    /** Valida una nuova password e la sua conferma; restituisce il primo errore oppure null. */
    fun validatePassword(password: String, confirmation: String): String? = when {
        password.length !in MIN_PASSWORD_LENGTH..MAX_PASSWORD_LENGTH ->
            "La password deve avere da $MIN_PASSWORD_LENGTH a $MAX_PASSWORD_LENGTH caratteri."
        password.isBlank() -> "La password non può contenere solo spazi."
        password != confirmation -> "Le password non coincidono."
        else -> null
    }

    /**
     * Filtra il testo digitato nel campo nickname (niente spazi, accenti o simboli): usato anche
     * per proporre un nickname a partire dal nome della versione senza account.
     */
    fun sanitizeNickname(value: String): String =
        value.filter { isAllowedNicknameChar(it) }.take(MAX_NICKNAME_LENGTH)

    private fun isAllowedNicknameChar(char: Char): Boolean =
        char in 'a'..'z' || char in 'A'..'Z' || char in '0'..'9' || char == '.' || char == '_' || char == '-'
}
