package com.example.execizestructure

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import com.example.execizestructure.ui.theme.ExecizeStructureTheme
import kotlinx.coroutines.flow.Flow
import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import androidx.room.Database
import androidx.room.RoomDatabase
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton
import android.content.Context
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.room.Room
import com.example.notes.data.db.NotesDao
import com.example.notes.data.db.NotesDatabase
import com.example.notes.domain.repository.NotesRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.vo.Entity
import com.example.notes.domain.model.*
import com.example.notes.domain.repository.NotesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.*
import javax.inject.Inject


class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ExecizeStructureTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    NotesScreen(
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }
}

data class Note(
    val id: Int = 0,
    val title: String,
    val content: List<ContentItem>,
    val updatedAt: Long,
    val isPinned: Boolean
)

sealed interface ContentItem {
    data class Text(val content: String) : ContentItem
    data class Image(val url: String) : ContentItem
}

interface NotesRepository {
    suspend fun insert(note: Note)
    fun getAllNotes(): Flow<List<Note>>
}

@Entity(tableName = "notes")//NoteDbModel
data class NoteDbModel(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val title: String,
    val content: String,
    val updatedAt: Long,
    val isPinned: Boolean
)

@Serializable
sealed interface ContentItemDbModel {
    //ContentItemDbModel
    @Serializable
    data class Text(val content: String) : ContentItemDbModel//ContentItemDbModel

    @Serializable
    data class Image(val url: String) : ContentItemDbModel//ContentItemDbModel
}

@Dao
interface NotesDao {
    @Insert
    suspend fun insert(note: NoteDbModel)

    @Query("SELECT * FROM notes")
    fun getAllNotes(): Flow<List<NoteDbModel>>
}


@Database(entities = [NoteDbModel::class], version = 1)
abstract class NotesDatabase : RoomDatabase() {
    abstract fun notesDao(): NotesDao
}


fun Note.toDbModel(): NoteDbModel {//Mapper
    val json =
        Json.encodeToString(content.toContentItemDbModels())//сериализуем только содержимое контента
    return NoteDbModel(id, title, json, updatedAt, isPinned)
}

fun NoteDbModel.toEntity(): Note {//Mapper
    val contentDb = Json.decodeFromString<List<ContentItemDbModel>>(content)
    return Note(id, title, contentDb.toContentItems(), updatedAt, isPinned)
}

fun List<ContentItem>.toContentItemDbModels(): List<ContentItemDbModel> = map {//Mapper
    when (it) {
        is ContentItem.Text -> ContentItemDbModel.Text(it.content)
        is ContentItem.Image -> ContentItemDbModel.Image(it.url)
    }
}

fun List<ContentItemDbModel>.toContentItems(): List<ContentItem> = map {//Mapper
    when (it) {
        is ContentItemDbModel.Text -> ContentItem.Text(it.content)
        is ContentItemDbModel.Image -> ContentItem.Image(it.url)
    }
}

@Singleton//Repo
class NotesRepositoryImpl @Inject constructor(
    private val dao: NotesDao
) : NotesRepository {

    override suspend fun insert(note: Note) {
        dao.insert(note.toDbModel())
    }

    override fun getAllNotes(): Flow<List<Note>> {
        return dao.getAllNotes().map { it.map { db -> db.toEntity() } }
    }
}


@Module//Hilt Module
@InstallIn(SingletonComponent::class)
interface DataModule {

    @Binds
    @Singleton
    fun bindNotesRepository(impl: NotesRepositoryImpl): NotesRepository//на выходе интерфейс и он же в названии

    companion object {
        @Provides
        @Singleton
        fun provideDatabase(@ApplicationContext context: Context): NotesDatabase =
            Room.databaseBuilder(context, NotesDatabase::class.java, "notes.db").build()

        @Provides
        fun provideDao(db: NotesDatabase): NotesDao = db.notesDao()
    }
}

//@HiltViewModel//VM
//class MainViewModel @Inject constructor(
//    private val repo: NotesRepository
//) : ViewModel() {
//
//    fun createSampleNote() {
//        val content = listOf(
//            ContentItem.Text("Привет! Это заметка"),
//            ContentItem.Image("cat.png")
//        )
//
//        val note = Note(
//            title = "Моя первая заметка",
//            content = content,
//            updatedAt = System.currentTimeMillis(),
//            isPinned = false
//        )
//
//        viewModelScope.launch {
//            repo.insert(note)
//        }
//    }
//
//    fun printNotes() {
//        viewModelScope.launch {
//            repo.getAllNotes().collect { notes ->
//                notes.forEach { println("📒 ${it.title} -> ${it.content}") }
//            }
//        }
//    }
//}

data class NotesUiState(
    val notes: List<Note> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null
)


