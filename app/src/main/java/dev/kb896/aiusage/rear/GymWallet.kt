package dev.kb896.aiusage.rear

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.SystemClock
import android.util.Log
import android.view.Display
import java.util.concurrent.TimeUnit
import java.util.concurrent.LinkedBlockingDeque

/** Observe the physical key. Xiaomi still handles the lock screen and card picker. */
internal class GymWallet(private val context: () -> Context?) {
    @Volatile private var enabled = false
    private var worker: Thread? = null
    @Volatile private var keys: Process? = null

    // Stay blocked on the power node while idle. If another shortcut owns the
    // button, do not wake up periodically to reclaim it.
    private var generation = 0L
    @Synchronized fun wanted(on: Boolean) {
        if (enabled == on) return
        enabled = on
        generation++
        if (!on) keys?.destroy()
        else if (worker == null) startListener()
    }

    private fun startListener() {
        val token = generation
        worker = Thread({
            runCatching { listen() }.onFailure { if (enabled) Log.w(TAG, "Power shortcut unavailable", it) }
            synchronized(this) {
                worker = null
                if (enabled && generation != token) startListener()
            }
        }, "gym-wallet").apply { isDaemon = true; start() }
    }

    private val fast by lazy {
        runCatching { WalletBinder().apply { warm() } }
            .onFailure { Log.w(TAG, "Binder unavailable, using verified shell path", it) }.getOrNull()
    }

    private fun listen() {
        val list = ProcessBuilder("getevent", "-p").start()
        var path = ""
        list.inputStream.bufferedReader().useLines { lines ->
            var node = ""
            for (line in lines) {
                if (line.startsWith("add device ")) node = line.substringAfter(": ")
                if (line.trim().startsWith("name:") && line.substringAfter(':').trim() == "\"pmic_pwrkey\"") path = node
            }
        }
        check(path.matches(Regex("/dev/input/event[0-9]+")))
        if (!enabled) return
        val proc = ProcessBuilder("getevent", "-t", path).start()
        keys = proc
        val guard = ProcessBuilder("sh", "-c", SHORTCUT).start()
        try {
            if (guard.inputStream.bufferedReader().readLine() != "ready") {
                Log.w(TAG, "Power shortcut is assigned elsewhere")
                return
            }
            if (!enabled) return
            Log.i(TAG, "Listening with HyperOS double-press handling")
            if (fast != null) Log.i(TAG, "Direct wallet service ready")
            val signals = LinkedBlockingDeque<Long>()
            // Keep draining physical events throughout the session, including
            // while Android is changing roles. Neither thread polls while idle.
            val input = Thread({
                val gesture = PowerPair()
                try {
                    proc.inputStream.bufferedReader().useLines { lines ->
                        for (line in lines) {
                            if (!enabled || !guard.isAlive) break
                            if (gesture.consume(line)) signals.offer(SystemClock.elapsedRealtime())
                        }
                    }
                } catch (_: java.io.IOException) {
                    // Closing getevent unblocks the reader on disable.
                } finally {
                    signals.offerFirst(STOP)
                }
            }, "gym-power").apply { isDaemon = true; start() }
            try {
                while (enabled && guard.isAlive) {
                    val press = signals.take()
                    if (press == STOP) break
                    if (!WalletWindow.fresh(SystemClock.elapsedRealtime() - press)) continue
                    val ctx = context() ?: continue
                    runCatching { session(ctx, signals) }
                        .onFailure { Log.w(TAG, "Wallet session interrupted", it) }
                }
            } finally {
                proc.destroy()
                input.join(300)
            }
        } finally {
            runCatching { guard.outputStream.close() }
            proc.destroy()
            guard.waitFor(1, TimeUnit.SECONDS)
            keys = null
        }
    }

    private var dismissedAt = -1000L

