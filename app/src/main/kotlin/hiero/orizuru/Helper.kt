package hiero.orizuru

import android.content.ComponentName
import android.util.Log
import eu.darken.porter.sdk.PermissionState
import eu.darken.porter.sdk.Porter
import eu.darken.porter.sdk.PorterConnectionState
import eu.darken.porter.sdk.PorterException
import eu.darken.porter.sdk.UserServiceArgs
import java.io.File
import kotlin.system.exitProcess
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** The part that Porter runs as the shell user. */
class ReadingsService : IReadings.Stub() {
    private val sensors by lazy {
        File("/sys/class/thermal").listFiles().orEmpty()
            .filter { z -> z.name.startsWith("thermal_zone") && text(File(z, "type"))?.startsWith("cpuss-") == true }
            .map { File(it, "temp") }
    }

    private fun text(f: File) = try { f.bufferedReader().use { it.readLine() } } catch (e: Exception) { null }

    override fun read(): Array<String?> = arrayOf(
        text(File("/proc/stat")),
        text(File("/sys/class/kgsl/kgsl-3d0/gpu_busy_percentage")),
        sensors.mapNotNull { text(it)?.trim()?.toIntOrNull() }.maxOrNull()?.toString(),
    )

    // Like a sleep key. Unlike a device admin's lock, it doesn't make Android ask for the PIN instead of the fingerprint.
    override fun lock() = try { ProcessBuilder("input", "keyevent", "KEYCODE_SLEEP").start().waitFor() == 0 } catch (e: Exception) { false }

    override fun destroy() { exitProcess(0) }
}

/** The app's side of the optional helper, which Porter starts. Main thread, except [read]. */
object Helper {
    enum class State { STOPPED, INCOMPATIBLE, NOT_ALLOWED, READY }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val service = MutableStateFlow<IReadings?>(null)
    private val users = HashSet<Any>()
    private var job: Job? = null
    private var ending: Job? = null

    // Raise the version when ReadingsService changes, or Porter keeps running the old code.
    private val args = UserServiceArgs(componentName = ComponentName("hiero.orizuru", ReadingsService::class.java.name),
        processNameSuffix = "readings", tag = "readings", version = 2)

    private fun state(c: PorterConnectionState, p: PermissionState?) = when (c) {
        is PorterConnectionState.Connected -> if (p is PermissionState.Granted) State.READY else State.NOT_ALLOWED
        is PorterConnectionState.Incompatible -> State.INCOMPATIBLE
        else -> State.STOPPED
    }

    /** Every change: Porter starting or stopping, access given or taken away. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val states: Flow<State> = Porter.state.flatMapLatest { c ->
        if (c is PorterConnectionState.Connected) c.connection.permission.map { state(c, it) } else flowOf(state(c, null))
    }

    /** Porter shows its own question. False when it won't ask any more, because the user chose that. */
    suspend fun ask(): Boolean {
        val c = Porter.connection.value ?: return true
        return try {
            val now = c.checkPermission()
            if (now is PermissionState.Denied && now.permanentlyDenied) false else { c.requestPermission(); true }
        } catch (e: PorterException) { Log.w(TAG, "helper permission", e); true }
    }

    /** Runs the helper until every [user] has called [disconnect], also when Porter starts or allows it later. */
    fun connect(user: Any) {
        users += user
        if (job?.isActive == true) return
        val before = ending
        job = scope.launch {
            before?.join() // or the end of the last one would hit the new one
            states.collectLatest { s ->
                service.value = null
                if (s != State.READY) return@collectLatest
                try { Porter.connection.value?.userService(args)?.collect { service.value = IReadings.Stub.asInterface(it) } }
                catch (e: PorterException) { Log.w(TAG, "helper", e) }
                service.value = null
            }
        }
    }

    /** Ends the helper's process: Porter would leave it running. */
    fun disconnect(user: Any) {
        users -= user
        if (users.isNotEmpty()) return
        val j = job ?: return
        job = null
        service.value = null
        ending = scope.launch {
            j.cancelAndJoin()
            service.value = null
            try { Porter.connection.value?.let { if (it.permission.value is PermissionState.Granted) it.stopUserService(args) } }
            catch (e: PorterException) { Log.w(TAG, "helper end", e) }
        }
    }

    /** Null when there is no helper. */
    fun read(): Array<String?>? = try { service.value?.read() } catch (e: Exception) { Log.w(TAG, "helper read", e); null }

    /** False when it isn't possible. Waits a moment for a helper that is just starting. Only between [connect] and [disconnect]. */
    suspend fun lock(): Boolean {
        if (states.first() != State.READY) return false
        val s = withTimeoutOrNull(3000) { service.filterNotNull().first() } ?: return false
        return withContext(Dispatchers.IO) { try { s.lock() } catch (e: Exception) { Log.w(TAG, "helper lock", e); false } }
    }
}

const val TAG = "Orizuru"
