package com.example.appmynotes

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.EditText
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
    
    // ========== Properties ==========
    private lateinit var auth: FirebaseAuth
    private val notesRepository = NotesRepository()
    private lateinit var notesAdapter: NotesAdapter
    private lateinit var recyclerView: RecyclerView
    private var overlayContainer: FrameLayout? = null
    private var previewContentContainer: View? = null
    private var currentlyExpandedNote: Note? = null
    private var searchInput: EditText? = null
    
    companion object {
        private const val TAG = "MainActivity"
    }
    
    // ========== Lifecycle Methods ==========
    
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
        Log.d(TAG, "Setting up MainActivity for user: ${auth.currentUser?.email}")
        
        // Initialize views
        initializeViews()
        
        // Setup components
        setupRecyclerView()
        if (overlayContainer != null && previewContentContainer != null) {
            setupOverlay()
        }
        
        // Load data
        loadNotes()
        setupNotesListener()
        
        // Setup click listeners
        setupClickListeners()
        
        // Setup search functionality
        setupSearchListener()
    }
    
    override fun onResume() {
        super.onResume()
        loadNotes() // Refresh notes when returning to this screen
    }
    
    override fun onBackPressed() {
        // If overlay is visible, hide it instead of going back
        if (overlayContainer?.visibility == View.VISIBLE) {
            hideEnlargedPreview()
        } else {
            super.onBackPressed()
        }
    }
    
    // ========== Initialization ==========
    
    private fun initializeViews() {
        recyclerView = findViewById(R.id.notes_recycler_view)
        overlayContainer = findViewById(R.id.overlay_container)
        previewContentContainer = findViewById(R.id.preview_content_container)
        searchInput = findViewById(R.id.search_input)
        
        if (recyclerView == null) {
            Log.e(TAG, "RecyclerView not found in layout!")
            showCustomToast("Error: RecyclerView not found", Toast.LENGTH_LONG)
        }
    }
    
    private fun setupClickListeners() {
        // New note button
        findViewById<ConstraintLayout>(R.id.new_note)?.setOnClickListener {
            val intent = Intent(this, NoteEditorActivity::class.java)
            startActivity(intent)
            overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left)
        }
        
        // Back button - shows logout dialog
        findViewById<View>(R.id.back_button)?.setOnClickListener {
            showLogoutDialog()
        }
        
        // Menu button - shows logout dialog
        findViewById<ConstraintLayout>(R.id.menu_button)?.setOnClickListener {
            showLogoutDialog()
        }
    }
    
    private fun setupSearchListener() {
        searchInput?.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {
                // Not needed
            }

            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                // Filter notes as user types
                val query = s?.toString() ?: ""
                Log.d(TAG, "Search query: '$query'")
                notesAdapter.filter(query)
            }

            override fun afterTextChanged(s: Editable?) {
                // Not needed
            }
        })
    }
    
    // ========== RecyclerView Setup ==========
    
    private fun setupRecyclerView() {
        Log.d(TAG, "Initializing RecyclerView")
        
        // Create adapter with click listeners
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
        
        // Determine columns based on orientation
        val columnCount = if (resources.configuration.orientation == 
                android.content.res.Configuration.ORIENTATION_LANDSCAPE) 3 else 2
        
        // Setup layout and adapter
        recyclerView.layoutManager = GridLayoutManager(this, columnCount)
        recyclerView.adapter = notesAdapter
        
        // Setup scroll listener for title animation
        setupTitleAnimation()
        
        Log.d(TAG, "RecyclerView setup complete with $columnCount columns")
    }
    
    private fun setupTitleAnimation() {
        val animatedTitle = findViewById<TextView>(R.id.animated_title) ?: return
        val collapsedY = -85f // Collapsed position - moved higher
        val expandedY = 90f // Starting position (updated)
        val maxScroll = 60f // Distance to scroll before fully collapsed
        
        recyclerView.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                super.onScrolled(recyclerView, dx, dy)
                
                val scrollY = recyclerView.computeVerticalScrollOffset().toFloat()
                val progress = (scrollY / maxScroll).coerceIn(0f, 1f)
                
                // Animate Y position
                val currentY = expandedY - (progress * (expandedY - collapsedY))
                animatedTitle.translationY = currentY
                
                // Animate text size (32sp to 18sp)
                val textSize = 32f - (progress * 16f)
                animatedTitle.textSize = textSize
                
                // Animate X position (left to center)
                if (progress > 0.5f) {
                    // Measure the text width at current size
                    animatedTitle.measure(0, 0)
                    val screenWidth = recyclerView.width.toFloat()
                    val textWidth = animatedTitle.measuredWidth.toFloat()
                    val startMargin = 20f // screen_margin_horizontal in dp (converted to pixels would be resources.displayMetrics.density * 20)
                    val centerX = (screenWidth / 2f) - (textWidth / 2f) - startMargin - 30f // Shifted 30 pixels to the left
                    val xProgress = ((progress - 0.5f) / 0.5f).coerceIn(0f, 1f)
                    animatedTitle.translationX = xProgress * centerX
                } else {
                    animatedTitle.translationX = 0f
                }
            }
        })
    }
    
    // ========== Firebase Data Operations ==========
    
    private fun loadNotes() {
        Log.d(TAG, "Fetching notes from Firebase")
        
        lifecycleScope.launch {
            try {
                val notes = notesRepository.getAllNotes()
                Log.d(TAG, "Received ${notes.size} notes from Firebase")
                
                runOnUiThread {
                    notesAdapter.updateNotes(notes)
                    if (notes.isEmpty()) {
                        showCustomToast("No notes found. Create one!")
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error loading notes", e)
                runOnUiThread {
                    showCustomToast("Error loading notes: ${e.message}", Toast.LENGTH_LONG)
                }
            }
        }
    }
    
    private fun setupNotesListener() {
        Log.d(TAG, "Setting up real-time listener")
        
        notesRepository.listenToNotes { notes ->
            Log.d(TAG, "Real-time update: ${notes.size} notes")
            runOnUiThread {
                notesAdapter.updateNotes(notes)
            }
        }
    }
    
    private fun deleteNote(note: Note) {
        lifecycleScope.launch {
            try {
                notesRepository.deleteNote(note.id)
                Log.d(TAG, "Note ${note.id} deleted successfully")
                showCustomToast("Note deleted")
            } catch (e: Exception) {
                Log.e(TAG, "Error deleting note", e)
                showCustomToast("Failed to delete note")
            }
        }
    }
    
    // ========== Navigation ==========
    
    private fun openNoteEditor(note: Note) {
        val intent = Intent(this, NoteEditorActivity::class.java)
        intent.putExtra("NOTE_ID", note.id)
        startActivity(intent)
        overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left)
    }
    
    private fun shareNote(note: Note) {
        val shareIntent = Intent().apply {
            action = Intent.ACTION_SEND
            putExtra(Intent.EXTRA_TEXT, "${note.title}\n\n${note.content}")
            type = "text/plain"
        }
        startActivity(Intent.createChooser(shareIntent, "Share note via"))
    }
    
    // ========== Authentication ==========
    
    private fun showLogoutDialog() {
        // Inflate custom dialog layout
        val dialogView = layoutInflater.inflate(R.layout.dialog_logout, null)
        
        // Create dialog
        val dialog = android.app.AlertDialog.Builder(this)
            .setView(dialogView)
            .setCancelable(true)
            .create()
        
        // Make dialog background transparent to show custom rounded corners
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        
        // Set up button click listeners
        dialogView.findViewById<View>(R.id.cancel_button)?.setOnClickListener {
            dialog.dismiss()
        }
        
        dialogView.findViewById<View>(R.id.signout_button)?.setOnClickListener {
            dialog.dismiss()
            logout()
        }
        
        dialog.show()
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
    
    // ========== Overlay & Preview ==========
    
    private fun setupOverlay() {
        // Dismiss overlay when tapping background
        overlayContainer?.setOnClickListener {
            hideEnlargedPreview()
        }
        
        // Open note editor when tapping on the enlarged preview
        findViewById<View>(R.id.enlarged_note_preview)?.setOnClickListener {
            currentlyExpandedNote?.let { note ->
                openNoteEditor(note)
                hideEnlargedPreview()
            }
        }
        
        // Prevent clicks on options menu from dismissing
        findViewById<View>(R.id.options_menu_container)?.setOnClickListener {
            // Do nothing - prevent propagation
        }
        
        setupOptionButtons()
    }
    
    private fun setupOptionButtons() {
        findViewById<View>(R.id.upload_icon)?.setOnClickListener {
            currentlyExpandedNote?.let { note ->
                Log.d(TAG, "Share note ${note.id}")
                shareNote(note)
                hideEnlargedPreview()
            }
        }
        
        findViewById<View>(R.id.folder_icon)?.setOnClickListener {
            showCustomToast("Move feature coming soon!")
        }
        
        findViewById<View>(R.id.delete_icon)?.setOnClickListener {
            currentlyExpandedNote?.let { note ->
                Log.d(TAG, "Delete note ${note.id}")
                deleteNote(note)
                hideEnlargedPreview()
            }
        }
        
        findViewById<View>(R.id.pin_icon)?.setOnClickListener {
            showCustomToast("Pin feature coming soon!")
        }
        
        findViewById<View>(R.id.lock_icon)?.setOnClickListener {
            showCustomToast("Lock feature coming soon!")
        }
        
        findViewById<View>(R.id.duplicate_icon)?.setOnClickListener {
            showCustomToast("Duplicate feature coming soon!")
        }
    }
    
    private fun showEnlargedPreview(note: Note, sourceView: View) {
        currentlyExpandedNote = note
        
        // Populate preview with note data
        findViewById<TextView>(R.id.preview_title)?.text = note.title.ifEmpty { "Untitled" }
        findViewById<TextView>(R.id.preview_content)?.text = note.content.ifEmpty { "No content" }
        
        // Get source view position
        val location = IntArray(2)
        sourceView.getLocationOnScreen(location)
        val sourceCenterX = location[0].toFloat() + sourceView.width / 2
        val sourceCenterY = location[1].toFloat() + sourceView.height / 2
        
        // Get screen dimensions
        val screenWidth = resources.displayMetrics.widthPixels.toFloat()
        val screenHeight = resources.displayMetrics.heightPixels.toFloat()
        
        // Set initial position and scale to match source view
        previewContentContainer?.apply {
            pivotX = screenWidth / 2
            pivotY = screenHeight / 2
            scaleX = sourceView.width / screenWidth * 0.5f
            scaleY = sourceView.height / screenHeight * 0.5f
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
                AnimatorSet().apply {
                    playTogether(
                        ObjectAnimator.ofFloat(container, "scaleX", 1f),
                        ObjectAnimator.ofFloat(container, "scaleY", 1f),
                        ObjectAnimator.ofFloat(container, "translationX", 0f),
                        ObjectAnimator.ofFloat(container, "translationY", 0f),
                        ObjectAnimator.ofFloat(container, "alpha", 1f),
                        ObjectAnimator.ofFloat(overlay, "alpha", 1f)
                    )
                    duration = 300
                    interpolator = DecelerateInterpolator()
                    start()
                }
            }
        }
    }
    
    private fun hideEnlargedPreview() {
        overlayContainer?.let { container ->
            ObjectAnimator.ofFloat(container, "alpha", 0f).apply {
                duration = 200
                addListener(object : android.animation.Animator.AnimatorListener {
                    override fun onAnimationStart(animation: android.animation.Animator) {}
                    override fun onAnimationEnd(animation: android.animation.Animator) {
                        container.visibility = View.GONE
                        currentlyExpandedNote = null
                    }
                    override fun onAnimationCancel(animation: android.animation.Animator) {}
                    override fun onAnimationRepeat(animation: android.animation.Animator) {}
                })
                start()
            }
        }
    }
    
    // ========== Custom Toast ==========
    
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
