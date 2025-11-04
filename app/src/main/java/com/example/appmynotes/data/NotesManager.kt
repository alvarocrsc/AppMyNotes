package com.example.appmynotes.data

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await

class NotesManager {

    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    private val notesCollection = firestore.collection("notes")

    private fun getCurrentUserId(): String {
        return auth.currentUser?.uid ?: "default_user"
    }

    suspend fun createNote(title: String, content: String): String {
        val note = Note(
            title = title,
            content = content,
            userId = getCurrentUserId(),
            createdAt = Timestamp.now(),
            updatedAt = Timestamp.now()
        )

        val documentRef = notesCollection.add(note.toMap()).await()
        return documentRef.id
    }

    suspend fun getAllNotes(): List<Note> {
        val userId = getCurrentUserId()

        val query = notesCollection
            .whereEqualTo("userId", userId)
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .get()
            .await()

        return query.documents.mapNotNull { document -> 
            document.data?.let { data ->
                Note.fromMap(document.id, data)

            }
        }
    }

    suspend fun getNoteById(noteId: String): Note? {
        val document = notesCollection.document(noteId).get().await()
        return document.data?.let { data ->
            Note.fromMap(document.id, data)
        }
    }

    suspend fun updateNote(noteId: String, title: String, content: String) {
        val updates = hashMapOf<String, Any>(
            "title" to title,
            "content" to content,
            "updatedAt" to Timestamp.now()
        )

        notesCollection.document(noteId).update(updates).await()
    }

    suspend fun deleteNote (noteId: String) {
        notesCollection.document(noteId).delete().await()
    }

    fun listenToNotes(onNotesChanged: (List<Note>) -> Unit) {
        val userId = getCurrentUserId()

        notesCollection
            .whereEqualTo("userId", userId)
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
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