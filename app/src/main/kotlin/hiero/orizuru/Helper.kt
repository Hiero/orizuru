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
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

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

    override fun destroy() { exitProcess(0) }
}

/** The app's side of the optional helper, which Porter starts. Main thread, except [read]. */
object Helper {
    enum class State(val label: String) {
        STOPPED("Porter is not installed or not running"),
        INCOMPATIBLE("this version of Porter does not fit Orizuru"),
        NOT_ALLOWED("Porter is running, but Orizuru is not allowed to use it yet"),
        READY("ready, through Porter"),
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    @Volatile private var service: IReadings? = null
    private var job: Job? = null
    private var ending: Job? = null

    // Raise the version when ReadingsService changes, or Porter keeps running the old code.
    private val args = UserServiceArgs(componentName = ComponentName("hiero.orizuru", ReadingsService::class.java.name),
        processNameSuffix = "readings", tag = "readings", version = 1)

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

    /** Runs the helper until [disconnect], also when Porter starts or allows it later. */
    fun connect() {
        if (job?.isActive == true) return
        val before = ending
        job = scope.launch {
            before?.join() // or the end of the last one would hit the new one
            states.collectLatest { s ->
                service = null
                if (s != State.READY) return@collectLatest
                try { Porter.connection.value?.userService(args)?.collect { service = IReadings.Stub.asInterface(it) } }
                catch (e: PorterException) { Log.w(TAG, "helper", e) }
                service = null
            }
        }
    }

    /** Ends the helper's process: Porter would leave it running. */
    fun disconnect() {
        val j = job ?: return
        job = null
        service = null
        ending = scope.launch {
            j.cancelAndJoin()
            service = null
            try { Porter.connection.value?.let { if (it.permission.value is PermissionState.Granted) it.stopUserService(args) } }
            catch (e: PorterException) { Log.w(TAG, "helper end", e) }
        }
    }

    /** Null when there is no helper. */
    fun read(): Array<String?>? = try { service?.read() } catch (e: Exception) { Log.w(TAG, "helper read", e); null }
}

const val TAG = "Orizuru"
