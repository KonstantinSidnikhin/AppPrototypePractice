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

    val uiState: StateFlow<NotesUiState> = repo.getAllNotes()//DAO возвращает Flow<List<NoteDbModel>>, а репозиторий мапит их в List<Note>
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



//Да, по этому коду можно сказать, что
//DAO отвечает за работу с базой данных,
//а Repository — за работу с доменной моделью и данными приложения.
//
//🔍 Но давай точнее (важно!)
//1️⃣ DAO — строго про базу
//@Dao
//interface NotesDao
//
//Он:
//
//работает с Room
//выполняет SQL (@Query, @Insert)
//возвращает NoteDbModel
//fun getAllNotes(): Flow<List<NoteDbModel>>
//
//👉 DAO ничего не знает про Note (домен)
//👉 только про таблицы (NoteDbModel)
//
//2️⃣ Repository — мост между слоями
//class NotesRepositoryImpl(
//    private val dao: NotesDao
//)
//
//Вот ключевой момент:
//
//override fun getAllNotes(): Flow<List<Note>> {
//    return dao.getAllNotes().map { it.map { db -> db.toEntity() } }
//}
//
//Что делает Repository:
//
//🔹 1. Берёт данные из DAO
//Flow<List<NoteDbModel>>
//🔹 2. Преобразует (мапит)
//NoteDbModel → Note
//🔹 3. Отдаёт в доменный слой
//Flow<List<Note>>
//3️⃣ ViewModel уже работает с доменом
//val uiState: StateFlow<NotesUiState> = repo.getAllNotes()
//
//👉 ViewModel вообще не знает про базу
//👉 работает только с Note
//
//🧠 Очень важная мысль
//
//Repository — это не просто “доменный слой”
//
//👉 Это граница между Data и Domain
//
//🔁 Вся цепочка в твоём коде
//Room (таблица)
//↓
//NoteDbModel
//↓   (DAO)
//Flow<List<NoteDbModel>>
//↓   (Repository: toEntity())
//Flow<List<Note>>
//↓   (ViewModel)
//NotesUiState
//↓
//UI (Compose)
//📌 Почему это правильно
//
//Потому что:
//
//❌ Плохо было бы так:
//ViewModel → DAO → NoteDbModel
//
//Тогда:
//
//UI зависел бы от базы ❌
//нельзя поменять источник данных ❌
//✅ У тебя правильно:
//ViewModel → Repository → DAO
//💬 Как сказать идеально
//
//Вот формулировка уровня собеседования:
//
//DAO отвечает за доступ к базе данных и работает с DbModel.
//Repository абстрагирует источник данных, преобразует DbModel в доменную модель и предоставляет данные остальному приложению.
//Как тут взаимодействуют Repository и RepositoryImpl?
//
//Отличный вопрос 👍 — это прямо ядро понимания DI и архитектуры.
//
//Ты уже используешь это правильно, осталось осознать, как именно они взаимодействуют.
//
//🧩 1️⃣ Что у тебя есть
//Интерфейс:
//interface NotesRepository {
//    suspend fun insert(note: Note)
//    fun getAllNotes(): Flow<List<Note>>
//}
//
//👉 Это контракт (что умеет репозиторий)
//
//Реализация:
//class NotesRepositoryImpl @Inject constructor(
//    private val dao: NotesDao
//) : NotesRepository
//
//👉 Это реальный код, который выполняет работу
//
//🔗 2️⃣ Как они связываются
//
//Вот ключевая строка в модуле:
//
//@Binds
//fun bindNotesRepository(
//    impl: NotesRepositoryImpl
//): NotesRepository
//
//Это говорит Hilt:
//
//“Если кто-то просит NotesRepository, дай ему NotesRepositoryImpl”
//
//⚙️ 3️⃣ Что происходит под капотом
//
//Когда ты пишешь во ViewModel:
//
//class MainViewModel @Inject constructor(
//    private val repo: NotesRepository
//)
//
//Hilt делает так:
//
//1. Нужен NotesRepository
//2. Смотрим @Binds → это NotesRepositoryImpl
//3. Создаём NotesRepositoryImpl
//4. Передаём в него NotesDao
//5. Готово
//🔄 4️⃣ Взаимодействие в runtime
//Вставка заметки:
//repo.insert(note)
//
//Происходит:
//
//MainViewModel
//↓
//NotesRepository (интерфейс)
//↓
//NotesRepositoryImpl (реализация)
//↓
//dao.insert(...)
//↓
//Room
//Получение заметок:
//repo.getAllNotes()
//DAO → Flow<List<NoteDbModel>>
//↓
//RepositoryImpl → map → Note
//↓
//Flow<List<Note>>
//↓
//ViewModel
//🧠 5️⃣ Почему вообще разделяют на interface + impl
//
//Это очень важный архитектурный принцип.
//
//✅ 1. Гибкость
//
//Можно легко заменить реализацию:
//
//class FakeNotesRepository : NotesRepository
//
//И использовать в тестах.
//
//✅ 2. Независимость слоёв
//
//ViewModel:
//
//private val repo: NotesRepository
//
//👉 она не знает, что внутри:
//
//Room
//сеть
//кэш
//✅ 3. Тестирование
//
//Можно подменить:
//
//FakeRepository
//
//без базы данных.
//
//🔥 6️⃣ Самая простая аналогия
//Роль	Аналогия
//NotesRepository	интерфейс пульта
//NotesRepositoryImpl	телевизор
//Hilt	тот, кто подключил пульт к телевизору
//
//Ты нажимаешь кнопку (интерфейс),
//но работает конкретное устройство (реализация).
//
//📌 7️⃣ Ключевая мысль
//
//👉 Repository — это “что делать”
//👉 RepositoryImpl — это “как делать”
//
//✅ Итог
//
//NotesRepository — это контракт (интерфейс),
//NotesRepositoryImpl — это реализация,
//а Hilt связывает их через @Binds и автоматически подставляет реализацию туда, где нужен интерфейс.
//
//💬 Формулировка уровня собеседования
//
//Интерфейс Repository определяет контракт работы с данными, а RepositoryImpl реализует этот контракт.
//Связь между ними обеспечивается через DI (Hilt), что позволяет легко менять реализацию и упрощает тестирование.

