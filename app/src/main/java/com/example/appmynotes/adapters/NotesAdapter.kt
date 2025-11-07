package com.example.appmynotes.adapters

import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.appmynotes.R
import com.example.appmynotes.data.Note
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * RecyclerView Adapter for displaying Note cards
 */
class NotesAdapter(
    private var notes: List<Note> = emptyList(),
    private val onNoteClick: (Note) -> Unit,
    private val onNoteLongClick: ((Note, View) -> Unit)? = null
) : RecyclerView.Adapter<NotesAdapter.NoteViewHolder>() {

    companion object {
        private const val TAG = "NotesAdapter"
    }
    
    // Store all notes for filtering
    private var allNotes: List<Note> = emptyList()
    private var filteredNotes: List<Note> = emptyList()

    /**
     * ViewHolder class - holds references to views in note_card_item.xml
     */
    class NoteViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val previewTitle: TextView = itemView.findViewById(R.id.note_preview_title)
        val previewContent: TextView = itemView.findViewById(R.id.note_preview_content)
        val noteTitle: TextView = itemView.findViewById(R.id.note_title)
        val noteDate: TextView = itemView.findViewById(R.id.note_date)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): NoteViewHolder {
        Log.d(TAG, "onCreateViewHolder: Creating new ViewHolder")
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.note_card_item, parent, false)
        return NoteViewHolder(view)
    }

    override fun onBindViewHolder(holder: NoteViewHolder, position: Int) {
        val note = notes[position]
        Log.d(TAG, "onBindViewHolder: Binding note at position $position - ${note.title}")
        
        // Set title (show "Untitled" if empty)
        val displayTitle = note.title.ifEmpty { "Untitled" }
        holder.previewTitle.text = displayTitle
        holder.noteTitle.text = displayTitle
        
        // Set content preview (show placeholder if empty)
        val displayContent = note.content.ifEmpty { "No additional text" }
        holder.previewContent.text = displayContent
        
        // Format date
        holder.noteDate.text = formatDate(note.updatedAt.toDate())
        
        // Set click listener
        holder.itemView.setOnClickListener {
            onNoteClick(note)
        }
        
        // Set long click listener
        holder.itemView.setOnLongClickListener { view ->
            Log.d(TAG, "Long press detected on note ${note.id}")
            onNoteLongClick?.invoke(note, view)
            true
        }
    }

    override fun getItemCount(): Int {
        Log.d(TAG, "getItemCount: Returning ${notes.size} items")
        return notes.size
    }

    /**
     * Update the list of notes and refresh the RecyclerView
     */
    fun updateNotes(newNotes: List<Note>) {
        Log.d(TAG, "updateNotes: Updating from ${notes.size} to ${newNotes.size} notes")
        allNotes = newNotes
        filteredNotes = newNotes
        notes = newNotes
        notifyDataSetChanged()
    }
    
    /**
     * Filter notes based on search query
     * Searches in both title and content
     */
    fun filter(query: String) {
        Log.d(TAG, "filter: Filtering notes with query: '$query'")
        
        filteredNotes = if (query.isEmpty()) {
            allNotes
        } else {
            allNotes.filter { note ->
                note.title.contains(query, ignoreCase = true) ||
                note.content.contains(query, ignoreCase = true)
            }
        }
        
        notes = filteredNotes
        notifyDataSetChanged()
        Log.d(TAG, "filter: Filtered to ${filteredNotes.size} notes")
    }

    /**
     * Format timestamp to readable format
     * Examples: "Just now", "2 hours ago", "Yesterday", "Nov 4"
     */
    private fun formatDate(date: Date): String {
        val now = Date()
        val diffInMillis = now.time - date.time
        val diffInMinutes = diffInMillis / (1000 * 60)
        val diffInHours = diffInMillis / (1000 * 60 * 60)
        val diffInDays = diffInMillis / (1000 * 60 * 60 * 24)

        return when {
            diffInMinutes < 1 -> "Just now"
            diffInMinutes < 60 -> "$diffInMinutes min ago"
            diffInHours < 24 -> {
                val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
                timeFormat.format(date)
            }
            diffInDays < 7 -> {
                val dayFormat = SimpleDateFormat("EEEE", Locale.getDefault())
                dayFormat.format(date)
            }
            else -> {
                val dateFormat = SimpleDateFormat("MMM d", Locale.getDefault())
                dateFormat.format(date)
            }
        }
    }
}
