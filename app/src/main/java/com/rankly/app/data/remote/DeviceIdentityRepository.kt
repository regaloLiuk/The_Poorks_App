package com.rankly.app.data.remote

import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

class DeviceIdentityRepository {
    private val client get() = SupabaseClientProvider.requireClient()

    suspend fun currentDeviceId(): String {
        val result = client.postgrest.rpc("current_device_id").decodeAs<JsonElement>()
        val deviceId = when (result) {
            JsonNull -> null
            is JsonPrimitive -> result.contentOrNull
            else -> null
        }
        return requireNotNull(deviceId)
            .takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Questa sessione del dispositivo non è più attiva.")
    }

    suspend fun registerRecoveryCode(codeHash: String) {
        val registered = client.postgrest.rpc(
            function = "register_device_recovery_code",
            parameters = buildJsonObject { put("p_code_hash", codeHash) }
        ).decodeAs<Boolean>()
        check(registered) { "Impossibile salvare il codice di recupero." }
    }

    suspend fun restoreDeviceIdentity(codeHash: String): String =
        client.postgrest.rpc(
            function = "restore_device_identity",
            parameters = buildJsonObject { put("p_code_hash", codeHash) }
        ).decodeAs<String>()
}
