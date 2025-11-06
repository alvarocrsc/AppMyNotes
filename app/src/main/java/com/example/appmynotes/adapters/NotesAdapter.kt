package com.example.appmynotes.adapters

import android.util.Log
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.PopupWindow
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
        
        // Format date nicely
        holder.noteDate.text = formatDate(note.updatedAt.toDate())
        
        // Set click listener
        holder.itemView.setOnClickListener {
            onNoteClick(note)
        }
        
        // Set long click listener to trigger callback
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
        notes = newNotes
        notifyDataSetChanged()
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
    
    /**
     * Show options menu popup when note is long-pressed
     */
    private fun showOptionsMenu(anchorView: View, note: Note) {
        Log.d(TAG, "showOptionsMenu: Showing options for note ${note.id}")
        
        // Inflate the popup layout
        val inflater = LayoutInflater.from(anchorView.context)
        val popupView = inflater.inflate(R.layout.option_card_item, null)
        
        // Create the PopupWindow
        val popupWindow = PopupWindow(
            popupView,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            true // Make it focusable so it can be dismissed
        )
        
        // Set up click listeners for each option
        popupView.findViewById<View>(R.id.upload_icon)?.setOnClickListener {
            Log.d(TAG, "Share clicked for note ${note.id}")
            // TODO: Implement share functionality
            popupWindow.dismiss()
        }
        
        popupView.findViewById<View>(R.id.folder_icon)?.setOnClickListener {
            Log.d(TAG, "Move clicked for note ${note.id}")
            // TODO: Implement move functionality
            popupWindow.dismiss()
        }
        
        popupView.findViewById<View>(R.id.delete_icon)?.setOnClickListener {
            Log.d(TAG, "Delete clicked for note ${note.id}")
            // TODO: Implement delete functionality
            popupWindow.dismiss()
        }
        
        popupView.findViewById<View>(R.id.pin_icon)?.setOnClickListener {
            Log.d(TAG, "Pin clicked for note ${note.id}")
            // TODO: Implement pin functionality
            popupWindow.dismiss()
        }
        
        popupView.findViewById<View>(R.id.lock_icon)?.setOnClickListener {
            Log.d(TAG, "Lock clicked for note ${note.id}")
            // TODO: Implement lock functionality
            popupWindow.dismiss()
        }
        
        popupView.findViewById<View>(R.id.duplicate_icon)?.setOnClickListener {
            Log.d(TAG, "Duplicate clicked for note ${note.id}")
            // TODO: Implement duplicate functionality
            popupWindow.dismiss()
        }
        
        // Show the popup below the note card
        popupWindow.showAsDropDown(anchorView, 0, 10, Gravity.CENTER)
    }
}
