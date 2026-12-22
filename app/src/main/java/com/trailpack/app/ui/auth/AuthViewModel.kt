package com.trailpack.app.ui.auth

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.trailpack.app.data.local.AppDatabase
import com.trailpack.app.data.repository.UserRepository
import com.trailpack.app.prefs.SessionManager
import kotlinx.coroutines.launch

// What the login / register screen should show
sealed class AuthState {
    object Loading : AuthState()
    object Success : AuthState()
    data class Error(val message: String) : AuthState()
}

class AuthViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = UserRepository(AppDatabase.getDatabase(application).userDao())
    private val session = SessionManager(application)

    private val _state = MutableLiveData<AuthState>()
    val state: LiveData<AuthState> = _state

    fun login(email: String, password: String, rememberEmail: Boolean) {
        _state.value = AuthState.Loading

        viewModelScope.launch {
            val user = repository.login(email, password)
            if (user == null) {
                _state.value = AuthState.Error("Email or password is wrong. Please try again.")
                return@launch
            }

            // Save the session and the "remember me" choice in SharedPreferences
            session.saveLogin(user.id, user.fullName)
            session.saveRememberedEmail(if (rememberEmail) email else null)
            _state.value = AuthState.Success
        }
    }

    fun register(fullName: String, email: String, phone: String, password: String) {
        _state.value = AuthState.Loading

        viewModelScope.launch {
            val newId = repository.register(fullName, email, phone, password)
            if (newId == -1L) {
                _state.value = AuthState.Error("This email already has an account. Try logging in.")
                return@launch
            }

            // Log the new user in straight away
            session.saveLogin(newId.toInt(), fullName)
            _state.value = AuthState.Success
        }
    }

    fun getRememberedEmail(): String? = session.getRememberedEmail()
}
