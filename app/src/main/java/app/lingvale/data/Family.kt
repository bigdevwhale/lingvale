package app.lingvale.data

import app.lingvale.domain.Words
import app.lingvale.domain.tr
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

/** How a house looks in the village. */
enum class Look { TEA, GYM, BURROW, TOWER, TAVERN, STUDIO, DESK, READING, CINEMA, LODGE, GATE, WORKSHOP, OFFICE, STORE, NEST, NOOK, FERRY, GARDEN }

/**
 * One app of the -ling family: its house in the village. [bridged] apps already speak to Lingvale;
 * the others get an empty plot until their next version. [what] counts what a day's activity is made of.
 */
data class Home(
    val id: String, val app: String, val houseRu: String, val houseEn: String, val look: Look,
    val color: Long, val what: Words, val minutes: Boolean,
    val aboutRu: String, val aboutEn: String, val untitledRu: String, val untitledEn: String,
    val bridged: Boolean,
) {
    /** The house's name: the player's own (#24) or the family's. */
    val house get() = HouseNames.of(id) ?: houseDefault
    val houseDefault get() = tr(houseRu, houseEn)
    val about get() = tr(aboutRu, aboutEn)
    val untitled get() = tr(untitledRu, untitledEn)
    val page get() = "https://bigdevwhale.github.io/stillcraft/apps/$id/"
}

/** The names the player gave houses (#24), built or not; snapshot state, so every screen showing a name redraws. */
object HouseNames {
    var names by androidx.compose.runtime.mutableStateOf<Map<String, String>>(emptyMap())
    fun of(id: String): String? = names[id]?.takeIf { it.isNotBlank() }
}

object Family {
    val all = listOf(
        Home("puffling", "Puffling", "Чайный домик", "Tea house", Look.TEA, 0xFF3E8FB0,
            Words("практика", "практики", "практик", "practice", "practices"), true,
            "Дыхание, тишина и дневник чувств", "Breathing, stillness and a diary of feelings", "Практика", "Practice", bridged = true),
        Home("pumpling", "Pumpling", "Подвальный зал", "Basement gym", Look.GYM, 0xFFC9783A,
            Words("тренировка", "тренировки", "тренировок", "workout", "workouts"), true,
            "Тренировки и кардио", "Workouts and cardio", "Тренировка", "Workout", bridged = true),
        Home("pennyling", "Pennyling", "Норка", "Burrow", Look.BURROW, 0xFF5E8A4E,
            Words("запись", "записи", "записей", "record", "records"), false,
            "Деньги от зарплаты до зарплаты", "Money from payday to payday", "Запись", "Record", bridged = true),
        Home("reelkin", "Reelkin", "Кинотеатр", "Cinema", Look.CINEMA, 0xFF9E3B4A,
            Words("сеанс", "сеанса", "сеансов", "screening", "screenings"), true,
            "Фильмы и сериалы с питомцем в будке киномеханика", "Films and series with a pet in the projection booth", "Сеанс", "Screening", bridged = true),
        Home("inkling", "Inkling", "Башня академии", "Academy tower", Look.TOWER, 0xFF7A5BB5,
            Words("занятие", "занятия", "занятий", "lesson", "lessons"), true,
            "Учёба в академии магии", "Study in an academy of magic", "Занятие", "Lesson", bridged = true),
        Home("questling", "Questling", "Таверна", "Tavern", Look.TAVERN, 0xFFB5523E,
            Words("партия", "партии", "партий", "session", "sessions"), true,
            "Дневник игр", "A diary of games", "Партия", "Session", bridged = true),
        Home("songling", "Songling", "Студия", "Studio", Look.STUDIO, 0xFFC8553D,
            Words("песня", "песни", "песен", "song", "songs"), true,
            "Питомец, который слушает музыку", "A pet that listens to music", "Музыка", "Music", bridged = true),
        Home("keyling", "Keyling", "Письменный стол", "Writing desk", Look.DESK, 0xFF3557C9,
            Words("запись", "записи", "записей", "entry", "entries"), false,
            "Тексты, романы, диссертации", "Novels, stories, theses", "Текст", "Writing", bridged = true),
        Home("familiar", "Familiar", "Читальня", "Reading room", Look.READING, 0xFFAE93FF,
            Words("чтение", "чтения", "чтений", "reading", "readings"), true,
            "Книги и фамильяр", "Books and a familiar", "Чтение", "Reading", bridged = true),
        Home("wildling", "Wildling", "Сторожка", "Lodge", Look.LODGE, 0xFF8A5A34,
            Words("отметка", "отметки", "отметок", "check-in", "check-ins"), false,
            "Привычки: дикие звери и пугливые зверьки", "Habits: wild beasts and shy creatures", "Привычка", "Habit", bridged = true),
        Home("roamling", "Roamling", "Застава", "Gatehouse", Look.GATE, 0xFF5F7C8A,
            Words("прогулка", "прогулки", "прогулок", "walk", "walks"), true,
            "Прогулки в тумане и попутчики", "Walks through the fog with little companions", "Прогулка", "Walk", bridged = true),
        Home("knackling", "Knackling", "Мастерская", "Workshop", Look.WORKSHOP, 0xFFB4473A,
            Words("занятие", "занятия", "занятий", "session", "sessions"), true,
            "Хобби и их подмастерья", "Hobbies and their apprentices", "Хобби", "Hobby", bridged = true),
        Home("deskling", "Deskling", "Контора", "Office", Look.OFFICE, 0xFF2F6B4F,
            Words("дело", "дела", "дел", "task", "tasks"), true,
            "Рабочие дела и зверьки-секретари", "Work tasks and little office creatures", "Дело", "Task", bridged = true),
        Home("stashling", "Stashlings", "Кладовая", "Storehouse", Look.STORE, 0xFF6B7F3A,
            Words("находка", "находки", "находок", "find", "finds"), true,
            "Ссылки, заметки и картинки у сказочных зверьков", "Links, notes and pictures kept by fairy-tale creatures", "Находка", "Find", bridged = true),
        Home("nightnest", "Nightnest", "Гнездовье", "Roost", Look.NEST, 0xFF4A5A9E,
            Words("ночь", "ночи", "ночей", "night", "nights"), true,
            "Сон и жильцы, что вылупляются по ночам", "Sleep, and residents that hatch from your nights", "Ночь", "Night", bridged = true),
        Home("nooklings", "Nooklings", "Светёлка", "Nook", Look.NOOK, 0xFFB8832F,
            Words("банка", "банки", "банок", "jar", "jars"), false,
            "Банки уюта и жильцы, что их едят", "Jars of cosy moments and the lodgers who eat them", "Банка", "Jar", bridged = true),
        Home("echoling", "Echoling", "Переправа", "Ferry house", Look.FERRY, 0xFF2E8C8C,
            Words("урок", "урока", "уроков", "lesson", "lessons"), true,
            "Иностранные языки и питомцы-слова", "Foreign languages and pets that are words", "Урок", "Lesson", bridged = true),
        Home("bloomling", "Bloomling", "Садовый домик", "Garden cottage", Look.GARDEN, 0xFFB4606E,
            Words("отметка", "отметки", "отметок", "mark", "marks"), false,
            "Дневник настроения и садовый народец", "A mood diary and the garden folk", "Отметка", "Mark", bridged = true),
    )
    val byId = all.associateBy { it.id }
}
