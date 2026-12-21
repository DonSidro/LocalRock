package com.kodraliu.localrock.shared.auth

import com.kodraliu.localrock.shared.demo.DemoData
import com.kodraliu.localrock.shared.http.ProdJson
import com.kodraliu.localrock.shared.model.UserData
import com.kodraliu.localrock.shared.settings.AppSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AuthRepository(
    private val settings: AppSettings,
    private val loginApi: LoginApi,
) {

    // Only the commit is serialized. A slow server must never delay sign-out.
    private val sessionLock = Mutex()
    private var generation = 0L
    private val _userData = MutableStateFlow(loadFromDisk())
    val userData: StateFlow<UserData?> = _userData.asStateFlow()

    private fun loadFromDisk(): UserData? {
        val json = settings.readUserDataJson() ?: return null
        return runCatching { ProdJson.decodeFromString<UserData>(json) }.getOrNull()
    }

    suspend fun changeServer(url: String) = sessionLock.withLock {
        if (_userData.value != null || settings.serverBaseUrl.value == url) return@withLock
        generation++
        settings.clearHousehold()
        settings.writeUserDataJson(null)
        settings.writeLoginCredentials(null, null)
        settings.setServerBaseUrl(url)
    }

    suspend fun login(email: String, code: String): UserData {
        val ticket = sessionLock.withLock { ++generation }
        val data = loginApi.login(email, code)
        sessionLock.withLock {
            currentCoroutineContext().ensureActive()
            if (generation != ticket || settings.demoMode.value) throw CancellationException("Session changed")
            settings.writeUserDataJson(ProdJson.encodeToString(data))
            settings.writeLoginCredentials(email, code)
            _userData.value = data
        }
        return data
    }

    /** True when [reLogin] has something to work with. */
    val canReLogin: Boolean get() = settings.readLoginCredentials() != null

    /**
     * Sign in again with the stored credentials to mint a fresh session. The server rejects MQTT
     * credentials once the session they belong to is evicted, and there is no token-refresh
     * endpoint, so replaying the login is the only way back.
     *
     * Returns null when there is nothing stored or the server refused; the caller is expected to
     * fall back to asking the user.
     */
    suspend fun reLogin(): UserData? {
        val (ticket, credentials) = sessionLock.withLock {
            generation to (settings.readLoginCredentials() ?: return null)
        }
        return try {
            val fresh = loginApi.login(credentials.first, credentials.second)
            sessionLock.withLock {
                currentCoroutineContext().ensureActive()
                if (ticket != generation || settings.readLoginCredentials() != credentials) return null
                settings.writeUserDataJson(ProdJson.encodeToString(fresh))
                _userData.value = fresh
                fresh
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: LoginException) {
            if (e.isCredentialsRejected) sessionLock.withLock {
                if (ticket == generation && settings.readLoginCredentials() == credentials) {
                    settings.writeLoginCredentials(null, null)
                }
            }
            null
        } catch (e: Exception) {
            // A temporary connection failure must leave the saved credentials intact.
            null
        }
    }

    /**
     * Enter offline demo mode: seed a fake session and flip the demo flag so the repositories
     * serve fabricated data instead of hitting the network. Used by app-store reviewers.
     */
    fun enterDemo() {
        val data = DemoData.userData
        settings.writeUserDataJson(ProdJson.encodeToString(data))
        settings.writeLoginCredentials(null, null)
        settings.setDemoMode(true)
        _userData.value = data
    }

    suspend fun logout() = sessionLock.withLock {
        generation++
        settings.clearHousehold()
        settings.writeUserDataJson(null)
        settings.writeLoginCredentials(null, null)
        settings.setDemoMode(false)
        _userData.value = null
    }

    fun hawkCreds(): HawkCreds? {
        val rriot = _userData.value?.rriot ?: return null
        return HawkCreds(id = rriot.u, session = rriot.s, key = rriot.h)
    }

    fun token(): String? = _userData.value?.token
}
