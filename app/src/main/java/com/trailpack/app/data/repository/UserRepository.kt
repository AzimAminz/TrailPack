package com.trailpack.app.data.repository

import android.database.sqlite.SQLiteConstraintException
import androidx.lifecycle.LiveData
import com.trailpack.app.data.local.UserDao
import com.trailpack.app.data.model.User
import com.trailpack.app.util.PasswordUtil

class UserRepository(private val userDao: UserDao) {

    // Returns the new user id, or -1 if the email is already registered
    suspend fun register(fullName: String, email: String, phone: String, password: String): Long {
        val salt = PasswordUtil.newSalt()
        val user = User(
            fullName = fullName,
            email = email.lowercase(),
            phone = phone,
            passwordHash = PasswordUtil.hash(password, salt),
            passwordSalt = salt
        )
        return try {
            userDao.insertUser(user)
        } catch (e: SQLiteConstraintException) {
            -1L
        }
    }

    // Returns the user if email and password match, otherwise null
    suspend fun login(email: String, password: String): User? {
        val user = userDao.getUserByEmail(email.lowercase()) ?: return null
        return if (PasswordUtil.matches(password, user.passwordSalt, user.passwordHash)) user else null
    }

    fun getUser(userId: Int): LiveData<User?> = userDao.getUserById(userId)

    suspend fun getUserOnce(userId: Int): User? = userDao.getUserByIdOnce(userId)

    suspend fun updateUser(user: User) = userDao.updateUser(user)
}