    private fun session(ctx: Context, signals: LinkedBlockingDeque<Long>) {
        val display = ctx.getSystemService(DisplayManager::class.java)?.getDisplay(0) ?: return
        val start = SystemClock.elapsedRealtime()
        // An outgoing picker remains the top task during Xiaomi's exit
        // animation. A new pair then means reopen, not another Back.
        if (display.state == Display.STATE_ON && RearTop.pick(RearTop.ask(0).orEmpty()) == WalletWindow.PICKER) {
            if (start - dismissedAt >= 420) {
                dismiss()
                return
            }
            while (SystemClock.elapsedRealtime() - dismissedAt < 360 &&
                RearTop.pick(RearTop.ask(0).orEmpty()) == WalletWindow.PICKER) SystemClock.sleep(12)
        }
        if (!enabled) return
        val direct = fast?.takeIf { runCatching { it.eligible() }.getOrDefault(false) }
        if (direct != null && display.state != Display.STATE_ON) {
            Thread({ direct.wakeScreen() }, "wallet-wake").apply { isDaemon = true; start() }
        }
        val lease = ProcessBuilder("sh", "-c", if (direct == null) LEASE else WATCHDOG).start()
        try {
            val reader = lease.inputStream.bufferedReader()
            if (reader.readLine() != "active" || (direct != null && !direct.open(start) { enabled && lease.isAlive })) {
                Log.w(TAG, "Mi Wallet not confirmed, skipping launch")
                return
            }
            Log.i(TAG, "NFC confirmed and picker requested in ${SystemClock.elapsedRealtime() - start} ms")
            val window = WalletWindow()
            var visible = false
            while (enabled && lease.isAlive) {
                val now = SystemClock.elapsedRealtime() - start
                val top = RearTop.ask(0)?.let(RearTop::pick)
                if (!window.keep(now, top, display.state == Display.STATE_ON)) break
                if (!visible && window.seen) {
                    visible = true
                    Log.i(TAG, "Picker focused with screen on after $now ms")
                }
                lease.outputStream.write(10)
                lease.outputStream.flush()
                // A new double press wakes this wait immediately. If the user
                // already left by hand, reopen after the old role is restored.
                val press = signals.poll(if (visible) 75L else 24L, TimeUnit.MILLISECONDS) ?: continue
                if (press == STOP) {
                    signals.offerFirst(STOP)
                    break
                }
                if (!WalletWindow.fresh(SystemClock.elapsedRealtime() - press)) continue
                if (!visible) {
                    // A second pair can arrive before the first frame.
                    signals.offerFirst(press)
                    SystemClock.sleep(12)
                    continue
                }
                val current = RearTop.pick(RearTop.ask(0).orEmpty())
                if (current == WalletWindow.PICKER && display.state == Display.STATE_ON) {
                    if (!dismiss()) continue
                } else {
                    signals.offerFirst(press)
                }
                break
            }
        } finally {
            runCatching {
                if (direct != null && direct.restore()) {
                    lease.outputStream.write("restored\n".toByteArray())
                    lease.outputStream.flush()
                }
            }.onFailure { Log.w(TAG, "Using wallet recovery", it) }
            runCatching { lease.outputStream.close() }
            if (!lease.waitFor(3, TimeUnit.SECONDS) || lease.exitValue() != 0)
                Log.e(TAG, "Check default wallet in NFC settings")
            else Log.i(TAG, "Wallet session ended")
        }
    }

    private fun dismiss(): Boolean {
        val sent = runCatching { WalletBinder.dismissPicker() }
            .onFailure { Log.w(TAG, "Picker dismissal unavailable", it) }.getOrDefault(false)
        if (!sent) return false
        dismissedAt = SystemClock.elapsedRealtime()
        Log.i(TAG, "Picker dismissed by double press")
        return true
    }