//И все же я не до конца понял тут различие Flow и StateFlow
//
//Отличный вопрос 👍 — это как раз тот момент, где у многих «не щёлкает» сразу.
//Давай разберём максимально просто и на твоём коде.
//
//🧠 Главное различие (в одной строке)
//
//Flow — это поток данных без состояния
//StateFlow — это поток, который всегда хранит текущее значение
//
//🔁 1️⃣ Flow — “труба с данными”
//repo.getAllNotes(): Flow<List<Note>>
//
//Что это значит:
//
//данные текут
//но значение не хранится
//чтобы получить данные → нужно подписаться (collect)
//📌 Пример
//flow.collect { notes -> ... }
//
//👉 Пока ты не вызвал collect — ничего не происходит
//
//❗ Важно
//
//Flow:
//
//❌ не хранит последнее значение
//❌ не имеет initial value
//❌ UI не может просто “взять текущее состояние”
//🧊 2️⃣ StateFlow — “переменная + поток”
//val uiState: StateFlow<NotesUiState>
//
//StateFlow:
//
//✅ хранит текущее значение
//✅ всегда имеет initial value
//✅ можно получить значение сразу (value)
//✅ идеально для UI
//📌 Пример
//val state by viewModel.uiState.collectAsState()
//
//👉 UI всегда получает актуальное состояние
//
//🔥 3️⃣ Ключевая разница на примере
//Flow
//val flow = repo.getAllNotes()
//
//👉 Это как:
//
//📡 Радио сигнал
//Ты слышишь только когда включил
//StateFlow
//val stateFlow = flow.stateIn(...)
//
//👉 Это как:
//
//📺 Телевизор
//Он всегда показывает текущую картинку
//⚙️ 4️⃣ Почему ты используешь .stateIn()
//
//Вот твой код:
//
//val uiState: StateFlow<NotesUiState> = repo.getAllNotes()
//    .map { ... }
//    .catch { ... }
//    .stateIn(...)
//Что происходит:
//
//1️⃣ DAO даёт:
//
//Flow<List<Note>>
//
//2️⃣ Ты превращаешь в:
//
//Flow<NotesUiState>
//
//3️⃣ Потом:
//
//.stateIn(...)
//
//👉 превращаешь Flow → StateFlow
//
//❓ Зачем это нужно
//
//Compose UI не умеет удобно работать с обычным Flow.
//
//Ему нужно:
//
//текущее состояние
//возможность автоматически обновляться
//
//👉 Поэтому нужен StateFlow
//
//📊 5️⃣ Таблица различий
//Flow	StateFlow
//Хранит значение	❌	✅
//Есть initial value	❌	✅
//Нужно collect	✅	✅
//Можно получить value сразу	❌	✅
//Подходит для UI	❌	✅
//🧩 6️⃣ Как это выглядит в твоём приложении
//DAO → Flow<List<NoteDbModel>>
//↓
//Repository → Flow<List<Note>>
//↓
//ViewModel → Flow<NotesUiState>
//↓
//.stateIn()
//↓
//StateFlow<NotesUiState>
//↓
//Compose UI
//💬 7️⃣ Очень простое объяснение
//
//👉 Flow:
//
//“Вот поток данных, слушай если хочешь”
//
//👉 StateFlow:
//
//“Вот текущее состояние + я буду обновляться”
//
//🧠 Итог
//
//Flow — это холодный поток данных без состояния
//StateFlow — это горячий поток, который хранит и отдаёт текущее состояние
//
//🔥 Самое важное правило
//
//👉 В Repository → Flow
//👉 В ViewModel → StateFlow
//!!!!!!!!!!!!!!!!!!!!!!!
//🧠 Что такое viewModelScope
//
//viewModelScope — это CoroutineScope, привязанный к ViewModel из библиотеки
//Kotlin Coroutines и
//Android Jetpack ViewModel.
//
//📌 Простыми словами
//
//viewModelScope — это “область”, в которой запускаются корутины,
//и они живут столько же, сколько живёт ViewModel.
//
//🔁 Что происходит в твоём коде
//viewModelScope.launch {
//    repo.insert(note)
//}
//Шаги:
//
//1️⃣ launch запускает корутину (фоновую задачу)
//2️⃣ внутри вызывается:
//
//repo.insert(note)
//
//3️⃣ операция выполняется не блокируя UI
//
//❗ Зачем это нужно
//
//Метод:
//
//suspend fun insert(note: Note)
//
//👉 это suspend-функция
//👉 её нельзя вызвать просто так
//
//Нужно:
//
//CoroutineScope.launch { ... }
//💥 Почему именно viewModelScope
//
//Если бы ты сделал так:
//
//GlobalScope.launch { ... } ❌
//
//Проблемы:
//
//корутина не остановится
//возможны утечки памяти
//не связана с жизненным циклом
//✅ А viewModelScope делает правильно
//
//Когда:
//
//пользователь закрыл экран
//ViewModel уничтожилась
//
//👉 все корутины автоматически отменяются
//
//🧩 Визуально
//ViewModel живёт
//↓
//viewModelScope активен
//↓
//корутины работают
//
//ViewModel уничтожена
//↓
//viewModelScope отменяется
//↓
//все корутины остановлены
//🔥 Очень важный момент
//
//По умолчанию:
//
//viewModelScope.launch { ... }
//
//запускается в:
//
//Dispatchers.Main
//
//👉 но Room сам внутри переключится на IO поток
//(поэтому тебе не нужно писать Dispatchers.IO вручную)
//
//📊 Коротко
//Что	Значение
//viewModelScope	CoroutineScope
//Жизненный цикл	связан с ViewModel
//launch	запускает корутину
//отмена	автоматически при уничтожении VM
//💬 Как сказать на собеседовании
//
//viewModelScope — это CoroutineScope, привязанный к жизненному циклу ViewModel. Он используется для запуска корутин, которые автоматически отменяются при уничтожении ViewModel.
//
//✅ Итог
//
//В твоём коде:
//
//viewModelScope.launch {
//    repo.insert(note)
//}
//
//👉 означает:
//
//“Запусти фоновую задачу для сохранения заметки,
//и автоматически останови её, если ViewModel уничтожится.”

