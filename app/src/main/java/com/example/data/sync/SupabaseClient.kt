package com.example.data.sync

import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.URI
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

sealed class SyncException(val userMessage: String, cause: Throwable? = null) :
  Exception(userMessage, cause) {
  class WrongUrl(msg: String = "Wrong project URL — check your Supabase project URL.") :
    SyncException(msg)

  class TableMissing(table: String) :
    SyncException("Table '$table' missing — run supabase-setup.sql in Supabase SQL Editor.")

  class NotSignedIn : SyncException("Not signed in — join your shop to sync.")

  class SessionExpired : SyncException("Sign-in expired — please sign in again.")

  class InvalidCredentials : SyncException("Incorrect shop email or password.")

  class InvalidAnonKey : SyncException("Invalid Supabase anon key.")

  class NoInternet(cause: Throwable? = null) :
    SyncException("No internet connection — saved offline.", cause)

  class ServerError(msg: String) : SyncException(msg)
}

data class TransportResponse(
  val statusCode: Int,
  val body: String,
)

interface SupabaseTransport {
  suspend fun execute(
    method: String,
    url: String,
    headers: Map<String, String>,
    body: String? = null,
  ): TransportResponse
}

class OkHttpSupabaseTransport(
  private val client: OkHttpClient =
    OkHttpClient.Builder()
      .connectTimeout(15, TimeUnit.SECONDS)
      .readTimeout(30, TimeUnit.SECONDS)
      .writeTimeout(30, TimeUnit.SECONDS)
      .build(),
) : SupabaseTransport {
  override suspend fun execute(
    method: String,
    url: String,
    headers: Map<String, String>,
    body: String?,
  ): TransportResponse =
    withContext(Dispatchers.IO) {
      val builder = Request.Builder().url(url)
      headers.forEach { (k, v) -> builder.header(k, v) }
      val requestBody = body?.toRequestBody("application/json; charset=utf-8".toMediaType())
      builder.method(method, requestBody)

      try {
        client.newCall(builder.build()).execute().use { resp ->
          TransportResponse(statusCode = resp.code, body = resp.body?.string().orEmpty())
        }
      } catch (e: UnknownHostException) {
        throw SyncException.WrongUrl()
      } catch (e: SSLException) {
        throw SyncException.WrongUrl("SSL error connecting to project URL.")
      } catch (e: ConnectException) {
        throw SyncException.NoInternet(e)
      } catch (e: SocketTimeoutException) {
        throw SyncException.NoInternet(e)
      } catch (e: IOException) {
        throw SyncException.NoInternet(e)
      }
    }
}

object SupabaseUrlCleaner {
  fun clean(rawUrl: String): String {
    var cleaned = rawUrl.trim()
    if (cleaned.isEmpty()) throw SyncException.WrongUrl()
    if (!cleaned.startsWith("http://", ignoreCase = true) &&
      !cleaned.startsWith("https://", ignoreCase = true)
    ) {
      cleaned = "https://$cleaned"
    }
    cleaned = cleaned.trimEnd('/')
    if (cleaned.endsWith("/rest/v1", ignoreCase = true)) {
      cleaned = cleaned.dropLast("/rest/v1".length).trimEnd('/')
    } else if (cleaned.endsWith("/auth/v1", ignoreCase = true)) {
      cleaned = cleaned.dropLast("/auth/v1".length).trimEnd('/')
    }

    val uri =
      try {
        URI(cleaned)
      } catch (_: Exception) {
        throw SyncException.WrongUrl()
      }
    val host = uri.host
    if (host.isNullOrBlank() || !host.contains('.')) {
      throw SyncException.WrongUrl()
    }
    return cleaned
  }
}

