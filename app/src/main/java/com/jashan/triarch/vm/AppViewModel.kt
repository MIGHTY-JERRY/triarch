package com.jashan.triarch.vm

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jashan.triarch.data.ApiError
import com.jashan.triarch.data.Cfg
import com.jashan.triarch.data.Lobby
import com.jashan.triarch.data.PlayerRow
import com.jashan.triarch.data.Profile
import com.jashan.triarch.data.SessionStore
import com.jashan.triarch.data.SupaApi
import com.jashan.triarch.game.Engine
import com.jashan.triarch.game.GameState
import com.jashan.triarch.game.Piece
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.random.Random

enum class Screen { Auth, Home, Profile, Rules, Lobby, Game }

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val store = SessionStore(app)
    private val api = SupaApi(store)

    var screen by mutableStateOf(Screen.Auth)
        private set
    var booting by mutableStateOf(true)
        private set
    var busy by mutableStateOf(false)
        private set
    var offline by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)

    var profile by mutableStateOf<Profile?>(null)
        private set
    var resumeLobby by mutableStateOf<Lobby?>(null)
        private set

    var lobby by mutableStateOf<Lobby?>(null)
        private set
    var game by mutableStateOf<GameState?>(null)
        private set
    var selected by mutableIntStateOf(-1)
        private set
    var targets by mutableStateOf<List<Int>>(emptyList())
        private set

    private var gameVersion = -1
    private var pushing = false
    private var pollJob: Job? = null

    val configured: Boolean get() = Cfg.configured
    val myId: String? get() = api.userId

    val mySeat: Int?
        get() = lobby?.lobby_players?.firstOrNull { it.user_id == myId }?.seat

    val isHost: Boolean get() = lobby?.host_id == myId

    fun playerAt(seat: Int): PlayerRow? = lobby?.lobby_players?.firstOrNull { it.seat == seat }

    fun nameOf(seat: Int): String = playerAt(seat)?.profiles?.display_name ?: "Player ${seat + 1}"

    // ------------------------------------------------------------------- boot

    init {
        viewModelScope.launch {
            if (Cfg.configured && api.hasSession) {
                try {
                    profile = api.getProfile(api.userId!!)
                    screen = Screen.Home
                    refreshResume()
                } catch (e: ApiError) {
                    if (e.code == 401 || e.code == 404) api.forgetSession()
                    else message = e.message
                    screen = Screen.Auth
                }
            }
            booting = false
        }
    }

    fun toast(text: String) { message = text }

    // ------------------------------------------------------------------- auth

    private fun validUser(u: String) = Regex("^[A-Za-z0-9_]{3,16}$").matches(u.trim())

    fun authenticate(username: String, password: String, createAccount: Boolean) {
        if (busy) return
        if (!Cfg.configured) { message = "Backend not configured yet. See README."; return }
        if (!validUser(username)) { message = "Username: 3–16 letters, numbers or underscores."; return }
        if (password.length < 6) { message = "Password must be at least 6 characters."; return }
        busy = true
        viewModelScope.launch {
            try {
                if (createAccount) api.signUp(username.trim(), password) else api.signIn(username.trim(), password)
                profile = api.getProfile(api.userId!!)
                screen = Screen.Home
                refreshResume()
            } catch (e: ApiError) {
                message = e.message
            } finally {
                busy = false
            }
        }
    }

    fun signOut() {
        stopPolling()
        viewModelScope.launch {
            api.signOut()
            profile = null; lobby = null; game = null; resumeLobby = null
            screen = Screen.Auth
        }
    }

    fun saveProfile(name: String, bio: String, color: Int) {
        val uid = myId ?: return
        if (name.isBlank()) { message = "Display name can't be empty."; return }
        if (busy) return
        busy = true
        viewModelScope.launch {
            try {
                profile = api.updateProfile(uid, name, bio, color)
                message = "Profile saved"
            } catch (e: ApiError) {
                message = e.message
            } finally {
                busy = false
            }
        }
    }

    fun refreshProfile() {
        val uid = myId ?: return
        viewModelScope.launch { try { profile = api.getProfile(uid) } catch (_: ApiError) { } }
    }

    // ------------------------------------------------------------- navigation

    fun go(s: Screen) {
        screen = s
        if (s == Screen.Home) { refreshProfile(); refreshResume() }
    }

    fun onBack() {
        when (screen) {
            Screen.Profile, Screen.Rules -> go(Screen.Home)
            Screen.Lobby -> leaveLobby()
            else -> Unit
        }
    }

    // ----------------------------------------------------------------- lobbies

    fun refreshResume() {
        val id = api.lastLobbyId ?: run { resumeLobby = null; return }
        viewModelScope.launch {
            try {
                val l = api.fetchLobby(id)
                resumeLobby = if (l != null && l.status != "finished" &&
                    l.lobby_players.any { it.user_id == myId }) l else null
                if (resumeLobby == null) api.lastLobbyId = null
            } catch (_: ApiError) { }
        }
    }

    fun createLobby(mode: String) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            try {
                val l = api.createLobby(mode)
                enter(api.fetchLobby(l.id) ?: l)
            } catch (e: ApiError) {
                message = e.message
            } finally {
                busy = false
            }
        }
    }

    fun joinLobby(code: String) {
        if (busy) return
        if (code.trim().length < 4) { message = "Enter the lobby code your friend shared."; return }
        busy = true
        viewModelScope.launch {
            try {
                val l = api.joinLobby(code)
                enter(api.fetchLobby(l.id) ?: l)
            } catch (e: ApiError) {
                message = e.message
            } finally {
                busy = false
            }
        }
    }

    fun resume() {
        val l = resumeLobby ?: return
        enter(l)
    }

    private fun enter(l: Lobby) {
        pushing = false
        lobby = l
        api.lastLobbyId = l.id
        gameVersion = l.version
        game = l.state
        selected = -1; targets = emptyList()
        screen = if (l.status == "waiting") Screen.Lobby else Screen.Game
        startPolling()
    }

    fun leaveLobby() {
        val l = lobby
        stopPolling()
        lobby = null; game = null; selected = -1; targets = emptyList()
        gameVersion = -1
        screen = Screen.Home
        if (l != null) {
            viewModelScope.launch {
                try {
                    if (l.status == "waiting") { api.leaveLobby(l.id); api.lastLobbyId = null }
                } catch (_: ApiError) { }
                refreshProfile()
                refreshResume()
            }
        }
    }

    /** Leave the finished game and go home. */
    fun finishAndExit() {
        api.lastLobbyId = null
        stopPolling()
        lobby = null; game = null; selected = -1; targets = emptyList()
        gameVersion = -1
        screen = Screen.Home
        refreshProfile()
        refreshResume()
    }

    fun startGame() {
        val l = lobby ?: return
        if (busy || !isHost) return
        if (l.lobby_players.size != 3) { message = "You need exactly 3 players."; return }
        busy = true
        viewModelScope.launch {
            try {
                val initial = Engine.initial(l.mode).copy(turn = Random.nextInt(3))
                val updated = api.startGame(l.id, initial)
                pushing = false
                gameVersion = -1
                applyRemote(api.fetchLobby(l.id) ?: updated)
            } catch (e: ApiError) {
                message = e.message
            } finally {
                busy = false
            }
        }
    }

    // ----------------------------------------------------------------- polling

    private fun startPolling() {
        pollJob?.cancel()
        pollJob = viewModelScope.launch {
            while (isActive) {
                delay(if (screen == Screen.Game) 900L else 1200L)
                val id = lobby?.id ?: break
                try {
                    val l = api.fetchLobby(id)
                    offline = false
                    if (l == null) {
                        message = "That lobby was closed."
                        finishAndExit()
                        break
                    }
                    applyRemote(l)
                } catch (e: ApiError) {
                    if (e.code == 0) offline = true
                    else if (e.code == 401) { message = e.message; stopPolling(); signOut(); break }
                }
            }
        }
    }

    private fun stopPolling() {
        pollJob?.cancel(); pollJob = null; offline = false
    }

    private fun applyRemote(l: Lobby) {
        if (pushing) return
        if (l.lobby_players.none { it.user_id == myId } && screen != Screen.Auth) {
            message = "You are no longer in that lobby."
            finishAndExit(); return
        }
        lobby = l
        val st = l.state
        if (st != null && l.version > gameVersion) {
            game = st
            gameVersion = l.version
            selected = -1; targets = emptyList()
        }
        if (screen == Screen.Lobby && l.status != "waiting") screen = Screen.Game
    }

    private fun forceRefresh() {
        val id = lobby?.id ?: return
        viewModelScope.launch {
            try { api.fetchLobby(id)?.let { gameVersion = -1; applyRemote(it) } } catch (_: ApiError) { }
        }
    }

    // ---------------------------------------------------------------- gameplay

    val myTurn: Boolean
        get() { val g = game ?: return false; return !g.over && mySeat != null && g.turn == mySeat }

    fun tapCell(cell: Int) {
        val g = game ?: return
        if (g.over || !myTurn) return
        val seat = mySeat ?: return
        if (selected >= 0 && cell in targets) { move(selected, cell); return }
        val v = g.board[cell]
        if (v != 0 && Piece.owner(v) == seat && cell != selected) {
            selected = cell
            targets = Engine.legalTargets(g, cell)
        } else {
            selected = -1; targets = emptyList()
        }
    }

    private fun move(from: Int, to: Int) {
        val g = game ?: return
        val l = lobby ?: return
        val base = gameVersion
        val ns = Engine.apply(g, from, to)
        val status = if (ns.over) "finished" else "playing"
        game = ns; gameVersion = base + 1
        selected = -1; targets = emptyList()
        pushing = true
        viewModelScope.launch {
            var ok = false
            try { ok = api.pushState(l.id, base, ns, status) } catch (e: ApiError) { message = e.message }
            pushing = false
            if (ok) {
                lobby = lobby?.copy(version = base + 1, status = status, state = ns)
            } else {
                if (message == null) message = "Board was out of sync and has been refreshed."
                gameVersion = -1
                forceRefresh()
            }
        }
    }

    fun resign() {
        val l = lobby ?: return
        viewModelScope.launch {
            repeat(3) {
                val g = game ?: return@launch
                val seat = mySeat ?: return@launch
                val ns = Engine.resign(g, seat)
                if (ns == g) return@launch
                val status = if (ns.over) "finished" else "playing"
                val base = gameVersion
                pushing = true
                game = ns; gameVersion = base + 1
                selected = -1; targets = emptyList()
                var ok = false
                try { ok = api.pushState(l.id, base, ns, status) } catch (e: ApiError) { message = e.message }
                pushing = false
                if (ok) {
                    lobby = lobby?.copy(version = base + 1, status = status, state = ns)
                    return@launch
                }
                // somebody moved at the same time: fetch the latest board and try again
                try {
                    api.fetchLobby(l.id)?.let { gameVersion = -1; applyRemote(it) }
                } catch (_: ApiError) { return@launch }
            }
        }
    }

    override fun onCleared() {
        stopPolling()
        super.onCleared()
    }
}
