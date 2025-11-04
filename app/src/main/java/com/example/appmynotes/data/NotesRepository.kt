package com.example.appmynotes.data

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await

/**
 * Repository class for managing Notes in Firebase Firestore
 * 
 * This class handles all CRUD operations (Create, Read, Update, Delete)
 * and communicates with Firebase on your behalf.
 */
class NotesRepository {
    
    // Firebase instances
    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    
    // Collection name in Firestore (like a table in SQL)
    private val notesCollection = firestore.collection("notes")
    
    /**
     * Get current user ID
     * For now, we'll use a default user. Later we'll add proper authentication.
     */
    private fun getCurrentUserId(): String {
        return auth.currentUser?.uid ?: "default_user"
    }
    
    /**
     * CREATE: Save a new note to Firestore
     * 
     * @param title The note title
     * @param content The note content
     * @return The ID of the created note
     */
    suspend fun createNote(title: String, content: String): String {
        val note = Note(
            title = title,
            content = content,
            userId = getCurrentUserId(),
            createdAt = Timestamp.now(),
            updatedAt = Timestamp.now()
        )
        
        // Add to Firestore and wait for completion
        val documentRef = notesCollection.add(note.toMap()).await()
        return documentRef.id
    }
    
    /**
     * READ: Get all notes for the current user
     * 
     * @return List of notes ordered by update time (newest first)
     */
    suspend fun getAllNotes(): List<Note> {
        val userId = getCurrentUserId()
        
        // Query Firestore for notes belonging to this user
        val snapshot = notesCollection
            .whereEqualTo("userId", userId)
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .get()
            .await()
        
        // Convert Firestore documents to Note objects
        return snapshot.documents.mapNotNull { document ->
            document.data?.let { data ->
                Note.fromMap(document.id, data)
            }
        }
    }
    
    /**
     * READ: Get a single note by ID
     * 
     * @param noteId The ID of the note to retrieve
     * @return The note, or null if not found
     */
    suspend fun getNoteById(noteId: String): Note? {
        val document = notesCollection.document(noteId).get().await()
        return document.data?.let { data ->
            Note.fromMap(document.id, data)
        }
    }
    
    /**
     * UPDATE: Update an existing note
     * 
     * @param noteId The ID of the note to update
     * @param title New title
     * @param content New content
     */
    suspend fun updateNote(noteId: String, title: String, content: String) {
        val updates = hashMapOf<String, Any>(
            "title" to title,
            "content" to content,
            "updatedAt" to Timestamp.now()
        )
        
        notesCollection.document(noteId).update(updates).await()
    }
    
    /**
     * DELETE: Remove a note from Firestore
     * 
     * @param noteId The ID of the note to delete
     */
    suspend fun deleteNote(noteId: String) {
        notesCollection.document(noteId).delete().await()
    }
    
    /**
     * REALTIME: Listen for changes to notes in real-time
     * 
     * This is Firebase's superpower! Notes update automatically across devices.
     * 
     * @param onNotesChanged Callback function called when notes change
     */
    fun listenToNotes(onNotesChanged: (List<Note>) -> Unit) {
        val userId = getCurrentUserId()
        
        notesCollection
            .whereEqualTo("userId", userId)
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    // Handle error
                    return@addSnapshotListener
                }
                
                if (snapshot != null) {
                    val notes = snapshot.documents.mapNotNull { document ->
                        document.data?.let { data ->
                            Note.fromMap(document.id, data)
                        }
                    }
                    onNotesChanged(notes)
                }
            }
    }
}
