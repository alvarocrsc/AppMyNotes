package com.example.appmynotes

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.lifecycle.lifecycleScope
import com.example.appmynotes.data.NotesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class NoteEditorActivity : ComponentActivity() {
    
    // Firebase repository instance
    private val notesRepository = NotesRepository()
    
    // Current note ID (null for new notes)
    private var currentNoteId: String? = null
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.note_editor_screen)
        
        val okayButton = findViewById<ConstraintLayout>(R.id.okay_button)
        val actionButtonsContainer = findViewById<ConstraintLayout>(R.id.action_buttons_container)
        val titleInput = findViewById<EditText>(R.id.note_title_input)
        val contentInput = findViewById<EditText>(R.id.note_content_input)
        val dateTextView = findViewById<TextView>(R.id.note_date)
        
        // Check if we're editing an existing note
        currentNoteId = intent.getStringExtra("NOTE_ID")
        if (currentNoteId != null) {
            loadNote(currentNoteId!!, titleInput, contentInput, dateTextView)
        } else {
            // For new notes, show current date
            updateDateDisplay(dateTextView, Date())
        }
        
        // Set up back button click listener
        findViewById<ConstraintLayout>(R.id.back_button)?.setOnClickListener {
            saveNoteIfNotEmpty(titleInput, contentInput)
            finish()
            // Apply reverse animation when going back
            overridePendingTransition(R.anim.slide_in_left, R.anim.slide_out_right)
        }
        
        // Set up share button click listener
        findViewById<ConstraintLayout>(R.id.share_button)?.setOnClickListener {
            shareNote(titleInput, contentInput)
        }
        
        // Set up menu button click listener (delete note)
        findViewById<ConstraintLayout>(R.id.menu_button)?.setOnClickListener {
            deleteNote()
        }
        
        // Show okay button when title input gains focus
        titleInput?.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) {
                showOkayButton(okayButton, actionButtonsContainer)
            }
        }
        
        // Show okay button when content input gains focus
        contentInput?.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) {
                showOkayButton(okayButton, actionButtonsContainer)
            }
        }
        
        // Hide keyboard and okay button when okay button is clicked
        okayButton?.setOnClickListener {
            hideKeyboard()
            hideOkayButton(okayButton, actionButtonsContainer)
            titleInput?.clearFocus()
            contentInput?.clearFocus()
            // Auto-save when user clicks done (with feedback)
            saveNoteWithFeedback(titleInput, contentInput)
        }
    }
    
    /**
     * Load an existing note from Firebase
     */
    private fun loadNote(noteId: String, titleInput: EditText?, contentInput: EditText?, dateTextView: TextView?) {
        lifecycleScope.launch {
            try {
                val note = notesRepository.getNoteById(noteId)
                note?.let {
                    titleInput?.setText(it.title)
                    contentInput?.setText(it.content)
                    // Display the last modification date
                    updateDateDisplay(dateTextView, it.updatedAt.toDate())
                }
            } catch (e: Exception) {
                showCustomToast("Error loading note")
            }
        }
    }
    
    /**
     * Save note to Firebase if it's not empty
     * Uses a job to track the save operation
     */
    private fun saveNoteIfNotEmpty(titleInput: EditText?, contentInput: EditText?) {
        val title = titleInput?.text?.toString()?.trim() ?: ""
        val content = contentInput?.text?.toString()?.trim() ?: ""
        
        // Don't save empty notes
        if (title.isEmpty() && content.isEmpty()) {
            return
        }
        
        // Use application scope so it doesn't get cancelled when activity closes
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (currentNoteId == null) {
                    // Create new note
                    val newNoteId = notesRepository.createNote(title, content)
                    currentNoteId = newNoteId
                } else {
                    // Update existing note
                    notesRepository.updateNote(currentNoteId!!, title, content)
                }
            } catch (e: Exception) {
                // Log error but don't show toast since activity might be closing
                e.printStackTrace()
            }
        }
    }
    
    /**
     * Save note with user feedback (for manual saves)
     */
    private fun saveNoteWithFeedback(titleInput: EditText?, contentInput: EditText?) {
        val title = titleInput?.text?.toString()?.trim() ?: ""
        val content = contentInput?.text?.toString()?.trim() ?: ""
        
        // Don't save empty notes
        if (title.isEmpty() && content.isEmpty()) {
            showCustomToast("Note is empty")
            return
        }
        
        // Save in background and show feedback
        lifecycleScope.launch {
            try {
                if (currentNoteId == null) {
                    // Create new note
                    val newNoteId = notesRepository.createNote(title, content)
                    currentNoteId = newNoteId
                    showCustomToast("Note saved!")
                } else {
                    // Update existing note
                    notesRepository.updateNote(currentNoteId!!, title, content)
                    showCustomToast("Note updated!")
                }
            } catch (e: Exception) {
                showCustomToast("Error saving note: ${e.message}")
            }
        }
    }
    
    private fun showOkayButton(okayButton: ConstraintLayout?, actionButtonsContainer: ConstraintLayout?) {
        okayButton?.let { btn ->
            actionButtonsContainer?.let { container ->
                // Make okay button visible and fade in
                btn.visibility = View.VISIBLE
                btn.alpha = 0f
                btn.animate()
                    .alpha(1f)
                    .setDuration(200)
                    .start()
                
                // Slide action buttons container to the left
                container.animate()
                    .translationX(-55f * resources.displayMetrics.density) // 45dp button + 10dp margin
                    .setDuration(200)
                    .start()
            }
        }
    }
    
    private fun hideOkayButton(okayButton: ConstraintLayout?, actionButtonsContainer: ConstraintLayout?) {
        okayButton?.let { btn ->
            actionButtonsContainer?.let { container ->
                // Fade out okay button
                btn.animate()
                    .alpha(0f)
                    .setDuration(200)
                    .withEndAction {
                        btn.visibility = View.INVISIBLE
                    }
                    .start()
                
                // Slide action buttons container back to original position
                container.animate()
                    .translationX(0f)
                    .setDuration(200)
                    .start()
            }
        }
    }
    
    private fun hideKeyboard() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        currentFocus?.let {
            imm.hideSoftInputFromWindow(it.windowToken, 0)
        }
    }
    
    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        saveNoteIfNotEmpty(
            findViewById(R.id.note_title_input),
            findViewById(R.id.note_content_input)
        )
        super.onBackPressed()
        // Apply reverse animation when using system back button
        overridePendingTransition(R.anim.slide_in_left, R.anim.slide_out_right)
    }
    
    override fun onPause() {
        super.onPause()
        // Auto-save when app goes to background
        saveNoteIfNotEmpty(
            findViewById(R.id.note_title_input),
            findViewById(R.id.note_content_input)
        )
    }
    
    /**
     * Format and display the date in the format: "4 November 2025 at 14:34"
     */
    private fun updateDateDisplay(dateTextView: TextView?, date: Date) {
        dateTextView?.let {
            val dateFormat = SimpleDateFormat("d MMMM yyyy 'at' HH:mm", Locale.ENGLISH)
            it.text = dateFormat.format(date)
        }
    }
    
    /**
     * Share the note content using Android's share intent
     */
    private fun shareNote(titleInput: EditText?, contentInput: EditText?) {
        val title = titleInput?.text?.toString()?.trim() ?: ""
        val content = contentInput?.text?.toString()?.trim() ?: ""
        
        // Check if there's content to share
        if (title.isEmpty() && content.isEmpty()) {
            showCustomToast("Note is empty. Nothing to share!")
            return
        }
        
        // Create the share text
        val shareText = buildString {
            if (title.isNotEmpty()) {
                append(title)
                if (content.isNotEmpty()) {
                    append("\n\n")
                }
            }
            if (content.isNotEmpty()) {
                append(content)
            }
        }
        
        // Create share intent
        val shareIntent = Intent().apply {
            action = Intent.ACTION_SEND
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, shareText)
            if (title.isNotEmpty()) {
                putExtra(Intent.EXTRA_SUBJECT, title)
            }
        }
        
        // Show share chooser
        startActivity(Intent.createChooser(shareIntent, "Share note via"))
    }
    
    /**
     * Delete the current note
     */
    private fun deleteNote() {
        // Check if we're editing an existing note
        if (currentNoteId == null) {
            showCustomToast("No note to delete")
            return
        }
        
        lifecycleScope.launch {
            try {
                notesRepository.deleteNote(currentNoteId!!)
                showCustomToast("Note deleted")
                // Close the activity and return to main screen
                finish()
                overridePendingTransition(R.anim.slide_in_left, R.anim.slide_out_right)
            } catch (e: Exception) {
                showCustomToast("Failed to delete note")
            }
        }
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