//Да ✅ — ты понял правильно.
//
//.stateIn(...) преобразует Flow в StateFlow
//И да — он всегда работает именно так.
//
//Но давай разберём глубже, чтобы ты понимал не просто “что”, а как и зачем 👇
//
//🧠 1️⃣ Что делает stateIn
//.stateIn(
//scope = viewModelScope,
//started = SharingStarted.WhileSubscribed(5000),
//initialValue = NotesUiState()
//)
//
//👉 Он делает 3 вещи:
//
//1. 🔄 Конвертирует тип
//Flow<T> → StateFlow<T>
//2. 💾 Добавляет состояние (state)
//
//Теперь поток:
//
//хранит текущее значение
//имеет initialValue
//всегда может отдать value
//3. 🔥 Делает Flow “горячим”
//
//Обычный Flow — cold (холодный)
//StateFlow — hot (горячий)
//
//👉 То есть:
//
//Flow запускается при каждом collect
//StateFlow живёт сам и раздаёт данные подписчикам
//📊 2️⃣ До и после
//❌ До stateIn
//Flow<NotesUiState>
//нет состояния
//нет текущего значения
//UI неудобно работать
//✅ После stateIn
//StateFlow<NotesUiState>
//есть текущее значение
//есть initialValue
//идеально для UI
//🔁 3️⃣ Всегда ли stateIn делает это?
//
//👉 Да, всегда:
//
//Любой:
//
//Flow<T>
//
//после:
//
//.stateIn(...)
//
//становится:
//
//StateFlow<T>
//❗ 4️⃣ Но есть важное условие
//
//stateIn требует:
//
//scope = ...
//
//Почему?
//
//👉 Потому что теперь поток:
//
//хранит состояние
//работает постоянно
//должен “жить” где-то
//
//В твоём случае:
//
//scope = viewModelScope
//
//👉 значит:
//
//StateFlow живёт пока жива ViewModel
//!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!
//started = SharingStarted question

