package dev.reifold.app.feature.you

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.reifold.app.ReiFoldApplication
import dev.reifold.app.data.backup.BackupCodec
import dev.reifold.app.data.backup.BackupDecode
import dev.reifold.app.data.backup.BackupProblem
import dev.reifold.app.data.repository.BackupRepository
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Writes and reads a backup file the person chose through the system file picker.
 * The app never asks for storage permission and never chooses the location itself.
 */
class BackupViewModel(
    application: Application,
    private val backups: BackupRepository,
) : AndroidViewModel(application) {

    sealed interface Status {
        data object Idle : Status
        data object Working : Status
        data object Exported : Status
        data object Restored : Status
        data class NotRestored(val problem: BackupProblem) : Status
        data object FileFailed : Status
    }

    private val _status = MutableStateFlow<Status>(Status.Idle)
    val status: StateFlow<Status> = _status.asStateFlow()

    /** Exports to the file the person picked. */
    fun export(uri: Uri) {
        if (_status.value == Status.Working) return
        viewModelScope.launch {
            _status.value = Status.Working
            _status.value = try {
                val data = backups.snapshot()
                val text = BackupCodec.encode(data)
                withContext(Dispatchers.IO) {
                    val resolver = getApplication<Application>().contentResolver
                    resolver.openOutputStream(uri)?.use { stream ->
                        stream.write(text.toByteArray(Charsets.UTF_8))
                    } ?: throw IOException("No write stream")
                }
                Status.Exported
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Status.FileFailed
            }
        }
    }

    /**
     * Reads and validates the whole file before touching the store, so a damaged
     * or foreign file cannot cost the person the data already on the device.
     */
    fun restore(uri: Uri) {
        if (_status.value == Status.Working) return
        viewModelScope.launch {
            _status.value = Status.Working
            _status.value = try {
                val text = withContext(Dispatchers.IO) {
                    val resolver = getApplication<Application>().contentResolver
                    resolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                        ?: throw IOException("No read stream")
                }
                when (val decoded = BackupCodec.decode(text)) {
                    is BackupDecode.Invalid -> Status.NotRestored(decoded.problem)
                    is BackupDecode.Valid -> {
                        backups.replaceWith(decoded.data)
                        Status.Restored
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Status.FileFailed
            }
        }
    }

    fun statusShown() {
        _status.value = Status.Idle
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = this[APPLICATION_KEY] as ReiFoldApplication
                BackupViewModel(
                    application = application,
                    backups = application.container.backupRepository,
                )
            }
        }
    }
}
