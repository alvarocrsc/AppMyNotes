package com.example.appmynotes

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.appmynotes.adapters.NotesAdapter
import com.example.appmynotes.data.Note
import com.example.appmynotes.data.NotesRepository
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    
    private val notesRepository = NotesRepository()
    private lateinit var notesAdapter: NotesAdapter
    private lateinit var recyclerView: RecyclerView
    
    companion object {
        private const val TAG = "MainActivity"
    }
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.notes_main_screen)
        
        Log.d(TAG, "onCreate: Setting up MainActivity")
        
        // Set up RecyclerView
        recyclerView = findViewById(R.id.notes_recycler_view)
        
        if (recyclerView == null) {
            Log.e(TAG, "RecyclerView not found in layout!")
            Toast.makeText(this, "Error: RecyclerView not found", Toast.LENGTH_LONG).show()
            return
        }
        
        setupRecyclerView()
        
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
    }
    
    private fun setupRecyclerView() {
        Log.d(TAG, "setupRecyclerView: Initializing RecyclerView")
        
        // Create adapter with click listener
        notesAdapter = NotesAdapter(
            notes = emptyList(),
            onNoteClick = { note ->
                Log.d(TAG, "Note clicked: ${note.id}")
                openNoteEditor(note)
            }
        )
        
        // Set up GridLayoutManager for 2 columns (like iOS Notes)
        val layoutManager = GridLayoutManager(this, 2)
        recyclerView.layoutManager = layoutManager
        recyclerView.adapter = notesAdapter
        
        Log.d(TAG, "setupRecyclerView: RecyclerView setup complete")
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
    
    override fun onResume() {
        super.onResume()
        // Refresh notes when returning to this screen
        loadNotes()
    }
}