class SupabaseAuthManager(
  private val transport: SupabaseTransport,
  private val tokenStore: SecureTokenStore,
  private val clock: () -> Long = { System.currentTimeMillis() },
) {
  @Volatile private var accessToken: String? = null
  @Volatile private var accessTokenExpiresAtMs: Long = 0L

  fun isJoined(): Boolean =
    tokenStore.loadConfig() != null && !tokenStore.loadRefreshToken().isNullOrBlank()

  fun currentConfig(): CloudConfig? = tokenStore.loadConfig()

  fun signOut() {
    accessToken = null
    accessTokenExpiresAtMs = 0L
    tokenStore.clearSession()
  }

  suspend fun signInWithPassword(
    rawUrl: String,
    anonKey: String,
    email: String,
    password: String,
  ): CloudConfig {
    val cleanUrl = SupabaseUrlCleaner.clean(rawUrl)
    val cleanAnon = anonKey.trim()
    val cleanEmail = email.trim()
    if (cleanAnon.isBlank()) throw SyncException.InvalidAnonKey()
    if (cleanEmail.isBlank() || password.isEmpty()) throw SyncException.InvalidCredentials()

    val payload =
      JSONObject()
        .put("email", cleanEmail)
        .put("password", password)
        .toString()

    val resp =
      transport.execute(
        method = "POST",
        url = "$cleanUrl/auth/v1/token?grant_type=password",
        headers =
          mapOf(
            "apikey" to cleanAnon,
            "Content-Type" to "application/json",
          ),
        body = payload,
      )

    if (resp.statusCode !in 200..299) {
      throw mapAuthError(resp)
    }

    val json = JSONObject(resp.body)
    val token = json.optString("access_token", "")
    val refresh = json.optString("refresh_token", "")
    val expiresInSec = json.optLong("expires_in", 3600L)
    if (token.isBlank() || refresh.isBlank()) {
      throw SyncException.ServerError("Invalid sign-in response from Supabase.")
    }

    val config = CloudConfig(projectUrl = cleanUrl, anonKey = cleanAnon, email = cleanEmail)
    tokenStore.saveSession(config, refresh)
    accessToken = token
    accessTokenExpiresAtMs = clock() + (expiresInSec * 1000L)
    return config
  }

  suspend fun getValidSession(forceRefresh: Boolean = false): Pair<CloudConfig, String> {
    val config = tokenStore.loadConfig() ?: throw SyncException.NotSignedIn()
    val refresh = tokenStore.loadRefreshToken()
    if (refresh.isNullOrBlank()) throw SyncException.NotSignedIn()

    val cached = accessToken
    if (!forceRefresh && !cached.isNullOrBlank() && clock() + 30_000L < accessTokenExpiresAtMs) {
      return config to cached
    }

    val payload = JSONObject().put("refresh_token", refresh).toString()
    val resp =
      transport.execute(
        method = "POST",
        url = "${config.projectUrl}/auth/v1/token?grant_type=refresh_token",
        headers =
          mapOf(
            "apikey" to config.anonKey,
            "Content-Type" to "application/json",
          ),
        body = payload,
      )

    if (resp.statusCode !in 200..299) {
      val mapped = mapAuthError(resp)
      if (mapped is SyncException.SessionExpired || mapped is SyncException.InvalidCredentials) {
        accessToken = null
        accessTokenExpiresAtMs = 0L
        throw SyncException.SessionExpired()
      }
      throw mapped
    }

    val json = JSONObject(resp.body)
    val newAccess = json.optString("access_token", "")
    val newRefresh = json.optString("refresh_token", refresh)
    val expiresInSec = json.optLong("expires_in", 3600L)
    if (newAccess.isBlank()) throw SyncException.SessionExpired()

    tokenStore.updateRefreshToken(newRefresh)
    accessToken = newAccess
    accessTokenExpiresAtMs = clock() + (expiresInSec * 1000L)
    return config to newAccess
  }

  private fun mapAuthError(resp: TransportResponse): SyncException {
    val bodyLower = resp.body.lowercase()
    return when {
      resp.statusCode == 404 -> SyncException.WrongUrl()
      bodyLower.contains("invalid api key") || bodyLower.contains("no api key") ->
        SyncException.InvalidAnonKey()
      bodyLower.contains("invalid_grant") || bodyLower.contains("invalid login") ->
        SyncException.InvalidCredentials()
      bodyLower.contains("refresh_token") || resp.statusCode == 401 ->
        SyncException.SessionExpired()
      else -> SyncException.ServerError("Auth error (${resp.statusCode}): ${resp.body.take(120)}")
    }
  }
}
