package com.mypurse.vault

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mypurse.vault.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicLong

private val uiMessageIds = AtomicLong(1L)

data class UiMessage(
    val id: Long = uiMessageIds.getAndIncrement(),
    val text: String,
    val isError: Boolean = false
)

data class VaultState(
    val ready: Boolean = false,
    val fatal: String? = null,
    val cards: List<VaultCard> = emptyList(),
    val documents: List<VaultDocument> = emptyList(),
    val busy: Boolean = false,
    val uiMessage: UiMessage? = null,
    val formError: String? = null,
    val storedBytes: Long = 0
)

class VaultViewModel(application: Application) : AndroidViewModel(application) {
    private val mutable = MutableStateFlow(VaultState())
    private val mutationLock = Mutex()
    val state = mutable.asStateFlow()
    var repository: VaultRepository? = null
        private set

    init {
        viewModelScope.launch {
            try {
                val repo = withContext(Dispatchers.IO) { (application as PurseApplication).repository.also { it.tidy() } }
                repository = repo
                mutable.update { it.copy(ready = true) }
                launch { repo.cards.collect { cards -> mutable.update { it.copy(cards = cards) } } }
                launch { repo.documents.collect { docs -> mutable.update { it.copy(documents = docs) } } }
                launch { repo.dao.storedBytes().collect { bytes -> mutable.update { it.copy(storedBytes = bytes) } } }
            } catch (e: Exception) {
                mutable.update { it.copy(fatal = e.message ?: "Cannot open the local vault.") }
            }
        }
    }

    fun dismissMessage(id: Long? = null) {
        mutable.update { current ->
            if (id == null || current.uiMessage?.id == id) current.copy(uiMessage = null) else current
        }
    }

    fun clearFormError() {
        mutable.update { it.copy(formError = null) }
    }

    fun resolveDisplayName(uri: Uri): String = runCatching {
        getApplication<Application>().contentResolver
            .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0)?.trim()?.takeIf { it.isNotEmpty() } else null
            } ?: uri.lastPathSegment?.trim()?.takeIf { it.isNotEmpty() }
    }.getOrNull() ?: "Document"

    private fun formOperation(onSuccess: () -> Unit = {}, block: suspend (VaultRepository) -> String) {
        if (state.value.busy) return
        val repo = repository ?: return
        viewModelScope.launch {
            mutable.update { it.copy(busy = true, formError = null) }
            try {
                val text = mutationLock.withLock { block(repo) }
                mutable.update { it.copy(uiMessage = UiMessage(text = text), formError = null) }
                onSuccess()
            } catch (e: Exception) {
                mutable.update { it.copy(formError = e.message ?: "Please try again.") }
            } finally {
                mutable.update { it.copy(busy = false) }
            }
        }
    }

    private fun snackbarOperation(block: suspend (VaultRepository) -> String) {
        if (state.value.busy) return
        val repo = repository ?: return
        viewModelScope.launch {
            mutable.update { it.copy(busy = true) }
            try {
                val text = mutationLock.withLock { block(repo) }
                mutable.update { it.copy(uiMessage = UiMessage(text = text)) }
            } catch (e: Exception) {
                mutable.update {
                    it.copy(uiMessage = UiMessage(text = e.message ?: "Please try again.", isError = true))
                }
            } finally {
                mutable.update { it.copy(busy = false) }
            }
        }
    }

    fun save(card: VaultCard, onSaved: () -> Unit = {}) =
        formOperation(onSaved) { it.save(card); "Card saved" }

    fun saveCard(card: VaultCard, front: Uri?, back: Uri?, onSaved: () -> Unit) =
        formOperation(onSaved) { it.saveCard(card, front, back); "Card saved" }

    fun save(doc: VaultDocument, onSaved: () -> Unit = {}) =
        formOperation(onSaved) { it.save(doc); "Document updated" }

    fun toggleFavorite(card: VaultCard) {
        val repo = repository ?: return
        viewModelScope.launch {
            try {
                val updatedFavorite = mutationLock.withLock {
                    val latest = repo.dao.card(card.id) ?: return@withLock null
                    val next = !latest.favorite
                    repo.save(latest.copy(favorite = next))
                    next
                } ?: return@launch
                mutable.update {
                    it.copy(
                        uiMessage = UiMessage(
                            text = if (updatedFavorite) "Added to favorites" else "Removed from favorites"
                        )
                    )
                }
            } catch (e: Exception) {
                mutable.update {
                    it.copy(uiMessage = UiMessage(text = e.message ?: "Please try again.", isError = true))
                }
            }
        }
    }

    fun toggleFavorite(doc: VaultDocument) {
        val repo = repository ?: return
        viewModelScope.launch {
            try {
                val updatedFavorite = mutationLock.withLock {
                    val latest = repo.dao.document(doc.id) ?: return@withLock null
                    val next = !latest.favorite
                    repo.save(latest.copy(favorite = next))
                    next
                } ?: return@launch
                mutable.update {
                    it.copy(
                        uiMessage = UiMessage(
                            text = if (updatedFavorite) "Added to favorites" else "Removed from favorites"
                        )
                    )
                }
            } catch (e: Exception) {
                mutable.update {
                    it.copy(uiMessage = UiMessage(text = e.message ?: "Please try again.", isError = true))
                }
            }
        }
    }

    fun import(uri: Uri, category: String) =
        snackbarOperation { val doc = it.import(uri, category); "${doc.title} imported" }

    fun delete(card: VaultCard) =
        snackbarOperation { it.delete(card); "Card deleted" }

    fun delete(doc: VaultDocument) =
        snackbarOperation { it.delete(doc); "Document deleted" }
}
