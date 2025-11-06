package com.example.appmynotes

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.appmynotes.adapters.NotesAdapter
import com.example.appmynotes.data.Note
import com.example.appmynotes.data.NotesRepository
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    
    private lateinit var auth: FirebaseAuth
    private val notesRepository = NotesRepository()
    private lateinit var notesAdapter: NotesAdapter
    private lateinit var recyclerView: RecyclerView
    private var overlayContainer: FrameLayout? = null
    private var previewContentContainer: View? = null
    private var currentlyExpandedNote: Note? = null
    
    companion object {
        private const val TAG = "MainActivity"
    }
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Initialize Firebase Auth
        auth = FirebaseAuth.getInstance()
        
        // Check if user is logged in
        if (auth.currentUser == null) {
            navigateToLogin()
            return
        }
        
        setContentView(R.layout.notes_main_screen)
        
        Log.d(TAG, "onCreate: Setting up MainActivity for user: ${auth.currentUser?.email}")
        
        // Set up RecyclerView
        recyclerView = findViewById(R.id.notes_recycler_view)
        overlayContainer = findViewById(R.id.overlay_container)
        previewContentContainer = findViewById(R.id.preview_content_container)
        
        if (recyclerView == null) {
            Log.e(TAG, "RecyclerView not found in layout!")
            Toast.makeText(this, "Error: RecyclerView not found", Toast.LENGTH_LONG).show()
            return
        }
        
        setupRecyclerView()
        
        // Only setup overlay if views exist
        if (overlayContainer != null && previewContentContainer != null) {
            setupOverlay()
        }
        
        // Load notes from Firebase
        loadNotes()
        
        // Set up real-time listener for notes
        setupNotesListener()
        
        // Set up new note button click listener
        findViewById<androidx.constraintlayout.widget.ConstraintLayout>(R.id.new_note)?.setOnClickListener {
            val intent = Intent(this, NoteEditorActivity::class.java)
            startActivity(intent)
            // Apply slide animation from right to left
            overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left)
        }
        
        // Set up menu button for logout
        findViewById<androidx.constraintlayout.widget.ConstraintLayout>(R.id.menu_button)?.setOnClickListener {
            showLogoutDialog()
        }
    }
    
    private fun showLogoutDialog() {
        val builder = android.app.AlertDialog.Builder(this)
        builder.setTitle("Logout")
        builder.setMessage("Are you sure you want to logout?")
        builder.setPositiveButton("Logout") { _, _ ->
            logout()
        }
        builder.setNegativeButton("Cancel", null)
        builder.show()
    }
    
    private fun logout() {
        auth.signOut()
        navigateToLogin()
    }
    
    private fun navigateToLogin() {
        val intent = Intent(this, LoginActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }
    
    private fun setupRecyclerView() {
        Log.d(TAG, "setupRecyclerView: Initializing RecyclerView")
        
        // Create adapter with click listener and long-click listener
        notesAdapter = NotesAdapter(
            notes = emptyList(),
            onNoteClick = { note ->
                Log.d(TAG, "Note clicked: ${note.id}")
                openNoteEditor(note)
            },
            onNoteLongClick = { note, view ->
                Log.d(TAG, "Note long-pressed: ${note.id}")
                showEnlargedPreview(note, view)
            }
        )
        
        // Determine number of columns based on orientation
        val columnCount = if (resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE) {
            3 // 3 columns in landscape
        } else {
            2 // 2 columns in portrait
        }
        
        // Set up GridLayoutManager
        val layoutManager = GridLayoutManager(this, columnCount)
        recyclerView.layoutManager = layoutManager
        recyclerView.adapter = notesAdapter
        
        Log.d(TAG, "setupRecyclerView: RecyclerView setup complete with $columnCount columns")
    }
    
    private fun loadNotes() {
        Log.d(TAG, "loadNotes: Fetching notes from Firebase")
        
        lifecycleScope.launch {
            try {
                val notes = notesRepository.getAllNotes()
                Log.d(TAG, "loadNotes: Received ${notes.size} notes from Firebase")
                
                notes.forEachIndexed { index, note ->
                    Log.d(TAG, "Note $index: id=${note.id}, title='${note.title}', content='${note.content}'")
                }
                
                runOnUiThread {
                    notesAdapter.updateNotes(notes)
                    Log.d(TAG, "loadNotes: Adapter updated with notes")
                    
                    if (notes.isEmpty()) {
                        Toast.makeText(this@MainActivity, "No notes found. Create one!", Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "loadNotes: Error loading notes", e)
                runOnUiThread {
                    Toast.makeText(this@MainActivity, "Error loading notes: ${e.message}", Toast.LENGTH_LONG).show()
                }
                e.printStackTrace()
            }
        }
    }
    
    private fun setupNotesListener() {
        Log.d(TAG, "setupNotesListener: Setting up real-time listener")
        
        // Listen for real-time updates from Firebase
        notesRepository.listenToNotes { notes ->
            Log.d(TAG, "setupNotesListener: Received update with ${notes.size} notes")
            
            runOnUiThread {
                notesAdapter.updateNotes(notes)
                Log.d(TAG, "setupNotesListener: Adapter updated")
            }
        }
    }
    
    private fun openNoteEditor(note: Note) {
        val intent = Intent(this, NoteEditorActivity::class.java)
        intent.putExtra("NOTE_ID", note.id)
        startActivity(intent)
        overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left)
    }
    
    private fun setupOverlay() {
        // Set up click listener to dismiss overlay when tapping background
        overlayContainer?.setOnClickListener {
            hideEnlargedPreview()
        }
        
        // Allow clicks on the enlarged preview to dismiss the overlay
        findViewById<View>(R.id.enlarged_note_preview)?.setOnClickListener {
            hideEnlargedPreview()
        }
        
        // Prevent clicks on the options menu container (not the whole card) from dismissing
        findViewById<View>(R.id.options_menu_container)?.setOnClickListener {
            // Do nothing - prevent click from propagating to overlay
        }
        
        // Set up option button click listeners
        setupOptionButtons()
    }
    
    private fun setupOptionButtons() {
        findViewById<View>(R.id.upload_icon)?.setOnClickListener {
            currentlyExpandedNote?.let { note ->
                Log.d(TAG, "Share clicked for note ${note.id}")
                shareNote(note)
                hideEnlargedPreview()
            }
        }
        
        findViewById<View>(R.id.folder_icon)?.setOnClickListener {
            Toast.makeText(this, "Move feature coming soon!", Toast.LENGTH_SHORT).show()
        }
        
        findViewById<View>(R.id.delete_icon)?.setOnClickListener {
            currentlyExpandedNote?.let { note ->
                Log.d(TAG, "Delete clicked for note ${note.id}")
                deleteNote(note)
                hideEnlargedPreview()
            }
        }
        
        findViewById<View>(R.id.pin_icon)?.setOnClickListener {
            Toast.makeText(this, "Pin feature coming soon!", Toast.LENGTH_SHORT).show()
        }
        
        findViewById<View>(R.id.lock_icon)?.setOnClickListener {
            Toast.makeText(this, "Lock feature coming soon!", Toast.LENGTH_SHORT).show()
        }
        
        findViewById<View>(R.id.duplicate_icon)?.setOnClickListener {
            Toast.makeText(this, "Duplicate feature coming soon!", Toast.LENGTH_SHORT).show()
        }
    }
    
    private fun showEnlargedPreview(note: Note, sourceView: View) {
        
        currentlyExpandedNote = note
        
        // Populate preview with note data
        findViewById<TextView>(R.id.preview_title)?.text = note.title.ifEmpty { "Untitled" }
        findViewById<TextView>(R.id.preview_content)?.text = note.content.ifEmpty { "No content" }
        
        // Get the source view's position on screen
        val location = IntArray(2)
        sourceView.getLocationOnScreen(location)
        val sourceX = location[0].toFloat()
        val sourceY = location[1].toFloat()
        val sourceWidth = sourceView.width.toFloat()
        val sourceHeight = sourceView.height.toFloat()
        
        // Calculate center of source view
        val sourceCenterX = sourceX + sourceWidth / 2
        val sourceCenterY = sourceY + sourceHeight / 2
        
        // Get screen dimensions
        val displayMetrics = resources.displayMetrics
        val screenWidth = displayMetrics.widthPixels.toFloat()
        val screenHeight = displayMetrics.heightPixels.toFloat()
        
        // Set initial position and scale to match source view
        previewContentContainer?.apply {
            pivotX = screenWidth / 2
            pivotY = screenHeight / 2
            scaleX = sourceWidth / screenWidth * 0.5f
            scaleY = sourceHeight / screenHeight * 0.5f
            translationX = sourceCenterX - screenWidth / 2
            translationY = sourceCenterY - screenHeight / 2
            alpha = 0f
        }
        
        // Show overlay
        overlayContainer?.visibility = View.VISIBLE
        overlayContainer?.alpha = 0f
        
        // Animate to center with scale up
        previewContentContainer?.let { container ->
            overlayContainer?.let { overlay ->
                val scaleX = ObjectAnimator.ofFloat(container, "scaleX", 1f)
                val scaleY = ObjectAnimator.ofFloat(container, "scaleY", 1f)
                val translateX = ObjectAnimator.ofFloat(container, "translationX", 0f)
                val translateY = ObjectAnimator.ofFloat(container, "translationY", 0f)
                val fadeInContent = ObjectAnimator.ofFloat(container, "alpha", 1f)
                val fadeInOverlay = ObjectAnimator.ofFloat(overlay, "alpha", 1f)
                
                AnimatorSet().apply {
                    playTogether(scaleX, scaleY, translateX, translateY, fadeInContent, fadeInOverlay)
                    duration = 300
                    interpolator = DecelerateInterpolator()
                    start()
                }
            }
        }
    }
    
    private fun hideEnlargedPreview() {
        overlayContainer?.let { container ->
            // Animate out
            val fadeOut = ObjectAnimator.ofFloat(container, "alpha", 0f)
            fadeOut.duration = 200
            fadeOut.addListener(object : android.animation.Animator.AnimatorListener {
                override fun onAnimationStart(animation: android.animation.Animator) {}
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    container.visibility = View.GONE
                    currentlyExpandedNote = null
                }
                override fun onAnimationCancel(animation: android.animation.Animator) {}
                override fun onAnimationRepeat(animation: android.animation.Animator) {}
            })
            fadeOut.start()
        }
    }
    
    private fun deleteNote(note: Note) {
        lifecycleScope.launch {
            try {
                notesRepository.deleteNote(note.id)
                Log.d(TAG, "Note ${note.id} deleted successfully")
                Toast.makeText(this@MainActivity, "Note deleted", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Log.e(TAG, "Error deleting note", e)
                Toast.makeText(this@MainActivity, "Failed to delete note", Toast.LENGTH_SHORT).show()
            }
        }
    }
    
    private fun shareNote(note: Note) {
        val shareIntent = Intent().apply {
            action = Intent.ACTION_SEND
            putExtra(Intent.EXTRA_TEXT, "${note.title}\n\n${note.content}")
            type = "text/plain"
        }
        startActivity(Intent.createChooser(shareIntent, "Share note via"))
    }
    
    override fun onResume() {
        super.onResume()
        // Refresh notes when returning to this screen
        loadNotes()
    }
    
    override fun onBackPressed() {
        // If overlay is visible, hide it instead of going back
        if (overlayContainer?.visibility == View.VISIBLE) {
            hideEnlargedPreview()
        } else {
            super.onBackPressed()
        }
    }
}