//@HiltViewModel
//class MainViewModel @Inject constructor(
//    private val repo: NotesRepository
//) : ViewModel() {
//
//    // 🔥 состояние списка заметок
//    val notes: StateFlow<List<Note>> = repo.getAllNotes()
//        .stateIn(
//            scope = viewModelScope,
//            started = SharingStarted.WhileSubscribed(5000),
//            initialValue = emptyList()
//        )
//
//    fun createSampleNote() {
//        val content = listOf(
//            ContentItem.Text("Привет! Это заметка"),
//            ContentItem.Image("cat.png")
//        )
//
//        val note = Note(
//            title = "Моя первая заметка",
//            content = content,
//            updatedAt = System.currentTimeMillis(),
//            isPinned = false
//        )
//
//        viewModelScope.launch {
//            repo.insert(note)
//        }
//    }
//}
/

@HiltViewModel
class MainViewModel @Inject constructor(
    private val repo: NotesRepository
) : ViewModel() {

    val uiState: StateFlow<NotesUiState> = repo.getAllNotes()
        .map { notes ->
            NotesUiState(
                notes = notes,
                isLoading = false,
                error = null
            )
        }
        .catch { e ->
            emit(
                NotesUiState(
                    notes = emptyList(),
                    isLoading = false,
                    error = e.message
                )
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = NotesUiState()
        )


    fun createSampleNote() {
        val note = Note(
            title = "Моя заметка",
            content = listOf(ContentItem.Text("Hello")),
            updatedAt = System.currentTimeMillis(),
            isPinned = false
        )

        viewModelScope.launch {
            repo.insert(note)
        }
    }
}

@Composable
fun NotesScreen(viewModel: MainViewModel = hiltViewModel()) {

    val state by viewModel.uiState.collectAsState()

    when {
        state.isLoading -> {
            CircularProgressIndicator()
        }

        state.error != null -> {
            Text("Ошибка: ${state.error}")
        }

        else -> {
            LazyColumn {
                items(state.notes) { note ->
                    NoteItem(note)
                }
            }
        }
    }
}


@Composable
fun NoteItem(note: Note) {//элемент заметки
    Column(modifier = Modifier.padding(16.dp)) {
        Text(text = note.title)
        note.content.forEach {
            when (it) {
                is ContentItem.Text -> Text(it.content)
                is ContentItem.Image -> Text("📷 ${it.url}")
            }
        }
    }
}

@HiltAndroidApp
class App : Application()

//DAO возвращает Flow<List<NoteDbModel>>, а репозиторий мапит их в List<Note>
//Flow — это поток данных, который может эмитить новые значения несколько раз, например, когда добавляется новая заметка.
//На этом этапе: поток сырых заметок.
//2️⃣ .map { notes -> ... }
//.map { notes ->
//    NotesUiState(
//        notes = notes,
//        isLoading = false,
//        error = null
//    )
//}
//Каждый раз, когда Flow выдаёт новый список заметок, мы преобразуем его в UiState.
//UiState нужен для UI: чтобы показывать список, индикатор загрузки и ошибки.
//Здесь:
//notes = notes → данные для списка
//isLoading = false → загрузка закончилась
//error = null → ошибок нет
//
//✅ Таким образом UI будет видеть готовое состояние, а не просто сырые данные.
//
//3️⃣ .catch { e -> ... }
//.catch { e ->
//    emit(
//        NotesUiState(
//            notes = emptyList(),
//            isLoading = false,
//            error = e.message
//        )
//    )
//}
//Если Flow выбросит исключение (например, база недоступна), catch перехватит его.
//Мы создаём UiState с ошибкой:
//notes = emptyList() → нет данных
//isLoading = false → загрузка закончилась
//error = e.message → текст ошибки для UI
//
//✅ UI может показать сообщение об ошибке пользователю.
//
//4️⃣ .stateIn(...)
//.stateIn(
//    scope = viewModelScope,
//    started = SharingStarted.WhileSubscribed(5000),
//    initialValue = NotesUiState()
//)
//
//Это превращает Flow в StateFlow, то есть поток, который хранит текущее состояние и к которому UI может подписываться.
//
//scope = viewModelScope
//поток будет жить пока активна ViewModel
//started = SharingStarted.WhileSubscribed(5000)
//Flow будет активен только когда кто-то подписан (например, Compose UI)
//5000 мс → небольшой таймаут, чтобы поток не закрывался мгновенно
//initialValue = NotesUiState()
//что будет в UI до того, как Flow вернёт данные
//обычно пустой список + загрузка (isLoading = true)
//5️⃣ Итог: что мы получаем
//Flow из репозитория → преобразуется в UiState
//Ошибки перехватываются и превращаются в UiState с error
//stateIn превращает Flow в StateFlow, который хранит текущее состояние и автоматически обновляет UI



