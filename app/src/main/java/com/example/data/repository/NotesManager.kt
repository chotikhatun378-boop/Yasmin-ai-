package com.example.data.repository

import com.example.data.local.NoteEntity
import com.example.data.local.YesminDao
import kotlinx.coroutines.flow.Flow

class NotesManager(private val dao: YesminDao) {
    val notes: Flow<List<NoteEntity>> = dao.observeNotes()

    suspend fun createNote(title: String, content: String): Long {
        return dao.insertNote(
            NoteEntity(
                title = title.trim().ifBlank { "Quick Note" },
                content = content.trim(),
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun updateNote(note: NoteEntity) {
        dao.updateNote(note.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteNote(id: Long) {
        dao.deleteNote(id)
    }
}
