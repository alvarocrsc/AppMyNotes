package com.example.appmynotes.data

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId

/**
 * Data class representing a Note
 * 
 * This will be stored in Firebase Firestore.
 * Each note belongs to a user and contains title, content, and timestamps.
 */
data class Note(
    @DocumentId
    val id: String = "", // Firestore auto-generates this
    
    val title: String = "",
    
    val content: String = "",
    
    val userId: String = "", // Which user owns this note
    
    val createdAt: Timestamp = Timestamp.now(),
    
    val updatedAt: Timestamp = Timestamp.now()
) {
    /**
     * Convert to a Map for saving to Firestore
     * Firestore works with Maps/HashMaps
     */
    fun toMap(): HashMap<String, Any> {
        return hashMapOf(
            "title" to title,
            "content" to content,
            "userId" to userId,
            "createdAt" to createdAt,
            "updatedAt" to updatedAt
        )
    }
    
    companion object {
        /**
         * Create a Note from Firestore document data
         */
        fun fromMap(id: String, map: Map<String, Any>): Note {
            return Note(
                id = id,
                title = map["title"] as? String ?: "",
                content = map["content"] as? String ?: "",
                userId = map["userId"] as? String ?: "",
                createdAt = map["createdAt"] as? Timestamp ?: Timestamp.now(),
                updatedAt = map["updatedAt"] as? Timestamp ?: Timestamp.now()
            )
        }
    }
}
