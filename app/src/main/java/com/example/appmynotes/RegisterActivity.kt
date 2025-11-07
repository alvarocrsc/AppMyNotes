package com.example.appmynotes

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.util.Patterns
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.constraintlayout.widget.ConstraintLayout
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.UserProfileChangeRequest

class RegisterActivity : ComponentActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var nameInput: EditText
    private lateinit var emailInput: EditText
    private lateinit var passwordInput: EditText
    private lateinit var confirmPasswordInput: EditText
    private lateinit var registerButton: ConstraintLayout
    private lateinit var loginLink: View
    private lateinit var backButton: ConstraintLayout
    private lateinit var loadingProgress: ProgressBar
    
    companion object {
        private const val TAG = "RegisterActivity"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.register_screen)

        auth = FirebaseAuth.getInstance()

        // Initialize views
        nameInput = findViewById(R.id.name_input)
        emailInput = findViewById(R.id.email_input)
        passwordInput = findViewById(R.id.password_input)
        confirmPasswordInput = findViewById(R.id.confirm_password_input)
        registerButton = findViewById(R.id.register_button)
        loginLink = findViewById(R.id.login_link)
        backButton = findViewById(R.id.back_button)
        loadingProgress = findViewById(R.id.loading_progress)

        // Set up click listeners
        registerButton.setOnClickListener {
            attemptRegister()
        }

        loginLink.setOnClickListener {
            finish()
        }

        backButton.setOnClickListener {
            finish()
        }
    }

    private fun attemptRegister() {
        val name = nameInput.text.toString().trim()
        val email = emailInput.text.toString().trim()
        val password = passwordInput.text.toString().trim()
        val confirmPassword = confirmPasswordInput.text.toString().trim()

        // Validation
        if (name.isEmpty()) {
            nameInput.error = "Name is required"
            nameInput.requestFocus()
            return
        }

        if (email.isEmpty()) {
            emailInput.error = "Email is required"
            emailInput.requestFocus()
            return
        }

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            emailInput.error = "Please enter a valid email"
            emailInput.requestFocus()
            return
        }

        if (password.isEmpty()) {
            passwordInput.error = "Password is required"
            passwordInput.requestFocus()
            return
        }

        if (password.length < 6) {
            passwordInput.error = "Password must be at least 6 characters"
            passwordInput.requestFocus()
            return
        }

        if (confirmPassword.isEmpty()) {
            confirmPasswordInput.error = "Please confirm your password"
            confirmPasswordInput.requestFocus()
            return
        }

        if (password != confirmPassword) {
            confirmPasswordInput.error = "Passwords do not match"
            confirmPasswordInput.requestFocus()
            return
        }

        // Show loading
        setLoading(true)

        // Create user with Firebase
        auth.createUserWithEmailAndPassword(email, password)
            .addOnCompleteListener(this) { task ->
                if (task.isSuccessful) {
                    Log.d(TAG, "User account created successfully")
                    // Update user profile with name
                    val user = auth.currentUser
                    val profileUpdates = UserProfileChangeRequest.Builder()
                        .setDisplayName(name)
                        .build()

                    user?.updateProfile(profileUpdates)
                        ?.addOnCompleteListener { profileTask ->
                            setLoading(false)
                            if (profileTask.isSuccessful) {
                                showCustomToast("Account created successfully!")
                                navigateToMain()
                            } else {
                                showCustomToast(
                                    "Profile update failed: ${profileTask.exception?.message}",
                                    Toast.LENGTH_LONG
                                )
                            }
                        }
                } else {
                    setLoading(false)
                    val exception = task.exception
                    
                    // Handle specific Firebase Auth errors
                    val errorMessage = when {
                        exception is FirebaseAuthException -> {
                            when (exception.errorCode) {
                                "ERROR_CONFIGURATION_NOT_FOUND" -> 
                                    "Firebase configuration error. Please check your Firebase setup."
                                "ERROR_EMAIL_ALREADY_IN_USE" -> 
                                    "This email is already registered. Please login instead."
                                "ERROR_WEAK_PASSWORD" -> 
                                    "Password is too weak. Please use a stronger password."
                                "ERROR_INVALID_EMAIL" -> 
                                    "Invalid email address."
                                else -> exception.message ?: "Registration failed"
                            }
                        }
                        else -> exception?.message ?: "Registration failed. Please try again."
                    }
                    
                    Log.e(TAG, "Registration failed: $errorMessage", exception)
                    showCustomToast(errorMessage, Toast.LENGTH_LONG)
                }
            }
    }

    private fun setLoading(loading: Boolean) {
        loadingProgress.visibility = if (loading) View.VISIBLE else View.GONE
        registerButton.isEnabled = !loading
        registerButton.alpha = if (loading) 0.5f else 1f
    }

    private fun navigateToMain() {
        val intent = Intent(this, MainActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }
    
    /**
     * Show a custom styled toast message
     */
    private fun showCustomToast(message: String, duration: Int = Toast.LENGTH_SHORT) {
        val inflater = layoutInflater
        val layout = inflater.inflate(R.layout.custom_toast, null)
        
        val textView = layout.findViewById<TextView>(R.id.toast_message)
        textView.text = message
        
        Toast(applicationContext).apply {
            setDuration(duration)
            setGravity(Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL, 0, 150)
            view = layout
            show()
        }
    }
}