    companion object {
        private const val STOP = -1L
        private const val TAG = "RearGymWallet"
        // HyperOS PowerKeyRule treats a nonempty action other than "none" as
        // a handled double press. These private names have no Xiaomi launch
        // target, so the first press waits and only our verified picker opens.
        // Store the former assignment in the marker for recovery after a reboot.
        private val SHORTCUT = """
            key=double_click_power_key
            current() { settings get system ${'$'}key; }
            case "${'$'}(current)" in
                mi_pay|chicken_rear_wallet) prior=mi_pay; marker=chicken_rear_wallet ;;
                none|chicken_rear_wallet_none) prior=none; marker=chicken_rear_wallet_none ;;
                *) exit 1 ;;
            esac
            trap 'if [ "${'$'}(current)" = "${'$'}marker" ]; then settings put system ${'$'}key "${'$'}prior"; fi' EXIT
            settings put system ${'$'}key "${'$'}marker" || exit 1
            [ "${'$'}(current)" = "${'$'}marker" ] || exit 1
            echo ready
            read -r done
        """.trimIndent()
        // A separate shell restores the role on EOF (including binder process death)
        // or a missing heartbeat. Never replace a manually selected third wallet.
        private val ROLE_COMMANDS = """
            role=android.app.role.WALLET
            google=com.google.android.gms
            mi=com.android.nfc
            holder() { cmd role get-role-holders --user 0 ${'$'}role; }
            setrole() { cmd role add-role-holder --user 0 ${'$'}role "${'$'}1" 1; }
        """.trimIndent()
        private val RECOVERY = """
            restore() {
                for delay in 0.1 0.3 0.6; do
                    current=${'$'}(holder)
                    [ -n "${'$'}current" ] && [ "${'$'}current" != "${'$'}mi" ] && return 0
                    if [ "${'$'}current" = "${'$'}mi" ]; then
                        setrole "${'$'}google" && [ "${'$'}(holder)" = "${'$'}google" ] && return 0
                    fi
                    sleep "${'$'}delay"
                done
                return 1
            }
            trap 'restore || exit 1' EXIT
        """.trimIndent()
        private val WATCHDOG = listOf(ROLE_COMMANDS, RECOVERY, "echo active", """while read -r -t 4 beat; do
            if [ "${'$'}beat" = restored ]; then trap - EXIT; exit 0; fi
        done""").joinToString("\n")
        internal val LEASE = listOf(ROLE_COMMANDS, """
            case "${'$'}(settings get system double_click_power_key)" in
                chicken_rear_wallet|chicken_rear_wallet_none) ;;
                *) exit 0 ;;
            esac
            [ "${'$'}(cmd activity get-current-user)" = 0 ] || exit 0
            [ "${'$'}(holder)" = "${'$'}google" ] || exit 0
        """.trimIndent(), RECOVERY, """
            setrole "${'$'}mi" || exit 1
            cmd power wakeup >/dev/null 2>&1
            component=com.android.nfc/com.android.nfc.cardemulation.ESEWalletDummyService
            ready() {
                [ "${'$'}(settings get secure nfc_payment_default_component)" = "${'$'}component" ] &&
                dumpsys nfc 2>/dev/null | grep -F 'Current preferred payment service:' | grep -Fq "${'$'}component}"
            }
            confirmed=0
            for pause in .02 .04 .08 .12 .16 .2; do
                if ready; then
                    [ "${'$'}(holder)" = "${'$'}mi" ] || exit 1
                    am start --user 0 -a com.miui.intent.action.DOUBLE_CLICK -n com.miui.tsmclient/.ui.quick.DoubleClickActivity >/dev/null || exit 1
                    confirmed=1
                    echo active
                    break
                fi
                sleep "${'$'}pause"
            done
            [ "${'$'}confirmed" = 1 ] || exit 1
            while read -r -t 3 beat; do :; done
        """.trimIndent()).joinToString("\n")
    }
}

internal class PowerPair {
    private var first = -1L
    private var released = false
    fun reset() { first = -1; released = false }
    fun consume(line: String): Boolean {
        if (line.endsWith("0001 0074 00000000")) released = true
        if (!line.endsWith("0001 0074 00000001")) return false
        val time = line.substringAfter('[').substringBefore(']').trim().toDoubleOrNull() ?: return false
        val ms = (time * 1000).toLong()
        if (first >= 0 && released && ms - first in 40..300) {
            reset()
            return true
        }
        released = false
        first = ms
        return false
    }
}

internal class WalletWindow {
    companion object {
        const val PICKER = "com.miui.tsmclient/.ui.quick.DoubleClickActivity"
        fun fresh(age: Long) = age in 0..600
    }
    var seen = false
        private set
    private var awaySince = -1L
    fun keep(ms: Long, top: String?, lit: Boolean): Boolean {
        if (ms >= 120_000) return false
        if (top == PICKER && lit) seen = true
        if (!seen) return ms < 1800
        if (!lit) return false
        if (top == PICKER) awaySince = -1
        else if (top != null) return false
        else if (awaySince < 0) awaySince = ms
        return awaySince < 0 || ms - awaySince < 160
    }
}
