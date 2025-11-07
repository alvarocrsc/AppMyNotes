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

class LoginActivity : ComponentActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var emailInput: EditText
    private lateinit var passwordInput: EditText
    private lateinit var loginButton: ConstraintLayout
    private lateinit var registerLink: View
    private lateinit var loadingProgress: ProgressBar
    
    companion object {
        private const val TAG = "LoginActivity"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.login_screen)

        auth = FirebaseAuth.getInstance()

        // Check if user is already logged in
        if (auth.currentUser != null) {
            Log.d(TAG, "User already logged in: ${auth.currentUser?.email}")
            navigateToMain()
            return
        }

        // Initialize views
        emailInput = findViewById(R.id.email_input)
        passwordInput = findViewById(R.id.password_input)
        loginButton = findViewById(R.id.login_button)
        registerLink = findViewById(R.id.register_link)
        loadingProgress = findViewById(R.id.loading_progress)

        // Set up click listeners
        loginButton.setOnClickListener {
            attemptLogin()
        }

        registerLink.setOnClickListener {
            navigateToRegister()
        }
    }

    private fun attemptLogin() {
        val email = emailInput.text.toString().trim()
        val password = passwordInput.text.toString().trim()

        // Validation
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

        // Show loading
        setLoading(true)

        // Authenticate with Firebase
        auth.signInWithEmailAndPassword(email, password)
            .addOnCompleteListener(this) { task ->
                setLoading(false)
                if (task.isSuccessful) {
                    Log.d(TAG, "Login successful for user: ${auth.currentUser?.email}")
                    showCustomToast("Login successful!")
                    navigateToMain()
                } else {
                    val exception = task.exception
                    
                    // Handle specific Firebase Auth errors
                    val errorMessage = when {
                        exception is FirebaseAuthException -> {
                            when (exception.errorCode) {
                                "ERROR_CONFIGURATION_NOT_FOUND" -> 
                                    "Firebase configuration error. Please check your Firebase setup."
                                "ERROR_INVALID_CREDENTIAL", "ERROR_WRONG_PASSWORD" -> 
                                    "Invalid email or password."
                                "ERROR_USER_NOT_FOUND" -> 
                                    "No account found with this email."
                                "ERROR_USER_DISABLED" -> 
                                    "This account has been disabled."
                                "ERROR_INVALID_EMAIL" -> 
                                    "Invalid email address."
                                else -> exception.message ?: "Login failed"
                            }
                        }
                        else -> exception?.message ?: "Login failed. Please try again."
                    }
                    
                    Log.e(TAG, "Login failed: $errorMessage", exception)
                    showCustomToast(errorMessage, Toast.LENGTH_LONG)
                }
            }
    }

    private fun setLoading(loading: Boolean) {
        loadingProgress.visibility = if (loading) View.VISIBLE else View.GONE
        loginButton.isEnabled = !loading
        loginButton.alpha = if (loading) 0.5f else 1f
    }

    private fun navigateToMain() {
        val intent = Intent(this, MainActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }

    private fun navigateToRegister() {
        val intent = Intent(this, RegisterActivity::class.java)
        startActivity(intent)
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
