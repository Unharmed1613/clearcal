package eu.clearcal.app.data

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import eu.clearcal.app.BuildConfig
import eu.clearcal.app.core.Task
import eu.clearcal.app.core.dueOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.withContext
import java.time.ZoneId

/** The tasks of another app on the phone. */
interface TaskSource {
    /** Emits whenever the tasks changed. */
    val changes: Flow<Unit>

    /** The installed app that offers its tasks. null: none, or only an older version. */
    fun app(): String?

    /** What Android has to ask the user for. */
    fun permissions(): Array<String>
    fun isAllowed(): Boolean

    /** Open tasks with a due date. Empty if they cannot be read. */
    suspend fun tasks(zone: ZoneId): List<Task>

    /** false: not checked off, for example because it is due at another time by now. */
    suspend fun complete(task: Task): Boolean
}

object NoTasks : TaskSource {
    override val changes: Flow<Unit> = emptyFlow()
    override fun app(): String? = null
    override fun permissions() = emptyArray<String>()
    override fun isAllowed() = false
    override suspend fun tasks(zone: ZoneId) = emptyList<Task>()
    override suspend fun complete(task: Task) = false
}

private const val TAG = "Tasks"
private const val STATUS_COMPLETED = 2
private const val LIST_BLUE = 0xFF2D628C.toInt()

private fun uri(app: String): Uri = Uri.parse("content://$app.tasks/tasks")

/** Opens the task in cleartasks. */
fun openTaskIntent(app: String, task: Task): Intent = Intent(Intent.ACTION_VIEW)
    .setDataAndType(ContentUris.withAppendedId(uri(app), task.id), "vnd.android.cursor.item/vnd.cleartasks.tasks")
    .setPackage(app)
    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)

/**
 * cleartasks, through its content provider, which follows the TaskContract of OpenTasks. The provider is
 * always asked through an unstable client, so that Android does not end clearcal if cleartasks dies meanwhile.
 */
class CleartasksSource(context: Context) : TaskSource {
    private val context = context.applicationContext
    private val resolver = this.context.contentResolver

    override fun app(): String? = BuildConfig.CLEARTASKS_PACKAGES.split(",")
        .firstOrNull { context.packageManager.resolveContentProvider("$it.tasks", 0) != null }

    override fun permissions(): Array<String> =
        app()?.let { arrayOf("$it.permission.READ_TASKS", "$it.permission.WRITE_TASKS") } ?: emptyArray()

    override fun isAllowed() = app() != null && permissions().all { context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }

    override val changes: Flow<Unit> = callbackFlow<Unit> {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                trySend(Unit)
            }
        }
        app()?.takeIf { isAllowed() }?.let {
            runCatching { resolver.registerContentObserver(uri(it), true, observer) }
                .onFailure { e -> Log.w(TAG, "Cannot follow cleartasks", e) }
        }
        awaitClose { resolver.unregisterContentObserver(observer) }
    }.conflate()

    override suspend fun tasks(zone: ZoneId): List<Task> = withContext(Dispatchers.IO) {
        val app = app()?.takeIf { isAllowed() } ?: return@withContext emptyList()
        runCatching {
            resolver.acquireUnstableContentProviderClient(uri(app))?.use { client ->
                val columns = arrayOf("_id", "title", "due", "is_allday", "status", "list_color")
                client.query(uri(app), columns, null, null, null)?.use { c ->
                    buildList {
                        while (c.moveToNext()) {
                            if (c.isNull(2) || c.getInt(4) >= STATUS_COMPLETED) continue
                            val (day, time) = dueOf(c.getLong(2), c.getInt(3) != 0, zone)
                            val color = if (c.isNull(5)) LIST_BLUE else c.getInt(5)
                            add(Task(c.getLong(0), c.getString(1).orEmpty(), day, time, color, seenDue = c.getLong(2)))
                        }
                    }
                }
            }
        }.onFailure { Log.w(TAG, "Cannot read from cleartasks", it) }.getOrNull().orEmpty()
    }

    override suspend fun complete(task: Task): Boolean = withContext(Dispatchers.IO) {
        val app = app() ?: return@withContext false
        runCatching {
            val address = ContentUris.withAppendedId(uri(app), task.id).buildUpon()
                .appendQueryParameter("seen_due", "${task.seenDue}").build()
            val done = ContentValues().apply { put("status", STATUS_COMPLETED) }
            resolver.acquireUnstableContentProviderClient(address)?.use { it.update(address, done, null, null) > 0 } ?: false
        }.onFailure { Log.w(TAG, "Cannot check off a task", it) }.getOrDefault(false)
    }
}
