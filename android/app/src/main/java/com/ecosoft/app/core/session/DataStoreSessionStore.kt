package com.ecosoft.app.core.session

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ecosoft.app.core.crypto.KeyProvider
import com.ecosoft.app.core.crypto.TokenCipher
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

private val Context.sessionDataStore: DataStore<Preferences> by preferencesDataStore(name = "ecosoft_session")
private val Context.profileDataStore: DataStore<Preferences> by preferencesDataStore(name = "ecosoft_profile")

/**
 * The persisted half of the session. The refresh token is encrypted with an
 * AndroidKeyStore AES-GCM key; the cached profile is plain JSON because it only
 * carries display data (ADR-08, RNF-10 minimization). The access token never
 * touches disk.
 */
interface SessionStore {
    suspend fun readRefreshToken(): String?
    suspend fun writeRefreshToken(rawToken: String)
    suspend fun readCachedProfile(): String?
    suspend fun writeCachedProfile(json: String)
    suspend fun clear()
}

@Singleton
class DataStoreSessionStore @Inject constructor(
    private val context: Context,
    private val keyProvider: KeyProvider,
) : SessionStore {

    override suspend fun readRefreshToken(): String? {
        val blob = context.sessionDataStore.data.first()[REFRESH_BLOB] ?: return null
        return runCatching {
            TokenCipher.decrypt(blob, keyProvider.key()).decodeToString()
        }.getOrNull()
    }

    override suspend fun writeRefreshToken(rawToken: String) {
        val blob = TokenCipher.encrypt(rawToken.encodeToByteArray(), keyProvider.key())
        context.sessionDataStore.edit { it[REFRESH_BLOB] = blob }
    }

    override suspend fun readCachedProfile(): String? =
        context.profileDataStore.data.first()[PROFILE_JSON]

    override suspend fun writeCachedProfile(json: String) {
        // Validate before persisting so a corrupt payload never poisons startup.
        runCatching { ProfileParser.fromJson(json) }.getOrThrow()
        context.profileDataStore.edit { it[PROFILE_JSON] = json }
    }

    override suspend fun clear() {
        context.sessionDataStore.edit { it.remove(REFRESH_BLOB) }
        context.profileDataStore.edit { it.remove(PROFILE_JSON) }
    }

    private companion object {
        val REFRESH_BLOB = stringPreferencesKey("refresh_blob")
        val PROFILE_JSON = stringPreferencesKey("profile_json")
    }
}