//есть подписчики → работает
//нет подписчиков → ждёт 5 секунд → останавливается -  как это ? Это же StateFlow , как он может остановиться?
//
//🔥 Отличный вопрос — вот тут как раз тонкий момент, на котором многие спотыкаются.
//
//Ты правильно заметил противоречие:
//
//“Это же StateFlow, как он может остановиться?”
//
//Давай разберёмся точно и без путаницы 👇
//
//🧠 Ключевая идея
//
//❗ StateFlow НЕ останавливается
//❗ Останавливается upstream Flow (источник данных)
//
//🔁 Что у тебя есть на самом деле
//repo.getAllNotes()
//.map { ... }
//.catch { ... }
//.stateIn(...)
//
//Разделим на части:
//
//Flow (DAO → Repository)
//↓
//stateIn(...)
//↓
//StateFlow (uiState)
//📦 Кто что делает
//✅ StateFlow
//всегда существует
//хранит последнее значение
//доступен через value
//
//👉 он не “останавливается”
//
//⚠️ А вот Flow внутри (repo.getAllNotes())
//
//👉 вот он может:
//
//запускаться
//останавливаться
//⚙️ Что делает SharingStarted.WhileSubscribed(5000)
//started = SharingStarted.WhileSubscribed(5000)
//
//Это правило:
//
//если есть подписчики → запускаем upstream Flow
//если нет подписчиков → через 5 секунд останавливаем upstream Flow
//🧩 Визуально
//UI подписан
//↓
//StateFlow активен
//↓
//запускается Flow из DAO
//↓
//идут данные
//
//UI ушёл (экран закрылся)
//↓
//подписчиков нет
//↓
//ждём 5 секунд
//↓
//Flow останавливается ❗
//↓
//StateFlow остаётся (с последним значением)
//🔥 Очень важно
//
//👉 StateFlow — это контейнер состояния
//👉 Flow внутри — это источник данных
//
//📌 Аналогия
//
//Представь:
//
//StateFlow = 📦 коробка с текущим значением
//Flow = 🚿 кран с водой
//кран включён → вода течёт
//кран выключен → вода не течёт
//
//но коробка всё равно содержит последнюю воду
//💥 Почему это вообще сделали
//
//Чтобы:
//
//✅ не тратить ресурсы
//✅ не держать базу/сеть активной зря
//✅ не выполнять лишние операции
//
//❗ Если бы было иначе
//
//Если бы всегда работал:
//
//SharingStarted.Eagerly
//
//👉 Flow бы:
//
//работал всегда
//даже если UI не смотрит
//🧠 Коротко
//Что	Останавливается?
//StateFlow	❌ нет
//Flow (upstream)	✅ да
//💬 Формулировка уровня собеседования
//
//StateFlow сам по себе не останавливается и всегда хранит последнее значение. Однако стратегия SharingStarted управляет тем, когда запускается и останавливается upstream Flow, от которого StateFlow получает данные.
//
//✅ Итог
//
//Ты правильно заметил нюанс 👏
//
//StateFlow не останавливается —
//останавливается только источник данных (Flow), когда нет подписчиков

