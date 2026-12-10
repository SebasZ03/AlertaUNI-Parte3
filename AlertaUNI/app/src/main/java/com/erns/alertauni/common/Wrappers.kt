package com.erns.alertauni.common

import android.util.Log
import com.erns.alertauni.data.model.BackendError
import com.erns.alertauni.data.model.BackendException
import io.github.jan.supabase.exceptions.BadRequestRestException
import io.github.jan.supabase.exceptions.NotFoundRestException
import io.github.jan.supabase.exceptions.UnauthorizedRestException
//import io.github.jan.supabase.exceptions.UnauthorizedRestException
import io.github.jan.supabase.functions.FunctionRegion
import io.github.jan.supabase.functions.Functions
import io.ktor.client.call.body
import io.ktor.client.statement.HttpResponse
import io.ktor.http.Headers
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/**
 * Envoltura segura para invocar Edge Functions de Supabase.
 * Centraliza la captura de errores de autorización y parseo de JSON.
 * suspend inline fun <reified T> Functions.safeInvoke(
 */
suspend inline fun <reified T : Any> Functions.safeInvoke(
    function: String,
    body: T,
    region: FunctionRegion = config.defaultRegion,
    headers: Headers = Headers.Empty
): HttpResponse {
    val response = try {
        this.invoke(function, body, region, headers)
    } catch (e: BadRequestRestException) {
        throw parseBackendException(e.error, 400)
    } catch (e: NotFoundRestException) {
        throw parseBackendException(e.error, 404)
    } catch (e: UnauthorizedRestException) {
        throw parseBackendException(e.error, 500)
    }

    return response
}

suspend inline fun Functions.safeInvoke(
    function: String,
    region: FunctionRegion = config.defaultRegion,
    headers: Headers = Headers.Empty
): HttpResponse {
    val response = try {
        this.invoke(function, region, headers)
    } catch (e: BadRequestRestException) {
        throw parseBackendException(e.error, 400)
    } catch (e: NotFoundRestException) {
        throw parseBackendException(e.error, 404)
    } catch (e: UnauthorizedRestException) {
        throw parseBackendException(e.error, 500)
    }

    return response
}

@PublishedApi
internal fun parseBackendException(
    errorRawText: String,
    fallbackStatus: Int
): BackendException {

    val backendError = try {
        Json.decodeFromString<BackendError>(errorRawText)
    } catch (e: SerializationException) {
        BackendError(
            code = "HTTP_$fallbackStatus",
            message = errorRawText.ifBlank {
                "Error HTTP $fallbackStatus"
            }
        )
    }

    val statusCode = when (backendError.code) {
        "UNAUTHENTICATED" -> 401

        "PROFILE_NOT_AUTHORIZED",
        "COURSE_FORBIDDEN",
        "RECIPIENT_NOT_ENROLLED" -> 403

        "IDEMPOTENCY_CONFLICT" -> 409

        "INVALID_FIELD",
        "INVALID_JSON",
        "INVALID_RECIPIENT" -> 400

        else -> fallbackStatus
    }

    return BackendException(
        errorData = backendError,
        httpStatusCode = statusCode
    )
}