//!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!
// создание Экземпляра класса и обьект Вопрос

// when (it) {
//        is ContentItem.Text -> ContentItemDbModel.Text(it.content)
//        is ContentItem.Image -> ContentItemDbModel.Image(it.url)
//    } - Почему мы тут не можем просто написать is ContentItem.Text -> ContentItemDbModel.Text?
//
//Отличный вопрос 👍 — ты прямо попал в суть того, как работают data class и конструкторы.
//
//🧠 Короткий ответ
//
//Нельзя написать
//
//ContentItemDbModel.Text
//
//потому что это класс, а не объект.
//Нужно создать экземпляр класса, передав данные.
//
//🔍 Разберём на твоём коде
//when (it) {
//    is ContentItem.Text -> ContentItemDbModel.Text(it.content)
//    is ContentItem.Image -> ContentItemDbModel.Image(it.url)
//}
//🧩 1️⃣ Что такое ContentItemDbModel.Text
//data class Text(val content: String) : ContentItemDbModel
//
//Это:
//
//❗ класс
//у него есть конструктор
//он требует параметр content
//❗ 2️⃣ Почему нельзя просто так
//
//Если написать:
//
//ContentItemDbModel.Text ❌
//
//👉 это означает:
//
//“Я указываю на класс, но не создаю объект”
//
//Это как написать:
//
//String ❌
//Int ❌
//
//— это просто тип, а не значение.
//
//✅ 3️⃣ Правильно — создать объект
//ContentItemDbModel.Text(it.content)
//
//👉 ты создаёшь экземпляр:
//
//Text("Привет")
//🔥 4️⃣ Аналогия
//
//Представь:
//
//data class User(val name: String)
//
//Ты не можешь написать:
//
//User ❌
//
//Ты должен написать:
//
//User("Alex") ✅
//🧠 5️⃣ Почему тут нужен it.content
//
//Потому что ты переносишь данные из одного слоя в другой:
//
//ContentItem.Text("Hello")
//        ↓
//ContentItemDbModel.Text("Hello")
//
//👉 ты не просто меняешь тип — ты копируешь значение
//
//📌 6️⃣ Когда можно было бы без аргументов
//
//Если бы класс был такой:
//
//object Loading : ContentItemDbModel
//
//👉 тогда можно было бы:
//
//ContentItemDbModel.Loading
//
//Потому что object — это один готовый экземпляр
// abstract class Database and DAO questions

//1️⃣ Почему abstract class
//@Database(...)
//abstract class NotesDatabase : RoomDatabase() {
//    abstract fun notesDao(): NotesDao
//}
//
//Ты здесь:
//
//не пишешь реализацию
//а только описываешь контракт
//
//👉 То есть говоришь Room:
//
//“У меня есть база, в ней есть DAO — реализуй всё сам”
//
//⚙️ 2️⃣ Что делает Room
//
//Во время сборки проекта Room генерирует класс:
//
//NotesDatabase_Impl
//
//Примерно такой (упрощённо):
//
//class NotesDatabase_Impl : NotesDatabase() {
//
//    override fun notesDao(): NotesDao {
//        return NotesDao_Impl(this)
//    }
//}
//
//👉 Этот код ты не видишь, но он реально создаётся.
//
//🧩 3️⃣ Почему abstract fun notesDao()
//abstract fun notesDao(): NotesDao
//
//Ты говоришь:
//
//“В этой базе есть DAO — дай мне его”
//
//А Room:
//
//создаёт NotesDao_Impl
//подставляет его сюда
//🔁 4️⃣ Как это используется
//val db = Room.databaseBuilder(...).build()
//val dao = db.notesDao()
//
//👉 под капотом:
//
//db → NotesDatabase_Impl
//dao → NotesDao_Impl
//❗ 5️⃣ Почему нельзя сделать обычный класс
//
//Если бы ты написал:
//
//class NotesDatabase : RoomDatabase() ❌
//
//👉 тебе пришлось бы:
//
//самому реализовать DAO
//писать SQL-логику
//управлять соединением
//
//👉 это делает Room за тебя
//
//🔥 6️⃣ Очень важная мысль
//
//Ты не реализуешь базу данных — ты её декларируешь
//
//Room = кодогенерация + ORM
//
//📊 7️⃣ Вся цепочка
//Ты пишешь:
//NotesDatabase (abstract)
//NotesDao (interface)
//
//↓ Room
//
//Генерируется:
//NotesDatabase_Impl
//NotesDao_Impl
//💬 Формулировка (идеально)
//
//Класс NotesDatabase является абстрактным, потому что Room генерирует его реализацию во время компиляции. Мы описываем только структуру базы данных и DAO, а реальную реализацию создаёт Room.
//
//✅ Итог
//
//✔️ Да, ты прав
//✔️ Класс абстрактный, потому что
//👉 Room сам реализует его
//
//💡 Если хочешь, я покажу тебе очень полезную вещь:
//👉 как посмотреть сгенерированный код Room прямо в проекте — это сильно прокачивает понимание.
//
//ты пишешь “У меня есть база, в ней есть DAO — реализуй всё сам” / Но DAO не в базе. Оно отдельно, так?
//
//Очень хороший вопрос 👏 — ты как раз копаешь туда, где формируется правильное архитектурное понимание.
//
//Короткий ответ:
//
//✅ Да, DAO — это отдельный интерфейс
//❗ Но логически он принадлежит базе данных
//
//🧠 Разберём аккуратно
//1️⃣ Физически (в коде)
//
//Да, ты прав:
//
//@Dao
//interface NotesDao
//
//👉 это отдельный файл / интерфейс
//
//2️⃣ Логически (в архитектуре)
//
//Но смотри на базу:
//
//abstract class NotesDatabase : RoomDatabase() {
//    abstract fun notesDao(): NotesDao
//}
//
//👉 здесь ты говоришь:
//
//“У этой базы есть DAO”
//
//🔗 3️⃣ Как они связаны
//NotesDatabase
//↓
//notesDao()
//↓
//NotesDao
//
//👉 DAO получается через базу
//
//📦 Аналогия
//
//Представь:
//
//🏦 База данных = банк
//👨‍💼 DAO = сотрудник банка
//Сотрудник существует отдельно
//НО работает только внутри банка
//
//Ты не можешь использовать DAO без базы:
//
//val dao = NotesDao() ❌ нельзя
//
//Ты делаешь:
//
//val dao = db.notesDao() ✅
//⚙️ 4️⃣ Что делает Room
//
//Room связывает их:
//
//видит @Database
//видит @Dao
//генерирует код
//NotesDatabase_Impl
//↓
//возвращает NotesDao_Impl
//❗ Важный момент
//
//DAO:
//
//не хранит данные
//не существует сам по себе
//не знает про подключение к БД
//
//👉 всем этим управляет база (RoomDatabase)
//
//🔥 Правильная формулировка
//
//👉 Физически:
//
//DAO — это отдельный интерфейс
//
//👉 Логически:
//
//DAO — это часть слоя работы с базой данных и используется через Database
//
//💬 Как сказать на собеседовании
//
//DAO объявляется отдельно как интерфейс, но логически он является частью базы данных, так как доступ к нему осуществляется через класс RoomDatabase, который управляет подключением и реализацией DAO.
//
//✅ Итог
//
//Ты абсолютно прав, но с уточнением:
//
//Уровень	Истина
//Код	DAO отдельно
//Архитектура	DAO часть базы
//Использование	только через Database
//
